package com.twinmind.audiotranscriber.recording


import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.media.MediaRecorder
import android.os.Build
import android.os.IBinder
import android.app.NotificationManager
import android.telephony.TelephonyManager
import androidx.core.app.NotificationCompat
import com.twinmind.audiotranscriber.MainActivity
import com.twinmind.audiotranscriber.R // Assume you have a string/drawable resource
import com.twinmind.audiotranscriber.domain.model.RecordingSession
import com.twinmind.audiotranscriber.domain.model.SessionStatus
import com.twinmind.audiotranscriber.domain.repository.RecordingSessionRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.*
import java.io.File
import javax.inject.Inject
import android.os.Environment
import android.os.StatFs
import android.content.IntentFilter
import android.content.BroadcastReceiver
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.work.WorkManager
import com.twinmind.audiotranscriber.data.local.entities.AudioChunkEntity
import com.twinmind.audiotranscriber.workers.TranscriptionWorker

// Constants for Notification
const val NOTIFICATION_CHANNEL_ID = "audio_record_channel"
const val NOTIFICATION_ID = 101

@AndroidEntryPoint
class RecordingService : Service() {


    @Inject lateinit var statusManager: RecordingStatusManager
    @Inject lateinit var sessionRepository: RecordingSessionRepository
    @Inject lateinit var audioFocusManager: AudioFocusManager
    private val chunkingIntervalMillis = 30000L // 30 seconds
    private val chunkOverlapMillis = 2000L
    // 🔥 FIX 1: Removed @Inject from PhoneCallReceiver. It's instantiated dynamically.
    private lateinit var phoneCallReceiver: PhoneCallReceiver

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var recorder: MediaRecorder? = null
    private var recordingJob: Job? = null

    // Only one source of truth needed for the current session data.
    private var currentSession: RecordingSession? = null
    // 🔥 REMOVED: private var currentSessionId: Long = 0L
    private var currentChunkStartTime: Long = 0L // To calculate chunk duration

    private var currentStartTime: Long = 0L // Already defined for total duration
    private var lastAudioInputTime: Long = 0L // 🔥 NEW: To track the last time audio was detected
    private val SILENCE_THRESHOLD_AMPLITUDE = 500 // 🔥 NEW: Amplitude level to consider "silent" (can be tuned)
    private val SILENCE_WARNING_MILLIS = 10000L // 10 seconds
    // Service Actions for Intents
    enum class Actions { START, STOP, PAUSE, RESUME }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        intent?.action?.let { action ->
            when (Actions.valueOf(action)) {
                Actions.START -> startRecording()
                Actions.STOP -> stopRecording()
                Actions.PAUSE -> pauseRecording()
                Actions.RESUME -> resumeRecording()
            }
        }
        return START_STICKY // Critical for Process Death Recovery
    }

    // --- Core Recording Flow ---

    private fun startRecording() {
        if (statusManager.sessionId.value != 0L) return

        if (!checkLowStorage()) {
            statusManager.setLowStorageError()
            return
        }

        if (!requestAndRegisterFocus()) {
            // Handle inability to get focus immediately
            statusManager.updateStatus(SessionStatus.PAUSED_FOCUS_LOSS, "Failed to get audio focus.")
            return
        }

        serviceScope.launch {
            // 1. Create/Persist Session
            val newSession = RecordingSession(
                title = "New Meeting ${System.currentTimeMillis()}",
                startTimeMillis = System.currentTimeMillis(),
                status = SessionStatus.RECORDING,
            )
            val newId = sessionRepository.insertSession(newSession)
            currentSession = newSession.copy(id = newId)
            currentStartTime = newSession.startTimeMillis


            withContext(Dispatchers.Main) {
                statusManager.startNewSession(newId, newSession.startTimeMillis)

                // Start Foreground Service with initial notification
                startForeground(NOTIFICATION_ID, createNotification(SessionStatus.RECORDING, "Recording..."))

                registerEdgeCaseReceivers()
                startRecordingLoop()
            }
        }
    }
    // Resume is called by the Focus Manager or Phone Receiver
    private fun resumeRecording() {
        // Only resume if paused and no other critical pause condition is active
        if (statusManager.currentStatus.value == SessionStatus.PAUSED_CALL ||
            statusManager.currentStatus.value == SessionStatus.PAUSED_FOCUS_LOSS) {

            // Re-request focus if paused due to focus loss
            if (statusManager.currentStatus.value == SessionStatus.PAUSED_FOCUS_LOSS) {
                if (!requestAndRegisterFocus()) return
            }

            // Start new chunk immediately to resume recording
            startNewChunk(isResuming = true)

            // Update Status & Notification
            statusManager.updateStatus(SessionStatus.RECORDING, "Recording...")
            updateNotification()

            // Restart Coroutine for duration updates and next chunk scheduling
            if (recordingJob?.isActive != true) startRecordingLoop()

            // Update DB
            serviceScope.launch {
                currentSession?.copy(isPaused = false, status = SessionStatus.RECORDING)?.let {
                    currentSession = it
                    sessionRepository.updateSession(it)
                }
            }
        }
    }
    private fun startRecordingLoop() {
        lastAudioInputTime = System.currentTimeMillis()
        recordingJob = serviceScope.launch {
            // Initial chunk start
            startNewChunk(isResuming = false)
            currentChunkStartTime = System.currentTimeMillis()
            while (isActive) {
                // TIMER UPDATE
                val duration = System.currentTimeMillis() -currentStartTime /*(currentSession?.startTimeMillis ?: 0L)*/
                statusManager.updateDuration(duration)

                // SILENT DETECTION (Simplified: check amplitude)
                checkSilentAudio()
                val chunkDuration = System.currentTimeMillis() - currentChunkStartTime
                if (chunkDuration >= chunkingIntervalMillis) {
                    // Add 2-second overlap logic here if fully implemented
                    startNewChunk(isResuming = false)
                    currentChunkStartTime = System.currentTimeMillis()
                }

                // ... (SILENT DETECTION logic unchanged) ...
                delay(1000L)
            }
        }
    }
    private fun checkSilentAudio() {
        val maxAmplitude = recorder?.maxAmplitude ?: 0
        val currentTime = System.currentTimeMillis()

        // 1. Check if audio input is above the threshold
        if (maxAmplitude > SILENCE_THRESHOLD_AMPLITUDE) {
            lastAudioInputTime = currentTime

            // If we were showing a warning, clear it
            if (statusManager.currentStatus.value == SessionStatus.WARNING) {
                statusManager.updateStatus(SessionStatus.RECORDING, "Recording...")
                updateNotification() // Update the notification to clear the warning
            }
            return
        }

        // 2. Check for sustained silence
        val silenceDuration = currentTime - lastAudioInputTime

        if (silenceDuration >= SILENCE_WARNING_MILLIS && statusManager.currentStatus.value == SessionStatus.RECORDING) {
            // Sustained silence detected! Show warning.
            statusManager.updateStatus(SessionStatus.WARNING, "No audio detected - Check microphone")
            updateNotification() // Update the notification to show the warning
        }
    }
    private fun startNewChunk(isResuming: Boolean) {
        val sessionId = currentSession?.id ?: return
        // 1. Finalize the previous chunk (if any)
        if (recorder != null) {
            val chunkDuration = System.currentTimeMillis() - currentChunkStartTime
try {
    recorder?.stop()
} catch (e: IllegalStateException) {
    Log.w("MediaRecorder", "Stop failed due to IllegalState (Not started/stopped). Ignoring and releasing.")
}catch (e: RuntimeException) {
    Log.e("MediaRecorder", "Fatal RuntimeException during stop: ${e.message}")
    stopRecording()
    return
}

            recorder?.release()
recorder = null
            serviceScope.launch {
                val previousChunkIndex = currentSession!!.lastChunkIndex
                val previousChunkEntity = AudioChunkEntity(
                    sessionId = sessionId,
                    chunkIndex = previousChunkIndex,
                    filePath = getChunkFilePath(
                        sessionId,
                        previousChunkIndex
                    ), // Path used for recording
                    durationMillis = chunkDuration,
                    transcriptionStatus = "PENDING"
                )
                sessionRepository.insertChunk(previousChunkEntity)
            }
        }

        // 2. Determine file path
        val chunkIndex = (currentSession?.lastChunkIndex ?: 0) + 1
        val filePath = getChunkFilePath(sessionId, chunkIndex)

        // 3. Initialize and start new MediaRecorder
        recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(this)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }.apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setOutputFile(filePath)
            // setMaxDuration((chunkingIntervalMillis + chunkOverlapMillis).toInt()) // Max duration for overlap capture

            try {
                prepare()
                start()
            } catch (e: Exception) {
                // Handle recorder error
                statusManager.updateStatus(SessionStatus.ERROR, "Recorder error: ${e.message}")
                stopRecording()
            }
        }

        // 4. Update local session state (chunk index)
        serviceScope.launch {
            currentSession?.copy(lastChunkIndex = chunkIndex)?.let {
                currentSession = it
                sessionRepository.updateSession(it)
                // TODO: Insert AudioChunkEntity into DB
            }
        }
        currentChunkStartTime = System.currentTimeMillis()
    }

    // --- Utility and Edge Case Implementation ---

    private fun checkLowStorage(): Boolean {
        // Requirement: Stop gracefully if storage runs out
        val stat = StatFs(Environment.getExternalStorageDirectory().path)
        val availableBytes = stat.availableBlocksLong * stat.blockSizeLong
        val requiredBytes = 50 * 1024 * 1024L // Example: Require 50MB free
        return availableBytes > requiredBytes
    }

    private fun getChunkFilePath(sessionId: Long, index: Int): String {
        val storageDir = File(filesDir, "audio_sessions/$sessionId")
        storageDir.mkdirs() // Ensure directory exists
        return File(storageDir, "chunk_$index.mp4").absolutePath
    }

    private fun requestAndRegisterFocus(): Boolean {
        // Requirement: Pause when other apps take audio focus
        return audioFocusManager.requestFocus(
            onLost = { handleAudioFocusLoss() },
            onGained = { resumeRecording() } // Resume is handled globally
        )
    }

    private fun handleAudioFocusLoss() {
        // Only pause if not already paused by a phone call
        if (statusManager.currentStatus.value != SessionStatus.PAUSED_CALL) {
            pauseRecording(isPhoneCall = false)
        }
    }

    private fun pauseRecording(isPhoneCall: Boolean = false) {
        // Only pause if currently recording
        if (statusManager.currentStatus.value != SessionStatus.RECORDING &&
            statusManager.currentStatus.value != SessionStatus.WARNING) return

        // Stop MediaRecorder (safely)
        recorder?.stop()
        recorder?.release()
        recorder = null
        recordingJob?.cancel()

        // Determine status and message
        val newStatus = if (isPhoneCall) SessionStatus.PAUSED_CALL else SessionStatus.PAUSED_FOCUS_LOSS
        val message = if (isPhoneCall) "Paused - Phone call" else "Paused - Audio focus lost"

        // Update DB
        serviceScope.launch {
            currentSession?.copy(isPaused = true, status = newStatus)?.let {
                currentSession = it
                sessionRepository.updateSession(it)
            }
        }

        // Update Status & Notification
        statusManager.updateStatus(newStatus, message)
        updateNotification()
    }


    private fun registerEdgeCaseReceivers() {
        // Requirement: Incoming/Outgoing phone calls -> Pause/Resume
        phoneCallReceiver = PhoneCallReceiver(
            onCallStarted = { pauseRecording(isPhoneCall = true) },
            onCallEnded = { resumeRecording() }
        )
        val filter = IntentFilter(TelephonyManager.ACTION_PHONE_STATE_CHANGED)
        registerReceiver(phoneCallReceiver, filter)

        // TODO: Register Headset/Bluetooth BroadcastReceivers here (Requirement: Show notification when source changes)
    }

    private fun unregisterEdgeCaseReceivers() {
        unregisterReceiver(phoneCallReceiver)
        audioFocusManager.abandonFocus()
    }

    // recording/RecordingService.kt

    private fun stopRecording() {
        // Clean up all resources
        recordingJob?.cancel()
        recorder?.stop()
        recorder?.release()
        recorder = null

        // Final DB Update and Worker Enqueue
        serviceScope.launch {
           // val sessionId = currentSession?.id ?: return@launch
            val duration = statusManager.currentDurationMillis.value

            currentSession?.copy(
                endTimeMillis = System.currentTimeMillis(),
                durationMillis = duration,
                status = SessionStatus.PENDING_TRANSCRIPTION,
                isPaused = false
            )?.let { finalSession ->
                sessionRepository.updateSession(finalSession)

                try {
                    val transcriptionRequest = TranscriptionWorker.createRequest(finalSession.id)
                    WorkManager.getInstance(applicationContext).enqueue(transcriptionRequest)

                } catch (e: Exception){
                    Log.e("WorkManager", "WCouldn't start worker ${e.message}")
                }
                 }
        }

        // Stop the service and reset state
        statusManager.reset()
        stopForeground(true)
        stopSelf()
    }

    // --- Notification & Helpers ---

    private fun createNotification(status: SessionStatus, message: String): android.app.Notification {
        val intent = Intent(this, MainActivity::class.java)
        val pendingIntent: PendingIntent = PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE)

        val builder = NotificationCompat.Builder(this, NOTIFICATION_CHANNEL_ID)
            .setContentTitle("TwinMind Recorder")
            .setContentText(message) // Display the current status message
            .setSmallIcon(R.drawable.outline_notifications_24)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .addAction(createStopAction())

        // 🔥 IMPLEMENT DYNAMIC PAUSE/RESUME ACTIONS 🔥
        when (status) {
            SessionStatus.RECORDING, SessionStatus.WARNING -> {
                builder.addAction(createPauseResumeAction(Actions.PAUSE, "Pause"))
            }
            SessionStatus.PAUSED_CALL, SessionStatus.PAUSED_FOCUS_LOSS -> {
                builder.addAction(createPauseResumeAction(Actions.RESUME, "Resume"))
            }
            else -> {}
        }

        return builder.build()
    }
    private fun createPauseResumeAction(action: Actions, title: String): NotificationCompat.Action {
        val intent = Intent(this, RecordingService::class.java).apply {
            this.action = action.toString()
        }
        val pendingIntent = PendingIntent.getService(
            this,
            action.ordinal + 2, // Unique request code
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val icon = if (action == Actions.PAUSE) R.drawable.outline_notifications_24 else R.drawable.ic_launcher_foreground
        return NotificationCompat.Action(icon, title, pendingIntent)
    }
    private fun createStopAction(): NotificationCompat.Action {
        val stopIntent = Intent(this, RecordingService::class.java).apply {
            action = Actions.STOP.toString()
        }
        val stopPendingIntent: PendingIntent = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        // R.string.stop is a placeholder string resource
        return NotificationCompat.Action(R.drawable.outline_notifications_24, "Stop", stopPendingIntent)
    }

    private fun updateNotification() {
        // Use ContextCompat.getSystemService for safe, modern, and non-suspicious type handling
        val notificationManager = ContextCompat.getSystemService(this, NotificationManager::class.java)

        if (notificationManager == null) return // Safety check

        val status = statusManager.currentStatus.value
        val message = statusManager.currentMessage.value

        val notification = createNotification(status, message)

        // Notify the system to update the existing notification
        notificationManager.notify(NOTIFICATION_ID, notification)
    }

    // Override onDestroy to clean up resources, especially if the service is stopped naturally
    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
        unregisterEdgeCaseReceivers()
        recorder?.release()
    }
}
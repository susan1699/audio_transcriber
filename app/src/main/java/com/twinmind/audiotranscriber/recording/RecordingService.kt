package com.twinmind.audiotranscriber.recording


import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.IntentFilter
import android.media.MediaRecorder
import android.os.Build
import android.os.Environment
import android.os.IBinder
import android.os.StatFs
import android.telephony.TelephonyManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.WorkManager
import com.twinmind.audiotranscriber.MainActivity
import com.twinmind.audiotranscriber.R
import com.twinmind.audiotranscriber.data.local.entities.AudioChunkEntity
import com.twinmind.audiotranscriber.domain.model.RecordingSession
import com.twinmind.audiotranscriber.domain.model.SessionStatus
import com.twinmind.audiotranscriber.domain.repository.RecordingSessionRepository
import com.twinmind.audiotranscriber.workers.TranscriptionWorker
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

const val NOTIFICATION_CHANNEL_ID = "audio_record_channel"
const val NOTIFICATION_ID = 101

@AndroidEntryPoint
class RecordingService : Service() {


    @Inject
    lateinit var statusManager: RecordingStatusManager

    @Inject
    lateinit var sessionRepository: RecordingSessionRepository

    @Inject
    lateinit var audioFocusManager: AudioFocusManager
    private val chunkingIntervalMillis = 30000L

    private lateinit var phoneCallReceiver: PhoneCallReceiver

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var recorder: MediaRecorder? = null
    private var recordingJob: Job? = null
    private var currentSession: RecordingSession? = null
    private var currentChunkStartTime: Long = 0L

    private var currentStartTime: Long = 0L
    private var lastAudioInputTime: Long = 0L
    private val SILENCE_THRESHOLD_AMPLITUDE = 500
    private val SILENCE_WARNING_MILLIS = 10000L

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
        return START_STICKY
    }

    private fun startRecording() {
        if (statusManager.sessionId.value != 0L) return

        if (!checkLowStorage()) {
            statusManager.setLowStorageError()
            return
        }

        if (!requestAndRegisterFocus()) {
            statusManager.updateStatus(
                SessionStatus.PAUSED_FOCUS_LOSS,
                "Failed to get audio focus."
            )
            return
        }

        serviceScope.launch {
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

                startForeground(
                    NOTIFICATION_ID,
                    createNotification(SessionStatus.RECORDING, "Recording...")
                )

                registerEdgeCaseReceivers()
                startRecordingLoop()
            }
        }
    }

    private fun resumeRecording() {
        if (statusManager.currentStatus.value == SessionStatus.PAUSED_CALL ||
            statusManager.currentStatus.value == SessionStatus.PAUSED_FOCUS_LOSS
        ) {

            if (statusManager.currentStatus.value == SessionStatus.PAUSED_FOCUS_LOSS) {
                if (!requestAndRegisterFocus()) return
            }

            startNewChunk(isResuming = true)

            statusManager.updateStatus(SessionStatus.RECORDING, "Recording...")
            updateNotification()

            if (recordingJob?.isActive != true) startRecordingLoop()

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

            startNewChunk(isResuming = false)
            currentChunkStartTime = System.currentTimeMillis()
            while (isActive) {

                val duration = System.currentTimeMillis() - currentStartTime
                statusManager.updateDuration(duration)

                checkSilentAudio()
                val chunkDuration = System.currentTimeMillis() - currentChunkStartTime
                if (chunkDuration >= chunkingIntervalMillis) {

                    startNewChunk(isResuming = false)
                    currentChunkStartTime = System.currentTimeMillis()
                }

                delay(1000L)
            }
        }
    }

    private fun checkSilentAudio() {
        val maxAmplitude = recorder?.maxAmplitude ?: 0
        val currentTime = System.currentTimeMillis()


        if (maxAmplitude > SILENCE_THRESHOLD_AMPLITUDE) {
            lastAudioInputTime = currentTime

            if (statusManager.currentStatus.value == SessionStatus.WARNING) {
                statusManager.updateStatus(SessionStatus.RECORDING, "Recording...")
                updateNotification()
            }
            return
        }

        val silenceDuration = currentTime - lastAudioInputTime

        if (silenceDuration >= SILENCE_WARNING_MILLIS && statusManager.currentStatus.value == SessionStatus.RECORDING) {

            statusManager.updateStatus(
                SessionStatus.WARNING,
                "No audio detected - Check microphone"
            )
            updateNotification()
        }
    }

    private fun startNewChunk(isResuming: Boolean) {
        val sessionId = currentSession?.id ?: return

        if (recorder != null) {
            val chunkDuration = System.currentTimeMillis() - currentChunkStartTime
            try {
                recorder?.stop()
            } catch (e: IllegalStateException) {
                Log.w(
                    "MediaRecorder",
                    "Stop failed due to IllegalState (Not started/stopped). Ignoring and releasing."
                )
            } catch (e: RuntimeException) {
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
                    ),
                    durationMillis = chunkDuration,
                    transcriptionStatus = "PENDING"
                )
                sessionRepository.insertChunk(previousChunkEntity)
            }
        }

        val chunkIndex = (currentSession?.lastChunkIndex ?: 0) + 1
        val filePath = getChunkFilePath(sessionId, chunkIndex)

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

            try {
                prepare()
                start()
            } catch (e: Exception) {
                statusManager.updateStatus(SessionStatus.ERROR, "Recorder error: ${e.message}")
                stopRecording()
            }
        }

        serviceScope.launch {
            currentSession?.copy(lastChunkIndex = chunkIndex)?.let {
                currentSession = it
                sessionRepository.updateSession(it)
                // TODO: Insert AudioChunkEntity into DB
            }
        }
        currentChunkStartTime = System.currentTimeMillis()
    }

    private fun checkLowStorage(): Boolean {
        val stat = StatFs(Environment.getExternalStorageDirectory().path)
        val availableBytes = stat.availableBlocksLong * stat.blockSizeLong
        val requiredBytes = 50 * 1024 * 1024L // Example: Require 50MB free
        return availableBytes > requiredBytes
    }

    private fun getChunkFilePath(sessionId: Long, index: Int): String {
        val storageDir = File(filesDir, "audio_sessions/$sessionId")
        storageDir.mkdirs()
        return File(storageDir, "chunk_$index.mp4").absolutePath
    }

    private fun requestAndRegisterFocus(): Boolean {
        return audioFocusManager.requestFocus(
            onLost = { handleAudioFocusLoss() },
            onGained = { resumeRecording() }
        )
    }

    private fun handleAudioFocusLoss() {

        if (statusManager.currentStatus.value != SessionStatus.PAUSED_CALL) {
            pauseRecording(isPhoneCall = false)
        }
    }

    private fun pauseRecording(isPhoneCall: Boolean = false) {

        if (statusManager.currentStatus.value != SessionStatus.RECORDING &&
            statusManager.currentStatus.value != SessionStatus.WARNING
        ) return


        recorder?.stop()
        recorder?.release()
        recorder = null
        recordingJob?.cancel()

        val newStatus =
            if (isPhoneCall) SessionStatus.PAUSED_CALL else SessionStatus.PAUSED_FOCUS_LOSS
        val message = if (isPhoneCall) "Paused - Phone call" else "Paused - Audio focus lost"

        serviceScope.launch {
            currentSession?.copy(isPaused = true, status = newStatus)?.let {
                currentSession = it
                sessionRepository.updateSession(it)
            }
        }

        statusManager.updateStatus(newStatus, message)
        updateNotification()
    }


    private fun registerEdgeCaseReceivers() {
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

    private fun stopRecording() {
        recordingJob?.cancel()
        recorder?.stop()
        recorder?.release()
        recorder = null

        serviceScope.launch {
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

                } catch (e: Exception) {
                    Log.e("WorkManager", "WCouldn't start worker ${e.message}")
                }
            }
        }

        statusManager.reset()
        stopForeground(true)
        stopSelf()
    }

    private fun createNotification(
        status: SessionStatus,
        message: String
    ): android.app.Notification {
        val intent = Intent(this, MainActivity::class.java)
        val pendingIntent: PendingIntent =
            PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE)

        val builder = NotificationCompat.Builder(this, NOTIFICATION_CHANNEL_ID)
            .setContentTitle("TwinMind Recorder")
            .setContentText(message)
            .setSmallIcon(R.drawable.outline_notifications_24)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .addAction(createStopAction())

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
        val icon =
            if (action == Actions.PAUSE) R.drawable.outline_notifications_24 else R.drawable.ic_launcher_foreground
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
        return NotificationCompat.Action(
            R.drawable.outline_notifications_24,
            "Stop",
            stopPendingIntent
        )
    }

    private fun updateNotification() {
        val notificationManager =
            ContextCompat.getSystemService(this, NotificationManager::class.java)

        if (notificationManager == null) return // Safety check

        val status = statusManager.currentStatus.value
        val message = statusManager.currentMessage.value

        val notification = createNotification(status, message)

        notificationManager.notify(NOTIFICATION_ID, notification)
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
        unregisterEdgeCaseReceivers()
        recorder?.release()
    }
}
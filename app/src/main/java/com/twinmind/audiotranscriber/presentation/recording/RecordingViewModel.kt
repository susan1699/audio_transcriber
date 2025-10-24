package com.twinmind.audiotranscriber.presentation.recording


import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.twinmind.audiotranscriber.domain.model.SessionStatus
import com.twinmind.audiotranscriber.recording.RecordingService
import com.twinmind.audiotranscriber.recording.RecordingStatusManager
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.util.concurrent.TimeUnit
import javax.inject.Inject

data class RecordingUiState(
    val statusText: String = "Stopped",
    val timer: String = "00:00",
    val isRecording: Boolean = false,
    val isPaused: Boolean = false,
    val sessionId: Long = 0L,
    val showWarning: Boolean = false,
    val isLowStorage: Boolean = false
)

@HiltViewModel
class RecordingViewModel @Inject constructor(
    private val statusManager: RecordingStatusManager,
    @ApplicationContext private val appContext: Context // Needed to send service intents
) : ViewModel() {

    // 1. Timer formatter
    private val timerFlow = statusManager.currentDurationMillis.map { duration ->
        val minutes = TimeUnit.MILLISECONDS.toMinutes(duration) % 60
        val seconds = TimeUnit.MILLISECONDS.toSeconds(duration) % 60
        String.format("%02d:%02d", minutes, seconds)
    }

    // 2. Combine all necessary flows into one UiState (Best practice for Compose)
    val uiState = combine(
        statusManager.currentStatus,
        statusManager.currentMessage,
        timerFlow,
        statusManager.sessionId,
        statusManager.isLowStorage
    ) { status, message, timer, sessionId, isLowStorage ->
        val statusText = when (status) {
            SessionStatus.PAUSED_CALL -> "Paused - Phone call"
            SessionStatus.PAUSED_FOCUS_LOSS -> "Paused - Audio focus lost"
            SessionStatus.RECORDING -> message // Use the message for silent warning
            else -> status.name
        }

        RecordingUiState(
            statusText = statusText,
            timer = timer,
            isRecording = status == SessionStatus.RECORDING || status == SessionStatus.WARNING,
            isPaused = status == SessionStatus.PAUSED_CALL || status == SessionStatus.PAUSED_FOCUS_LOSS,
            sessionId = sessionId,
            showWarning = status == SessionStatus.WARNING,
            isLowStorage = isLowStorage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = RecordingUiState()
    )

    // 3. User Intents (Events)
    fun sendServiceAction(action: RecordingService.Actions) {
        val intent = Intent(appContext, RecordingService::class.java).apply {
            this.action = action.toString()
        }
        // Use startForegroundService to ensure the service starts immediately
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            appContext.startForegroundService(intent)
        } else {
            appContext.startService(intent)
        }
    }
}
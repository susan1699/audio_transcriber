package com.twinmind.audiotranscriber.recording


import com.twinmind.audiotranscriber.domain.model.SessionStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

// Singleton to hold the entire state of the active recording session.
// Injected into the Service and consumed by the ViewModel.
@Singleton
class RecordingStatusManager @Inject constructor() {

    // --- Core State (Exposed to UI via ViewModel) ---

    // Holds the session ID (0 if no session is active)
    private val _sessionId = MutableStateFlow<Long>(0L)
    val sessionId: StateFlow<Long> = _sessionId.asStateFlow()

    // Holds the current status for UI display (e.g., "Recording", "Paused - Phone Call")
    private val _currentStatus = MutableStateFlow<SessionStatus>(SessionStatus.STOPPED)
    val currentStatus: StateFlow<SessionStatus> = _currentStatus.asStateFlow()

    // Live counter for the recording timer (updates every second)
    private val _currentDurationMillis = MutableStateFlow<Long>(0L)
    val currentDurationMillis: StateFlow<Long> = _currentDurationMillis.asStateFlow()

    // Warning/Error messages to show in the UI (e.g., "No audio detected")
    private val _currentMessage = MutableStateFlow<String>("")
    val currentMessage: StateFlow<String> = _currentMessage.asStateFlow()

    // Flag for low storage error
    private val _isLowStorage = MutableStateFlow<Boolean>(false)
    val isLowStorage: StateFlow<Boolean> = _isLowStorage.asStateFlow()


    // --- Public Mutators (Called ONLY by the Service) ---

    fun startNewSession(id: Long, startTimeMillis: Long) {
        _sessionId.value = id
        _currentStatus.value = SessionStatus.RECORDING
        _currentDurationMillis.value = 0L // Reset timer
        _currentMessage.value = "Recording..." // Clear any previous error
        _isLowStorage.value = false
    }

    fun updateStatus(newStatus: SessionStatus, message: String = "") {
        _currentStatus.value = newStatus
        _currentMessage.value = message
    }

    fun updateDuration(duration: Long) {
        _currentDurationMillis.value = duration
    }

    fun setLowStorageError() {
        _isLowStorage.value = true
        updateStatus(SessionStatus.STOPPED, "Recording stopped - Low storage")
        // The Service must call stopRecording() after this
    }

    fun reset() {
        _sessionId.value = 0L
        _currentStatus.value = SessionStatus.STOPPED
        _currentDurationMillis.value = 0L
        _currentMessage.value = "Stopped"
        _isLowStorage.value = false
    }
}
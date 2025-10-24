package com.twinmind.audiotranscriber.recording

import com.twinmind.audiotranscriber.domain.model.SessionStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RecordingStatusManager @Inject constructor() {


    private val _sessionId = MutableStateFlow<Long>(0L)
    val sessionId: StateFlow<Long> = _sessionId.asStateFlow()

    private val _currentStatus = MutableStateFlow<SessionStatus>(SessionStatus.STOPPED)
    val currentStatus: StateFlow<SessionStatus> = _currentStatus.asStateFlow()

    private val _currentDurationMillis = MutableStateFlow<Long>(0L)
    val currentDurationMillis: StateFlow<Long> = _currentDurationMillis.asStateFlow()

    private val _currentMessage = MutableStateFlow<String>("")
    val currentMessage: StateFlow<String> = _currentMessage.asStateFlow()

    private val _isLowStorage = MutableStateFlow<Boolean>(false)
    val isLowStorage: StateFlow<Boolean> = _isLowStorage.asStateFlow()


    fun startNewSession(id: Long, startTimeMillis: Long) {
        _sessionId.value = id
        _currentStatus.value = SessionStatus.RECORDING
        _currentDurationMillis.value = 0L
        _currentMessage.value = "Recording..."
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
    }

    fun reset() {
        _sessionId.value = 0L
        _currentStatus.value = SessionStatus.STOPPED
        _currentDurationMillis.value = 0L
        _currentMessage.value = "Stopped"
        _isLowStorage.value = false
    }
}
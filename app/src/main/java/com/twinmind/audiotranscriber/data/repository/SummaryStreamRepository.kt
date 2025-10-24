package com.twinmind.audiotranscriber.data.repository


import com.twinmind.audiotranscriber.domain.repository.RecordingSessionRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

data class SummaryStreamState(
    val sessionId: Long = 0,
    val summaryText: String = "",
    val isLoading: Boolean = false,
    val error: String? = null,
)

@Singleton
class SummaryStreamRepository @Inject constructor() {
    private val _streamState = MutableStateFlow(SummaryStreamState(isLoading = false))
    val streamState: StateFlow<SummaryStreamState> = _streamState.asStateFlow()
    fun updateSummaryStream(sessionId: Long, chunk: String) {
        _streamState.value = _streamState.value.copy(
            sessionId = sessionId,
            summaryText = _streamState.value.summaryText + chunk,
            isLoading = true,
            error = null
        )
    }

    fun updateSummaryError(sessionId: Long, error: String?) {
        _streamState.value = _streamState.value.copy(
            sessionId = sessionId,
            isLoading = false,
            error = error
        )
    }

    fun setStreamingCompleted(sessionId: Long) {
        _streamState.value = _streamState.value.copy(
            sessionId = sessionId,
            isLoading = false
        )
    }
}
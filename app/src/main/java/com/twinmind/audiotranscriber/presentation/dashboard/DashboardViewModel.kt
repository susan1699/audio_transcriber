package com.twinmind.audiotranscriber.presentation.dashboard


import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.twinmind.audiotranscriber.domain.model.RecordingSession
import com.twinmind.audiotranscriber.domain.repository.RecordingSessionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class DashboardViewModel @Inject constructor(
    sessionRepository: RecordingSessionRepository
) : ViewModel() {

    val sessions: StateFlow<List<RecordingSession>> = sessionRepository.getAllSessions()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )
}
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
    sessionRepository: RecordingSessionRepository // Hilt injects the Repository
) : ViewModel() {

    // Expose a StateFlow of all recording sessions from the database
    // This flow updates automatically whenever a session is added or modified in Room.
    val sessions: StateFlow<List<RecordingSession>> = sessionRepository.getAllSessions()
        .stateIn(
            scope = viewModelScope,
            // Start collecting immediately and keep the flow active as long as the VM is active
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )
}
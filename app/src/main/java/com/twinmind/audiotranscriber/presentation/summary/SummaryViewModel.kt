package com.twinmind.audiotranscriber.presentation.summary

import androidx.lifecycle.ViewModel
import com.twinmind.audiotranscriber.data.repository.SummaryStreamRepository
import com.twinmind.audiotranscriber.workers.SummaryWorker
import dagger.hilt.android.lifecycle.HiltViewModel
import androidx.work.OneTimeWorkRequest
import androidx.work.WorkManager
import android.content.Context
import com.twinmind.audiotranscriber.data.repository.SummaryStreamState
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow

@HiltViewModel
class SummaryViewModel @Inject constructor(
    private val summaryStreamRepository: SummaryStreamRepository,
    @ApplicationContext private val appContext: Context // Needed to schedule WorkManager
) : ViewModel() {

    // Expose the live streaming state directly from the Repository to the UI
    val streamState: StateFlow<SummaryStreamState> = summaryStreamRepository.streamState

    /**
     * Called when the SummaryScreen is first created for a session.
     * Checks the status and triggers the WorkManager if summary is pending.
     */
    fun loadSummary(sessionId: Long) {
        // Optimization: Check the stream state or the final DB summary status
        // If the summary is completed, fetch and display the final version from Room.

        // If the session is pending summary and not currently loading, start the worker.
        // For simplicity here, we always ensure the worker is queued if not done.
        if (streamState.value.sessionId != sessionId || !streamState.value.isLoading) {
            triggerSummaryWorker(sessionId)
        }
    }

    /**
     * Sends a request to WorkManager to start the summary generation.
     * This fulfills the requirement that the summary generation survives app kill.
     */
    private fun triggerSummaryWorker(sessionId: Long) {
        val summaryRequest: OneTimeWorkRequest = SummaryWorker.createRequest(sessionId)
        WorkManager.getInstance(appContext).enqueue(summaryRequest)

        // Immediately update local state to reflect loading status
        summaryStreamRepository.updateSummaryStream(sessionId, "")
    }

    /**
     * Called by the UI when the user taps 'Retry' on an error state.
     */
    fun retrySummaryGeneration(sessionId: Long) {
        // Clear the error state and re-trigger the WorkManager
        summaryStreamRepository.updateSummaryError(sessionId, null)
        triggerSummaryWorker(sessionId)
    }
}
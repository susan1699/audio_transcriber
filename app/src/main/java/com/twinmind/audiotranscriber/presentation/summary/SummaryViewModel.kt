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
    val streamState: StateFlow<SummaryStreamState> = summaryStreamRepository.streamState
    fun loadSummary(sessionId: Long) {
        if (streamState.value.sessionId != sessionId || !streamState.value.isLoading) {
            triggerSummaryWorker(sessionId)
        }
    }
    private fun triggerSummaryWorker(sessionId: Long) {
        val summaryRequest: OneTimeWorkRequest = SummaryWorker.createRequest(sessionId)
        WorkManager.getInstance(appContext).enqueue(summaryRequest)

        summaryStreamRepository.updateSummaryStream(sessionId, "")
    }
    fun retrySummaryGeneration(sessionId: Long) {
        summaryStreamRepository.updateSummaryError(sessionId, null)
        triggerSummaryWorker(sessionId)
    }
}
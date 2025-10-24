package com.twinmind.audiotranscriber.workers


import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.twinmind.audiotranscriber.domain.usecase.GenerateSummaryUseCase
import com.twinmind.audiotranscriber.data.repository.SummaryStreamRepository // To handle streaming updates
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

@HiltWorker
class SummaryWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val generateSummaryUseCase: GenerateSummaryUseCase,
    private val summaryStreamRepository: SummaryStreamRepository // To push streamed updates
) : CoroutineWorker(appContext, workerParams) {

    companion object {
        const val KEY_SESSION_ID = "session_id"
        // Use unique work to ensure only one summary generation task runs per session
        fun createRequest(sessionId: Long) = androidx.work.OneTimeWorkRequestBuilder<SummaryWorker>()
            .setInputData(workDataOf(KEY_SESSION_ID to sessionId))
            .setConstraints(androidx.work.Constraints.Builder().setRequiredNetworkType(androidx.work.NetworkType.CONNECTED).build())
            .build()
    }

    override suspend fun doWork(): Result {
        val sessionId = inputData.getLong(KEY_SESSION_ID, 0L)
        if (sessionId == 0L) return Result.failure()

        try {
            // Stream the summary generation to the UI via the SummaryStreamRepository
            generateSummaryUseCase(sessionId).collect { summaryChunk ->
                // Requirement: Update the UI as and when the summary response comes.
                summaryStreamRepository.updateSummaryStream(sessionId, summaryChunk)
            }
            summaryStreamRepository.setStreamingCompleted(sessionId)
            return Result.success()
        } catch (e: Exception) {
            // Requirement: Show specific error message
            summaryStreamRepository.updateSummaryError(sessionId, e.message ?: "Failed to generate summary.")
            return Result.failure()
        }
    }
}
package com.twinmind.audiotranscriber.workers

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import androidx.work.BackoffPolicy // Import BackoffPolicy
import androidx.work.WorkRequest // Import WorkRequest
import com.twinmind.audiotranscriber.domain.usecase.ProcessTranscriptionUseCase
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.delay
import java.util.concurrent.TimeUnit

@HiltWorker
class TranscriptionWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val processTranscriptionUseCase: ProcessTranscriptionUseCase
) : CoroutineWorker(appContext, workerParams) {

    companion object {
        const val KEY_SESSION_ID = "session_id"

        fun createRequest(sessionId: Long) = androidx.work.OneTimeWorkRequest.Builder(TranscriptionWorker::class.java)
            .setInputData(workDataOf(KEY_SESSION_ID to sessionId))
            .setBackoffCriteria(
                BackoffPolicy.LINEAR,
                // CORRECTED: Use a value known to be accepted as Long, or explicitly define the minimum time.
                // WorkRequest.MIN_BACKOFF_MILLIS is a Long (10000L).
                // We ensure it's provided with the correct type:
                10000L, // 10 seconds (WorkRequest.MIN_BACKOFF_MILLIS value)
                TimeUnit.MILLISECONDS // Specify the unit
            )
            .build()
    }

    override suspend fun doWork(): Result {
        val sessionId = inputData.getLong(KEY_SESSION_ID, 0L)
        if (sessionId == 0L) return Result.failure()

        return try {
            // 🔥 FIX 1: Assume processTranscriptionUseCase returns Boolean (true for success)
            val transcriptionSuccess = processTranscriptionUseCase(sessionId)

            if (transcriptionSuccess) {
                // 🔥 FIX 2: Only schedule SummaryWorker IF transcription was a SUCCESS
                val summaryRequest = SummaryWorker.createRequest(sessionId)
                androidx.work.WorkManager.getInstance(applicationContext).enqueue(summaryRequest)
                Result.success()
            } else {
                // If the UseCase executed but reported partial failure (e.g., API token expired)
                // It will trigger the external catch block which handles retries.
                throw IllegalStateException("Transcription failed, forcing worker retry logic.")
            }

        } catch (e: Exception) {
            // Retry up to 3 times
            return if (runAttemptCount < 3) {
                delay(5000)
                Result.retry()
            } else {
                // After final failure, the UseCase should have updated the DB status to FAILED
                Result.failure()
            }
        }
    }
}
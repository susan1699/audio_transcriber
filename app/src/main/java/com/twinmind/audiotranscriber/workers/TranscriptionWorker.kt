package com.twinmind.audiotranscriber.workers

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.BackoffPolicy
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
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

        fun createRequest(sessionId: Long) =
            androidx.work.OneTimeWorkRequest.Builder(TranscriptionWorker::class.java)
                .setInputData(workDataOf(KEY_SESSION_ID to sessionId))
                .setBackoffCriteria(
                    BackoffPolicy.LINEAR,
                    10000L,
                    TimeUnit.MILLISECONDS
                )
                .build()
    }

    override suspend fun doWork(): Result {
        val sessionId = inputData.getLong(KEY_SESSION_ID, 0L)
        if (sessionId == 0L) return Result.failure()

        return try {
            val transcriptionSuccess = processTranscriptionUseCase(sessionId)

            if (transcriptionSuccess) {
                val summaryRequest = SummaryWorker.createRequest(sessionId)
                androidx.work.WorkManager.getInstance(applicationContext).enqueue(summaryRequest)
                Result.success()
            } else {
                throw IllegalStateException("Transcription failed, forcing worker retry logic.")
            }

        } catch (e: Exception) {
            return if (runAttemptCount < 3) {
                delay(5000)
                Result.retry()
            } else {
                Result.failure()
            }
        }
    }
}
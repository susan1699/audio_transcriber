package com.twinmind.audiotranscriber.domain.usecase

import com.twinmind.audiotranscriber.data.remote.LLMApi
import com.twinmind.audiotranscriber.domain.model.SessionStatus
import com.twinmind.audiotranscriber.domain.repository.RecordingSessionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import javax.inject.Inject

class GenerateSummaryUseCase @Inject constructor(
    private val sessionRepository: RecordingSessionRepository,
    private val llmApi: LLMApi
) {
    operator fun invoke(sessionId: Long): Flow<String> = flow {
        val session = sessionRepository.getSessionById(sessionId)
        val fullTranscript = session?.fullTranscript
            ?: throw IllegalStateException("Transcript not found for summarization.") // Use the real transcript
        // 1. Fetch all transcribed chunks from Room and stitch them into one 'fullTranscript'
        // 1. Update session status to IN_PROGRESS
        sessionRepository.updateSession(session.copy(status = SessionStatus.SUMMARY_IN_PROGRESS))

        // 2. Call the streaming API with the real transcript
        llmApi.generateSummaryStream(fullTranscript).collect { chunk ->
            emit(chunk) // Pass the stream chunk up to the SummaryWorker
        }
        // 3. Final status update after streaming is complete
        // The SummaryWorker calls setStreamingCompleted on the repository,
        // but we ensure the session status is finalized here.
        sessionRepository.updateSession(
            session.copy(status = SessionStatus.COMPLETED)
        )
    }
}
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

        sessionRepository.updateSession(session.copy(status = SessionStatus.SUMMARY_IN_PROGRESS))

        llmApi.generateSummaryStream(fullTranscript).collect { chunk ->
            emit(chunk) // Pass the stream chunk up to the SummaryWorker
        }

        sessionRepository.updateSession(
            session.copy(status = SessionStatus.COMPLETED)
        )
    }
}
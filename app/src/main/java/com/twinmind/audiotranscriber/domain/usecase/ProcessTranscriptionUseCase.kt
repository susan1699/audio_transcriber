package com.twinmind.audiotranscriber.domain.usecase

import com.twinmind.audiotranscriber.data.remote.LLMApi
import com.twinmind.audiotranscriber.domain.repository.RecordingSessionRepository

import javax.inject.Inject

import com.twinmind.audiotranscriber.domain.model.SessionStatus


class ProcessTranscriptionUseCase @Inject constructor(
    private val sessionRepository: RecordingSessionRepository,
    private val llmApi: LLMApi
) {

    suspend operator fun invoke(sessionId: Long): Boolean {
        val session = sessionRepository.getSessionById(sessionId) ?: return false

        sessionRepository.updateSession(session.copy(status = SessionStatus.TRANSCRIPTION_IN_PROGRESS))

        val chunks = sessionRepository.getPendingChunks(sessionId)

        val fullTranscript = StringBuilder()
        var allSuccess = true

        for (chunk in chunks.sortedBy { it.chunkIndex }) {
            try {
                val response = llmApi.transcribeAudio(chunk.filePath)

                if (response.isSuccess) {
                    fullTranscript.append(response.text).append(" ")

                    sessionRepository.updateChunk(
                        chunk.copy(
                            transcribedText = response.text,
                            transcriptionStatus = "SUCCESS"
                        )
                    )
                } else {
                    allSuccess = false
                    break
                }
            } catch (e: Exception) {
                allSuccess = false
                break
            }
        }

        val finalStatus =
            if (allSuccess) SessionStatus.SUMMARY_PENDING else SessionStatus.TRANSCRIPTION_FAILED
        val finalSession = session.copy(
            status = finalStatus,
            fullTranscript = if (allSuccess) fullTranscript.toString().trim() else null
        )
        sessionRepository.updateSession(finalSession)

        return allSuccess
    }
}


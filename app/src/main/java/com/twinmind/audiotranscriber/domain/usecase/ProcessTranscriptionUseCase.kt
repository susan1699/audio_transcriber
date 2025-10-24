package com.twinmind.audiotranscriber.domain.usecase

import com.twinmind.audiotranscriber.data.remote.LLMApi
import com.twinmind.audiotranscriber.domain.repository.RecordingSessionRepository

import javax.inject.Inject

import com.twinmind.audiotranscriber.domain.model.SessionStatus


class ProcessTranscriptionUseCase @Inject constructor(
    private val sessionRepository: RecordingSessionRepository,
    private val llmApi: LLMApi
) {
    /**
     * Orchestrates transcription for all pending chunks in a session.
     * @return true if ALL chunks were successfully transcribed; false otherwise.
     */
    suspend operator fun invoke(sessionId: Long): Boolean {
        val session = sessionRepository.getSessionById(sessionId) ?: return false

        // 1. Update status
        sessionRepository.updateSession(session.copy(status = SessionStatus.TRANSCRIPTION_IN_PROGRESS))

        // Assume you have implemented getPendingChunks in the Repository/DAO:
        val chunks = sessionRepository.getPendingChunks(sessionId)

//        if (chunks.isEmpty()) {
//            // If the list is empty, update status to FAILED or ERROR.
//            sessionRepository.updateSession(session.copy(status = SessionStatus.TRANSCRIPTION_FAILED))
//            return false // Signal failure, preventing the SummaryWorker from running prematurely.
//        }
        val fullTranscript = StringBuilder()
        var allSuccess = true

        for (chunk in chunks.sortedBy { it.chunkIndex }) {
            try {
                // 2. API Call (Hugging Face)
                val response = llmApi.transcribeAudio(chunk.filePath)

                if (response.isSuccess) {
                    fullTranscript.append(response.text).append(" ")

                    // 3. Update Chunk status in DB
                    sessionRepository.updateChunk(
                        chunk.copy(
                            transcribedText = response.text,
                            transcriptionStatus = "SUCCESS"
                        )
                    )
                } else {
                    // API call failed for this chunk (e.g., HF API returns 500)
                    allSuccess = false
                    break
                }
            } catch (e: Exception) {
                // Network or I/O error occurred
                allSuccess = false
                break
            }
        }

        // 4. Final Session Status Update
        val finalStatus = if (allSuccess) SessionStatus.SUMMARY_PENDING else SessionStatus.TRANSCRIPTION_FAILED
        val finalSession = session.copy(
            status = finalStatus,
            fullTranscript = if (allSuccess) fullTranscript.toString().trim() else null
        )
        sessionRepository.updateSession(finalSession)

        // 5. 🔥 Return status to the Worker for retry decision
        return allSuccess
    }
}


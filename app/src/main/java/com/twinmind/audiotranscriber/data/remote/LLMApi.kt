package com.twinmind.audiotranscriber.data.remote

import kotlinx.coroutines.flow.Flow

/**
 * Data class representing the clean response from the Transcription API.
 * Used by the Domain Layer to handle success/failure and data mapping.
 */
data class TranscriptionResponse(
    val chunkId: Long,
    val text: String,
    val isSuccess: Boolean
)

interface LLMApi {
    // 🔥 FIXED: Now returns the TranscriptionResponse data class for robust error handling.
    suspend fun transcribeAudio(chunkFilePath: String): TranscriptionResponse

    // For Streaming Summary
    fun generateSummaryStream(fullTranscript: String): Flow<String>
}


package com.twinmind.audiotranscriber.data.remote

import kotlinx.coroutines.flow.Flow

data class TranscriptionResponse(
    val chunkId: Long,
    val text: String,
    val isSuccess: Boolean
)

interface LLMApi {
    suspend fun transcribeAudio(chunkFilePath: String): TranscriptionResponse

    fun generateSummaryStream(fullTranscript: String): Flow<String>
}


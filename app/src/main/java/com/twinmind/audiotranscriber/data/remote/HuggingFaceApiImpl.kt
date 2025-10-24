package com.twinmind.audiotranscriber.data.remote

import com.squareup.moshi.JsonAdapter
import com.twinmind.audiotranscriber.core.Constants
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File
import javax.inject.Inject
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
class HuggingFaceApiImpl @Inject constructor(
    private val api: HuggingFaceApi,
    private val moshi: Moshi
) : LLMApi {
    private val transcriptionAdapter: JsonAdapter<TranscriptionResultDto> =
        moshi.adapter(TranscriptionResultDto::class.java)

    override suspend fun transcribeAudio(chunkFilePath: String): TranscriptionResponse {
        val file = File(chunkFilePath)

        if (!file.exists()) {
            return TranscriptionResponse(
                chunkId = 0, // Placeholder
                text = "File not found locally: $chunkFilePath",
                isSuccess = false
            )
        }

        val audioBody = file.asRequestBody("audio/mpeg".toMediaTypeOrNull())

        return try {
            val responseBody = api.transcribeAudio(
                url = Constants.HF_BASE_URL + Constants.ASR_ENDPOINT,
                token = "Bearer ${Constants.HF_TOKEN}",
                audioFile = audioBody
            )
            val jsonString = responseBody.string()

            val resultDto = transcriptionAdapter.fromJson(jsonString)
            if (resultDto == null || resultDto.text.isNullOrEmpty()) {
                throw IllegalStateException("Transcription API returned empty or null text.")
            }

            TranscriptionResponse(
                chunkId = file.hashCode().toLong(),
                text = resultDto.text,
                isSuccess = true
            )
        } catch (e: Exception) {
            TranscriptionResponse(
                chunkId = file.hashCode().toLong(),
                text = "Network/Parsing Error: ${e.message}",
                isSuccess = false
            )
        }
    }

    override fun generateSummaryStream(fullTranscript: String): Flow<String> = flow {
        try {
            val requestBody = SummarisationRequestDto(inputs = fullTranscript)

            val results = api.summariseText(
                url = Constants.HF_BASE_URL + Constants.SUMMARIZER_ENDPOINT,
                token = "Bearer ${Constants.HF_TOKEN}",
                payload = requestBody
            )

            val finalSummary = results.firstOrNull()?.summary_text
                ?: throw IllegalStateException("No summary text received.")

            emit(finalSummary)


        } catch (e: Exception) {
            emit("ERROR: Failed to reach summarization service: ${e.message}")
            throw e
        }
    }
}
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


    // 1. Transcription API Implementation
    override suspend fun transcribeAudio(chunkFilePath: String): TranscriptionResponse {
        val file = File(chunkFilePath)

        // Ensure the file exists before attempting to upload
        if (!file.exists()) {
            return TranscriptionResponse(
                chunkId = 0, // Placeholder
                text = "File not found locally: $chunkFilePath",
                isSuccess = false
            )
        }

        // 1. Create a RequestBody from the binary file (Content-Type: audio/wav)
        val audioBody = file.asRequestBody("audio/mpeg".toMediaTypeOrNull())

        return try {
            // 2. Call the Retrofit service with the dynamic URL and body
            val responseBody = api.transcribeAudio(
                url = Constants.HF_BASE_URL + Constants.ASR_ENDPOINT,
                token = "Bearer ${Constants.HF_TOKEN}",
                audioFile = audioBody
            )
            val jsonString = responseBody.string()

            // 2. Manually parse the JSON string into the DTO
            val resultDto = transcriptionAdapter.fromJson(jsonString)
            if (resultDto == null || resultDto.text.isNullOrEmpty()) {
                throw IllegalStateException("Transcription API returned empty or null text.")
            }

            // 3. Map DTO to Domain Response
            TranscriptionResponse(
                chunkId = file.hashCode().toLong(),
                text = resultDto.text,
                isSuccess = true
            )
        } catch (e: Exception) {
            // Handle parsing, I/O, or network errors
            TranscriptionResponse(
                chunkId = file.hashCode().toLong(),
                text = "Network/Parsing Error: ${e.message}",
                isSuccess = false
            )
        }
    }

    // 2. Summarization API Implementation
    override fun generateSummaryStream(fullTranscript: String): Flow<String> = flow {
        try {
            // HF Bart does NOT support streaming. We implement the call and then stream the result locally.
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
            // If the API call fails, send an error message chunk
            emit("ERROR: Failed to reach summarization service: ${e.message}")
            throw e
        }
    }
}
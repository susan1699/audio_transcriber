package com.twinmind.audiotranscriber.data.remote


import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Url

interface HuggingFaceApi {

    // 1. Transcription (ASR): Requires binary audio file upload (Content-Type: audio/wav)
    @POST
    suspend fun transcribeAudio(
        @Url url: String, // Full URL including model endpoint
        @Header("Authorization") token: String,
        @Body audioFile: RequestBody
    ): ResponseBody // DTO to capture the response JSON

    // 2. Summarization: Requires JSON input payload
    @POST
    suspend fun summariseText(
        @Url url: String, // Full URL including model endpoint
        @Header("Authorization") token: String,
        @Body payload: SummarisationRequestDto
    ): List<SummaryResultDto> // The API returns a list containing one summary object
}

// Data Transfer Objects (DTOs) for the API response/request structure
data class TranscriptionResultDto(
    val text: String
)

data class SummarisationRequestDto(
    val inputs: String
)

data class SummaryResultDto(
    val summary_text: String
)
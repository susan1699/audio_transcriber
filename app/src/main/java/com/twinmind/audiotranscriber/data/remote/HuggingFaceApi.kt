package com.twinmind.audiotranscriber.data.remote


import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Url

interface HuggingFaceApi {
    @POST
    suspend fun transcribeAudio(
        @Url url: String,
        @Header("Authorization") token: String,
        @Body audioFile: RequestBody
    ): ResponseBody
    @POST
    suspend fun summariseText(
        @Url url: String,
        @Header("Authorization") token: String,
        @Body payload: SummarisationRequestDto
    ): List<SummaryResultDto>
}
data class TranscriptionResultDto(
    val text: String
)

data class SummarisationRequestDto(
    val inputs: String
)

data class SummaryResultDto(
    val summary_text: String
)
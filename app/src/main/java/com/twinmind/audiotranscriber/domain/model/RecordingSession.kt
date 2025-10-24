package com.twinmind.audiotranscriber.domain.model

data class RecordingSession(
    val id: Long = 0,
    val title: String,
    val startTimeMillis: Long,
    val endTimeMillis: Long? = null,
    val durationMillis: Long = 0,
    val status: SessionStatus = SessionStatus.STOPPED,
    val isPaused: Boolean = false,

    // Transcription/Chunk Management
    val lastChunkIndex: Int = 0,
    val totalChunkCount: Int = 0,

    // Summary Fields
    val fullTranscript: String? = null,
    val summaryTitle: String? = null,
    val summaryContent: String? = null,
    val actionItems: List<String> = emptyList(),
    val keyPoints: List<String> = emptyList(),
)

enum class SessionStatus {
    STOPPED,
    RECORDING,
    PAUSED_CALL,
    PAUSED_FOCUS_LOSS,
    WARNING,

    // Post-Recording Processing States
    PENDING_TRANSCRIPTION,
    TRANSCRIPTION_IN_PROGRESS,
    TRANSCRIPTION_FAILED,

    SUMMARY_PENDING,
    SUMMARY_IN_PROGRESS,
    SUMMARY_FAILED,

    ERROR,

    COMPLETED
}
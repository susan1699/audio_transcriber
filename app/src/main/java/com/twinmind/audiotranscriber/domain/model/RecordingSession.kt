package com.twinmind.audiotranscriber.domain.model

/**
 * Core business model representing a single recorded meeting session.
 * Used exclusively by the Domain and Presentation layers.
 */
data class RecordingSession(
    val id: Long = 0,
    val title: String,
    val startTimeMillis: Long,
    val endTimeMillis: Long? = null,
    val durationMillis: Long = 0,
    val status: SessionStatus = SessionStatus.STOPPED, // Tracks the overall state
    val isPaused: Boolean = false, // Tracks the temporary pause state (Call/Focus)

    // Transcription/Chunk Management
    val lastChunkIndex: Int = 0, // Index of the last successfully recorded chunk
    val totalChunkCount: Int = 0,

    // Summary Fields
    val fullTranscript: String? = null, // The fully stitched, final transcript
    val summaryTitle: String? = null,
    val summaryContent: String? = null, // The final, structured summary text
    val actionItems: List<String> = emptyList(),
    val keyPoints: List<String> = emptyList(),
)

/**
 * Defines the comprehensive states a recording session can be in,
 * driving UI display and background process orchestration.
 */
enum class SessionStatus {
    // Recording States
    STOPPED,
    RECORDING,
    PAUSED_CALL, // Paused - Incoming/Outgoing phone call
    PAUSED_FOCUS_LOSS, // Paused - Audio focus lost to another app
    WARNING, // Recording, but with a warning (e.g., Silent Audio Detected)

    // Post-Recording Processing States
    PENDING_TRANSCRIPTION,
    TRANSCRIPTION_IN_PROGRESS,
    TRANSCRIPTION_FAILED,

    SUMMARY_PENDING,
    SUMMARY_IN_PROGRESS,
    SUMMARY_FAILED,

    ERROR, // Represents a fatal application or service failure

    COMPLETED
}
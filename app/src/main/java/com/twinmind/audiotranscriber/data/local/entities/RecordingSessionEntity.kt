package com.twinmind.audiotranscriber.data.local.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "sessions")
data class RecordingSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val startTimeMillis: Long,
    val endTimeMillis: Long? = null,
    val durationMillis: Long = 0,
    val sessionStatus: String, // Maps to SessionStatus enum string
    val isPaused: Boolean = false,
    val lastChunkIndex: Int = 0,
    val fullTranscript: String? = null
)
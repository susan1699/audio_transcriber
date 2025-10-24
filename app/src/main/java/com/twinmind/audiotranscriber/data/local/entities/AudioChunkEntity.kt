package com.twinmind.audiotranscriber.data.local.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "chunks")
data class AudioChunkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long, // Foreign key to RecordingSession
    val chunkIndex: Int, // Order of the chunk (0, 1, 2...)
    val filePath: String, // Local storage path for the .mp4 file
    val durationMillis: Long,
    val transcribedText: String? = null,
    val transcriptionStatus: String = "PENDING" // PENDING, SUCCESS, FAILED
)
package com.twinmind.audiotranscriber.data.local.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "chunks")
data class AudioChunkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val chunkIndex: Int,
    val filePath: String,
    val durationMillis: Long,
    val transcribedText: String? = null,
    val transcriptionStatus: String = "PENDING"
)
package com.twinmind.audiotranscriber.domain.repository



import com.twinmind.audiotranscriber.data.local.entities.AudioChunkEntity
import com.twinmind.audiotranscriber.domain.model.RecordingSession
import kotlinx.coroutines.flow.Flow

interface RecordingSessionRepository {
    fun getAllSessions(): Flow<List<RecordingSession>>
    suspend fun insertSession(session: RecordingSession): Long
    suspend fun updateSession(session: RecordingSession)
    suspend fun getSessionById(sessionId: Long): RecordingSession?
    suspend fun getActiveSession(): RecordingSession?
    // Add chunk related methods later
    suspend fun insertChunk(chunk: AudioChunkEntity)

    suspend fun getPendingChunks(sessionId: Long): List<AudioChunkEntity>
    suspend fun updateChunk(chunk: AudioChunkEntity)
}
package com.twinmind.audiotranscriber.data.local


import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.twinmind.audiotranscriber.data.local.entities.AudioChunkEntity
import com.twinmind.audiotranscriber.data.local.entities.RecordingSessionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SessionDao {
    @Query("SELECT * FROM sessions WHERE id = :sessionId")
    suspend fun getSessionById(sessionId: Long): RecordingSessionEntity?
    // For Dashboard: Get all sessions, ordered by date
    @Query("SELECT * FROM sessions ORDER BY startTimeMillis DESC")
    fun getAllSessions(): Flow<List<RecordingSessionEntity>>

    // For Process Death Recovery: Get active session
    @Query("SELECT * FROM sessions WHERE sessionStatus = 'RECORDING' LIMIT 1")
    suspend fun getActiveSession(): RecordingSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: RecordingSessionEntity): Long

    @Update
    suspend fun updateSession(session: RecordingSessionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChunk(chunk: AudioChunkEntity)

    @Query("SELECT * FROM chunks WHERE sessionId = :sessionId ORDER BY chunkIndex ASC")
    suspend fun getChunksForSession(sessionId: Long): List<AudioChunkEntity>


    /**
     * 🔥 NEW: Fetches chunks that have been saved but not yet transcribed.
     * Required by ProcessTranscriptionUseCase.
     */
    @Query("SELECT * FROM chunks WHERE sessionId = :sessionId AND transcriptionStatus = 'PENDING' ORDER BY chunkIndex ASC")
    suspend fun getPendingChunks(sessionId: Long): List<AudioChunkEntity>

    /**
     * 🔥 NEW: Updates a chunk's status and transcribed text after the API call.
     * Required by ProcessTranscriptionUseCase.
     */
    @Update
    suspend fun updateChunk(chunk: AudioChunkEntity)
}
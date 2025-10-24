package com.twinmind.audiotranscriber.data.repository


import com.twinmind.audiotranscriber.data.local.SessionDao
import com.twinmind.audiotranscriber.data.local.entities.AudioChunkEntity
import com.twinmind.audiotranscriber.data.local.entities.RecordingSessionEntity
import com.twinmind.audiotranscriber.domain.model.RecordingSession
import com.twinmind.audiotranscriber.domain.model.SessionStatus
import com.twinmind.audiotranscriber.domain.repository.RecordingSessionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RecordingSessionRepositoryImpl @Inject constructor(
    private val sessionDao: SessionDao
) : RecordingSessionRepository {

    // --- Mapper Functions (Kotlin Best Practice: Extension Functions) ---

    // Maps a Domain Model to a Database Entity for storage
    private fun RecordingSession.toEntity(): RecordingSessionEntity {
        return RecordingSessionEntity(
            id = this.id,
            title = this.title,
            startTimeMillis = this.startTimeMillis,
            endTimeMillis = this.endTimeMillis,
            durationMillis = this.durationMillis,
            sessionStatus = this.status.name, // Convert enum to string
            isPaused = this.isPaused,
            lastChunkIndex = this.lastChunkIndex,
                    fullTranscript = this.fullTranscript
        )
    }

    // Maps a Database Entity back to a Domain Model for use by UseCases/UI
    private fun RecordingSessionEntity.toDomain(): RecordingSession {
        return RecordingSession(
            id = this.id,
            title = this.title,
            startTimeMillis = this.startTimeMillis,
            endTimeMillis = this.endTimeMillis,
            durationMillis = this.durationMillis,
            status = SessionStatus.valueOf(this.sessionStatus), // Convert string back to enum
            isPaused = this.isPaused,
            lastChunkIndex = this.lastChunkIndex,
            fullTranscript = this.fullTranscript

        )
    }

    // --- Repository Implementation ---

    override fun getAllSessions(): Flow<List<RecordingSession>> {
        // Use Kotlin Flow's map operator to transform the stream of entities to domain models
        return sessionDao.getAllSessions().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    override suspend fun insertSession(session: RecordingSession): Long {
        return sessionDao.insertSession(session.toEntity())
    }

    override suspend fun updateSession(session: RecordingSession) {
        sessionDao.updateSession(session.toEntity())
    }

    // NOTE: For brevity, skipping getSessionById and getActiveSession, but they would follow the toDomain pattern.

    override suspend fun getSessionById(sessionId: Long): RecordingSession? {
        // 🔥 FIX: Call the DAO and map the result to the Domain Model.
        return sessionDao.getSessionById(sessionId)?.toDomain()
    }

    override suspend fun getActiveSession(): RecordingSession? {
        return sessionDao.getActiveSession()?.toDomain()
    }

    override suspend fun insertChunk(chunk: AudioChunkEntity) {
        sessionDao.insertChunk(chunk)

    }

    override suspend fun getPendingChunks(sessionId: Long): List<AudioChunkEntity> {
        // Delegates to the DAO (as previously established)
        return sessionDao.getPendingChunks(sessionId)
    }

    override suspend fun updateChunk(chunk: AudioChunkEntity) {
        // Delegates to the DAO (as previously established)
        sessionDao.updateChunk(chunk)
    }
}
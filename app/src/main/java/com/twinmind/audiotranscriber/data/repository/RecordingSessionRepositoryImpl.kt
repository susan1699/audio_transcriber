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

    private fun RecordingSession.toEntity(): RecordingSessionEntity {
        return RecordingSessionEntity(
            id = this.id,
            title = this.title,
            startTimeMillis = this.startTimeMillis,
            endTimeMillis = this.endTimeMillis,
            durationMillis = this.durationMillis,
            sessionStatus = this.status.name,
            isPaused = this.isPaused,
            lastChunkIndex = this.lastChunkIndex,
            fullTranscript = this.fullTranscript
        )
    }

    private fun RecordingSessionEntity.toDomain(): RecordingSession {
        return RecordingSession(
            id = this.id,
            title = this.title,
            startTimeMillis = this.startTimeMillis,
            endTimeMillis = this.endTimeMillis,
            durationMillis = this.durationMillis,
            status = SessionStatus.valueOf(this.sessionStatus),
            isPaused = this.isPaused,
            lastChunkIndex = this.lastChunkIndex,
            fullTranscript = this.fullTranscript

        )
    }

    override fun getAllSessions(): Flow<List<RecordingSession>> {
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

    override suspend fun getSessionById(sessionId: Long): RecordingSession? {
        return sessionDao.getSessionById(sessionId)?.toDomain()
    }

    override suspend fun getActiveSession(): RecordingSession? {
        return sessionDao.getActiveSession()?.toDomain()
    }

    override suspend fun insertChunk(chunk: AudioChunkEntity) {
        sessionDao.insertChunk(chunk)

    }

    override suspend fun getPendingChunks(sessionId: Long): List<AudioChunkEntity> {
        return sessionDao.getPendingChunks(sessionId)
    }

    override suspend fun updateChunk(chunk: AudioChunkEntity) {
        sessionDao.updateChunk(chunk)
    }
}
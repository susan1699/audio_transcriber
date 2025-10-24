package com.twinmind.audiotranscriber.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.twinmind.audiotranscriber.data.local.entities.AudioChunkEntity
import com.twinmind.audiotranscriber.data.local.entities.RecordingSessionEntity

@Database(
    entities = [RecordingSessionEntity::class, AudioChunkEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun sessionDao(): SessionDao
}
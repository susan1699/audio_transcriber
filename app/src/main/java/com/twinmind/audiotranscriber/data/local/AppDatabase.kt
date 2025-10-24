package com.twinmind.audiotranscriber.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.twinmind.audiotranscriber.data.local.entities.AudioChunkEntity
import com.twinmind.audiotranscriber.data.local.entities.RecordingSessionEntity

@Database(
    entities = [RecordingSessionEntity::class, AudioChunkEntity::class],
    version = 1,
    exportSchema = false // Set to true and keep schema files for production
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun sessionDao(): SessionDao
}
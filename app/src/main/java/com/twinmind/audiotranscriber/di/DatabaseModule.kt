package com.twinmind.audiotranscriber.di

import android.content.Context
import androidx.room.Room
import com.twinmind.audiotranscriber.data.local.AppDatabase
import com.twinmind.audiotranscriber.data.local.SessionDao
import dagger.Module
import dagger.Provides // <-- CRITICAL IMPORT
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideAppDatabase(@ApplicationContext context: Context): AppDatabase {
        return Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            "twinmind_db"
        ).build()
    }

    // 🔥 FIX IS HERE: The @Provides annotation tells Hilt how to get SessionDao.
    @Provides
    fun provideSessionDao(appDatabase: AppDatabase): SessionDao {
        return appDatabase.sessionDao()
    }
}
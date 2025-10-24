package com.twinmind.audiotranscriber.di

import com.twinmind.audiotranscriber.data.repository.RecordingSessionRepositoryImpl
import com.twinmind.audiotranscriber.domain.repository.RecordingSessionRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

// Binds the interface to its implementation for DI
@Module
@InstallIn(SingletonComponent::class)
abstract class AppBindsModule {

    @Binds
    @Singleton
    abstract fun bindSessionRepository(
        repositoryImpl: RecordingSessionRepositoryImpl
    ): RecordingSessionRepository
}
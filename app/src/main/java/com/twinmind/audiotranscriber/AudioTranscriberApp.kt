package com.twinmind.audiotranscriber

import android.app.Application
import androidx.work.Configuration
import dagger.hilt.android.HiltAndroidApp
import androidx.hilt.work.HiltWorkerFactory // 🔥 NEW IMPORT
import javax.inject.Inject

// This is the entry point for Hilt
@HiltAndroidApp
class AudioTranscriberApp : Application(), Configuration.Provider {
    // 🔥 Inject the HiltWorkerFactory
    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    // 🔥 Implement the required method from Configuration.Provider
    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory) // Tell WorkManager to use Hilt's factory
            .setMinimumLoggingLevel(android.util.Log.DEBUG) // Optional: Set log level
            .build()
}
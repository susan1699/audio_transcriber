package com.twinmind.audiotranscriber.di


import com.squareup.moshi.Moshi
import com.twinmind.audiotranscriber.core.Constants
import com.twinmind.audiotranscriber.data.remote.HuggingFaceApi
import com.twinmind.audiotranscriber.data.remote.HuggingFaceApiImpl
import com.twinmind.audiotranscriber.data.remote.LLMApi
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    fun provideAuthInterceptor(): Interceptor {
        return Interceptor { chain ->
            val request = chain.request().newBuilder()
                .header("Authorization", "Bearer ${Constants.HF_TOKEN}")
                .build()
            chain.proceed(request)
        }
    }

    @Provides
    @Singleton
    fun provideOkHttpClient(authInterceptor: Interceptor): OkHttpClient {
        return OkHttpClient.Builder()
            .addInterceptor(authInterceptor)
            // Optional: Add logging for debugging API calls
            .addInterceptor(HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BODY
            })
            .build()
    }

    @Provides
    @Singleton
    fun provideRetrofit(okHttpClient: OkHttpClient, moshi: Moshi): Retrofit {
        return Retrofit.Builder()
            .baseUrl(Constants.HF_BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
    }

    @Provides
    @Singleton
    fun provideHuggingFaceApi(retrofit: Retrofit): HuggingFaceApi {
        return retrofit.create(HuggingFaceApi::class.java)
    }
}

// Binds the real implementation to the Domain's LLMApi interface
@Module
@InstallIn(SingletonComponent::class)
abstract class ApiBindsModule {
    @Binds
    @Singleton
    abstract fun bindLlmApi(
        impl: HuggingFaceApiImpl // 🔥 We need to create this wrapper class
    ): LLMApi
}
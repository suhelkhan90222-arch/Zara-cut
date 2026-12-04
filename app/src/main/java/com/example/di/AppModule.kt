package com.example.di

import android.content.Context
import androidx.room.Room
import com.example.core.database.ProjectDao
import com.example.core.database.ZaraCutDatabase
import com.example.core.media.AndroidAudioWaveformExtractor
import com.example.core.media.AndroidMediaMetadataReader
import com.example.core.media.AudioWaveformExtractor
import com.example.core.media.MediaMetadataReader
import com.example.core.media.StagedMediaEnginePlaceholder
import com.example.core.media.VideoTimelineEngine
import com.example.data.repository.LocalPreferencesRepository
import com.example.data.repository.LocalProjectRepository
import com.example.domain.repository.PreferencesRepository
import com.example.domain.repository.ProjectRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
    }

    @Provides
    @Singleton
    fun provideZaraCutDatabase(
        @ApplicationContext context: Context
    ): ZaraCutDatabase = Room.databaseBuilder(
        context,
        ZaraCutDatabase::class.java,
        "zaracut_studio.db"
    ).build()

    @Provides
    fun provideProjectDao(database: ZaraCutDatabase): ProjectDao = database.projectDao()

    @Provides
    @Singleton
    fun provideVideoTimelineEngine(): VideoTimelineEngine = StagedMediaEnginePlaceholder()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindProjectRepository(
        impl: LocalProjectRepository
    ): ProjectRepository

    @Binds
    @Singleton
    abstract fun bindPreferencesRepository(
        impl: LocalPreferencesRepository
    ): PreferencesRepository

    @Binds
    @Singleton
    abstract fun bindMediaMetadataReader(
        impl: AndroidMediaMetadataReader
    ): MediaMetadataReader

    @Binds
    @Singleton
    abstract fun bindAudioWaveformExtractor(
        impl: AndroidAudioWaveformExtractor
    ): AudioWaveformExtractor
}

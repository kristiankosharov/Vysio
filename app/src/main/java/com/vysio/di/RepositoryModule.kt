package com.vysio.di

import com.vysio.data.repository.EmbeddingRepository
import com.vysio.data.repository.EmbeddingRepositoryImpl
import com.vysio.data.repository.ExperimentRepository
import com.vysio.data.repository.ExperimentRepositoryImpl
import com.vysio.data.repository.NoteRepositoryImpl
import com.vysio.data.repository.PhotoRepositoryImpl
import com.vysio.data.repository.NoteRepository
import com.vysio.data.repository.PhotoRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds @Singleton abstract fun notes(impl: NoteRepositoryImpl): NoteRepository
    @Binds @Singleton abstract fun photos(impl: PhotoRepositoryImpl): PhotoRepository
    @Binds @Singleton abstract fun embeddings(impl: EmbeddingRepositoryImpl): EmbeddingRepository
    @Binds @Singleton abstract fun experiments(impl: ExperimentRepositoryImpl): ExperimentRepository
}

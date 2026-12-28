package com.vysio.di

import com.vysio.data.repository.AnswerRepository
import com.vysio.data.repository.AnswerRepositoryImpl
import com.vysio.data.repository.ScreenRepository
import com.vysio.data.repository.ScreenRepositoryImpl
import com.vysio.data.repository.AssistantRepository
import com.vysio.data.repository.AssistantRepositoryImpl
import com.vysio.data.repository.TaskRepository
import com.vysio.data.repository.TaskRepositoryImpl
import com.vysio.data.repository.EmbeddingRepository
import com.vysio.data.repository.EmbeddingRepositoryImpl
import com.vysio.data.repository.ExperimentRepository
import com.vysio.data.repository.ExperimentRepositoryImpl
import com.vysio.data.repository.ModelDownloadRepository
import com.vysio.data.repository.WorkManagerModelDownloadRepository
import com.vysio.data.repository.NoteIndexRepository
import com.vysio.data.repository.NoteIndexRepositoryImpl
import com.vysio.data.repository.NoteRepositoryImpl
import com.vysio.data.repository.ProbeRepository
import com.vysio.data.repository.ProbeRepositoryImpl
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
    @Binds @Singleton abstract fun noteIndex(impl: NoteIndexRepositoryImpl): NoteIndexRepository
    @Binds @Singleton abstract fun probes(impl: ProbeRepositoryImpl): ProbeRepository
    @Binds @Singleton abstract fun answers(impl: AnswerRepositoryImpl): AnswerRepository
    @Binds @Singleton abstract fun screens(impl: ScreenRepositoryImpl): ScreenRepository
    @Binds @Singleton abstract fun tasks(impl: TaskRepositoryImpl): TaskRepository
    @Binds @Singleton abstract fun assistant(impl: AssistantRepositoryImpl): AssistantRepository
    @Binds @Singleton abstract fun experiments(impl: ExperimentRepositoryImpl): ExperimentRepository
    @Binds @Singleton abstract fun modelDownload(impl: WorkManagerModelDownloadRepository): ModelDownloadRepository
}

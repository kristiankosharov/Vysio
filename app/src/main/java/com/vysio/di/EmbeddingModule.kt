package com.vysio.di

import com.vysio.data.embedding.EmbedderProvider
import com.vysio.data.embedding.ModelFileEmbedderProvider
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** One Embedder for the whole app: the provider is a singleton and creates it once. */
@Module
@InstallIn(SingletonComponent::class)
abstract class EmbeddingModule {
    @Binds @Singleton abstract fun embedders(impl: ModelFileEmbedderProvider): EmbedderProvider
}

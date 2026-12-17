package com.vysio.di

import android.content.Context
import com.vysio.data.index.IndexScheduler
import com.vysio.data.index.WorkManagerIndexScheduler
import com.vysio.data.local.ChunkDao
import com.vysio.data.local.IndexDb
import com.vysio.data.local.openIndexDb
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** The search index: its own database file, built in the background by WorkManager. */
@Module
@InstallIn(SingletonComponent::class)
abstract class IndexModule {
    @Binds abstract fun scheduler(impl: WorkManagerIndexScheduler): IndexScheduler

    companion object {
        @Provides @Singleton
        fun indexDb(@ApplicationContext context: Context): IndexDb = openIndexDb(context)

        @Provides
        fun chunkDao(db: IndexDb): ChunkDao = db.chunks()
    }
}

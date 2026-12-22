package com.vysio.di

import android.content.Context
import com.vysio.data.repository.ExamHistoryRepository
import com.vysio.data.repository.ExamHistoryRepositoryImpl
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
import javax.inject.Qualifier
import javax.inject.Singleton

/** filesDir/exam-history.jsonl: one line per exam run. */
@Qualifier @Retention(AnnotationRetention.BINARY) annotation class ExamHistoryFile

@Module
@InstallIn(SingletonComponent::class)
abstract class ExamModule {
    @Binds @Singleton abstract fun history(impl: ExamHistoryRepositoryImpl): ExamHistoryRepository

    companion object {
        @Provides @ExamHistoryFile
        fun historyFile(@ApplicationContext context: Context): File = File(context.filesDir, "exam-history.jsonl")
    }
}

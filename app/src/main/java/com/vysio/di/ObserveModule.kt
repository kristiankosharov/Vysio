package com.vysio.di

import com.vysio.BuildConfig
import com.vysio.data.ai.logcatLog
import com.vysio.data.model.AiLog
import com.vysio.data.model.AllLogs
import com.vysio.data.observe.MeasureLog
import com.vysio.data.observe.RecentCalls
import com.vysio.data.repository.AiHealthRepository
import com.vysio.data.repository.AiHealthRepositoryImpl
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Day 26: where every AI call is written. Measure only when local.properties has its key. */
@Module
@InstallIn(SingletonComponent::class)
abstract class ObserveModule {
    @Binds abstract fun health(impl: AiHealthRepositoryImpl): AiHealthRepository

    companion object {
        @Provides @Singleton
        fun aiLog(recent: RecentCalls): AiLog =
            if (BuildConfig.MEASURE_ON) AllLogs(recent, logcatLog, MeasureLog()) else AllLogs(recent, logcatLog)
    }
}

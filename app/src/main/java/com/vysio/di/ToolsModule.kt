package com.vysio.di

import android.content.Context
import android.content.SharedPreferences
import com.vysio.data.reminder.ReminderScheduler
import com.vysio.data.repository.AgoraLiveVoiceRepository
import com.vysio.data.repository.LiveVoiceRepository
import com.vysio.data.repository.MemoryRepository
import com.vysio.data.repository.MemoryRepositoryImpl
import com.vysio.data.repository.VoiceConsentRepository
import com.vysio.data.repository.VoiceConsentRepositoryImpl
import com.vysio.data.reminder.WorkManagerReminderScheduler
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.time.Clock
import javax.inject.Qualifier
import javax.inject.Singleton

/** The SharedPreferences file that holds the agent's memory. */
@Qualifier @Retention(AnnotationRetention.BINARY) annotation class MemoryPrefs

/** The SharedPreferences file that holds the answer to the Agora notice (Day 21). */
@Qualifier @Retention(AnnotationRetention.BINARY) annotation class VoicePrefs

/** What the tools need. The tools themselves are listed in NewAgentUseCase and VoiceViewModel. */
@Module
@InstallIn(SingletonComponent::class)
abstract class ToolsModule {
    @Binds abstract fun reminders(impl: WorkManagerReminderScheduler): ReminderScheduler
    @Binds @Singleton abstract fun memory(impl: MemoryRepositoryImpl): MemoryRepository
    @Binds abstract fun voiceConsent(impl: VoiceConsentRepositoryImpl): VoiceConsentRepository
    @Binds abstract fun liveVoice(impl: AgoraLiveVoiceRepository): LiveVoiceRepository

    companion object {
        @Provides @MemoryPrefs
        fun memoryPrefs(@ApplicationContext context: Context): SharedPreferences =
            context.getSharedPreferences("memory", Context.MODE_PRIVATE)

        @Provides @VoicePrefs
        fun voicePrefs(@ApplicationContext context: Context): SharedPreferences =
            context.getSharedPreferences("voice", Context.MODE_PRIVATE)

        /** The phone's clock and time zone; tests pass a fixed one. */
        @Provides
        fun clock(): Clock = Clock.systemDefaultZone()
    }
}

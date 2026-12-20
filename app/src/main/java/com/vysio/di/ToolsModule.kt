package com.vysio.di

import android.content.Context
import android.content.SharedPreferences
import com.vysio.data.reminder.ReminderScheduler
import com.vysio.data.repository.MemoryRepository
import com.vysio.data.repository.MemoryRepositoryImpl
import com.vysio.data.reminder.WorkManagerReminderScheduler
import com.vysio.domain.tools.CreateTaskTool
import com.vysio.domain.tools.SearchNotesTool
import com.vysio.domain.tools.SetReminderTool
import com.vysio.domain.tools.VysioTool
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

/** The Ask chat's tools, in the order the model reads them, and what tools need. Goals adds its own in NewAgentUseCase. */
@Module
@InstallIn(SingletonComponent::class)
abstract class ToolsModule {
    @Binds abstract fun reminders(impl: WorkManagerReminderScheduler): ReminderScheduler
    @Binds @Singleton abstract fun memory(impl: MemoryRepositoryImpl): MemoryRepository

    companion object {
        @Provides
        fun tools(search: SearchNotesTool, createTask: CreateTaskTool, setReminder: SetReminderTool): List<VysioTool> =
            listOf(search, createTask, setReminder)

        @Provides @MemoryPrefs
        fun memoryPrefs(@ApplicationContext context: Context): SharedPreferences =
            context.getSharedPreferences("memory", Context.MODE_PRIVATE)

        /** The phone's clock and time zone; tests pass a fixed one. */
        @Provides
        fun clock(): Clock = Clock.systemDefaultZone()
    }
}

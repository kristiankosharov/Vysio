package com.vysio.di

import com.vysio.data.reminder.ReminderScheduler
import com.vysio.data.reminder.WorkManagerReminderScheduler
import com.vysio.domain.tools.CreateTaskTool
import com.vysio.domain.tools.SearchNotesTool
import com.vysio.domain.tools.SetReminderTool
import com.vysio.domain.tools.VysioTool
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.time.Clock

/** The assistant's tools, in the order the model reads them, and what they need. */
@Module
@InstallIn(SingletonComponent::class)
abstract class ToolsModule {
    @Binds abstract fun reminders(impl: WorkManagerReminderScheduler): ReminderScheduler

    companion object {
        @Provides
        fun tools(search: SearchNotesTool, createTask: CreateTaskTool, setReminder: SetReminderTool): List<VysioTool> =
            listOf(search, createTask, setReminder)

        /** The phone's clock and time zone; tests pass a fixed one. */
        @Provides
        fun clock(): Clock = Clock.systemDefaultZone()
    }
}

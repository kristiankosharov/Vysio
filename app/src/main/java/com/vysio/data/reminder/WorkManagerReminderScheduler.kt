package com.vysio.data.reminder

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Duration
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit
import javax.inject.Inject

/** WorkManager may be a few minutes late, which is fine for a bill. An alarm clock would need AlarmManager. */
class WorkManagerReminderScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
) : ReminderScheduler {
    override fun schedule(message: String, at: LocalDateTime, after: Duration) {
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(after.toMillis(), TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(ReminderWorker.MESSAGE to message))
            .build()
        // Same reminder twice = same name = only one is kept.
        WorkManager.getInstance(context).enqueueUniqueWork("reminder $at $message", ExistingWorkPolicy.KEEP, request)
    }
}

package com.vysio.data.reminder

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

/** Wakes up when the reminder is due and shows it, if notifications are allowed. */
class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    @SuppressLint("MissingPermission") // checked with areNotificationsEnabled; asked for before the first reminder
    override suspend fun doWork(): Result {
        val manager = NotificationManagerCompat.from(applicationContext)
        applicationContext.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "Reminders", NotificationManager.IMPORTANCE_HIGH),
        )
        if (manager.areNotificationsEnabled()) {
            val note = NotificationCompat.Builder(applicationContext, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_popup_reminder)
                .setContentTitle("Vysio")
                .setContentText(inputData.getString(MESSAGE))
                .setAutoCancel(true)
                .build()
            manager.notify(id.hashCode(), note)
        }
        return Result.success()
    }

    companion object {
        const val MESSAGE = "message"
        private const val CHANNEL = "reminders"
    }
}

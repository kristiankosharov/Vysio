package com.vysio.data.reminder

import java.time.Duration
import java.time.LocalDateTime

/** Shows a notification later, even after the phone restarts. */
interface ReminderScheduler {
    /** The same [message] at the same [at] twice is kept once. */
    fun schedule(message: String, at: LocalDateTime, after: Duration)
}

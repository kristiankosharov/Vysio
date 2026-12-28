package com.vysio.ui.week

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Euros, always: "€1,840", "€18.50". The amount is the note's, from Room. */
fun money(amount: Double): String =
    if (amount % 1.0 == 0.0) "€%,d".format(Locale.ROOT, amount.toLong()) else "€%,.2f".format(Locale.ROOT, amount)

private val dayMonth = DateTimeFormatter.ofPattern("EEE d MMM", Locale.UK)

/** "Due Fri 18 Dec", or "No due date". */
fun dueLine(due: LocalDate?): String = due?.let { "Due ${it.format(dayMonth)}" } ?: "No due date"

/** "Today", "Tomorrow", "In 5 days". */
fun daysLeft(days: Long): String = when (days) {
    0L -> "Today"
    1L -> "Tomorrow"
    else -> "In $days days"
}

fun countdownDate(date: LocalDate): String = date.format(dayMonth)

/** Debug builds: how many blocks the parser threw away. Null when none. */
fun droppedLine(dropped: Int): String? = when (dropped) {
    0 -> null
    1 -> "1 block dropped"
    else -> "$dropped blocks dropped"
}

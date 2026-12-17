package com.vysio.ui.components

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

fun LocalDate.pretty(): String = format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))

fun formatAmount(value: Double): String =
    if (value % 1.0 == 0.0) value.toLong().toString() else value.toString()

// The Material date picker works in UTC-midnight millis.
fun LocalDate.toUtcMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
fun utcMillisToLocalDate(millis: Long): LocalDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()

/** A similarity score as the course prints it: two decimals, "0.83". */
fun formatScore(score: Float): String = String.format(Locale.US, "%.2f", score)

/** "meaning 0.62 · 2 words" under a search result. */
fun matchLine(cosine: Float, words: Int): String =
    "meaning ${formatScore(cosine)} · ${if (words == 1) "1 word" else "$words words"}"

/** Recall as a percentage, "80%". */
fun formatPercent(value: Float): String = "${Math.round(value * 100)}%"

/** Milliseconds, one decimal under 10 ms: "3.4 ms", "120 ms". */
fun formatMs(ms: Float): String = if (ms < 10f) String.format(Locale.US, "%.1f ms", ms) else "${Math.round(ms)} ms"

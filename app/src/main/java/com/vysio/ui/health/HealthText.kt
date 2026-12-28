package com.vysio.ui.health

import com.vysio.data.model.Outcome
import com.vysio.domain.usecase.FeedbackSummary
import com.vysio.domain.usecase.Health
import java.util.Locale
import kotlin.math.roundToInt

/** "812 ms", "3.4 s". */
fun duration(ms: Long): String = if (ms < 1_000) "$ms ms" else "%.1f s".format(Locale.ROOT, ms / 1000.0)

/** "1.2 s / 4.8 s". */
fun p50p90(h: Health): String = "${duration(h.p50Ms)} / ${duration(h.p90Ms)}"

fun rate(r: Double): String = "${(r * 100).roundToInt()}%"

/** EMPTY and BLOCKED aren't errors, so they're counted apart: "1 error · 2 over budget". "All OK" if none. */
fun failLine(h: Health): String = listOfNotNull(
    h.errors.takeIf { it > 0 }?.let { if (it == 1) "1 error" else "$it errors" },
    h.empty.takeIf { it > 0 }?.let { "$it empty" },
    h.blocked.takeIf { it > 0 }?.let { "$it blocked" },
    h.overBudget.takeIf { it > 0 }?.let { "$it over budget" },
).joinToString(" · ").ifEmpty { "All OK" }

fun outcomeLabel(o: Outcome): String = when (o) {
    Outcome.OK -> "OK"
    Outcome.EMPTY -> "Empty"
    Outcome.BLOCKED -> "Blocked"
    Outcome.ERROR -> "Error"
    Outcome.OVER_BUDGET -> "Over budget"
}

/** "3 up · 2 down · Wrong 2". */
fun feedbackLine(f: FeedbackSummary): String =
    (listOf("${f.up} up", "${f.down} down") + f.reasons.map { (r, n) -> "${r.label} $n" }).joinToString(" · ")

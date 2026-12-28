package com.vysio.data.model

/**
 * Who made a Gemini call. [budgeted] features are the ones a user pays for, so they count against
 * the daily budget and are stopped by it. The debug screens are metered too, but never stopped.
 */
enum class Feature(val label: String, val budgeted: Boolean) {
    ASK_NOTES("Ask your notes", true),
    AGENT("Agent", true),
    SNAP("Snap a photo", true),
    DESIGN_SCREEN("This week", true),
    EXAM("Exam", false),
    JUDGE("Judge", false),
    ATTACKS("Attack lab", false),
    EXPERIMENT("Photo lab", false),
}

/** Euros for one million tokens. Thinking tokens are billed as output. */
data class Price(val input: Double, val cachedInput: Double, val output: Double)

/** One call's tokens and what they cost. [input] counts every input token, [cached] included. */
data class CallCost(
    val feature: Feature,
    val model: String,
    val input: Int,
    val cached: Int,
    val output: Int,
    val eur: Double,
)

/** A call as the meter keeps it: the [day] it counts for ("2026-12-28") and when it ended. */
data class MeteredCall(val day: String, val at: Long, val cost: CallCost)

/** What the user's features spent on one [day]. */
data class DaySpend(val day: String, val eur: Double)

/** Everything the meter knows, for the Costs screen. [freeAnswers] were served from Vysio's own cache. */
data class MeterSnapshot(
    val calls: List<MeteredCall> = emptyList(),
    val freeAnswers: Int = 0,
    val dailyLimitEur: Double = 0.0,
    val today: String = "",
    /** What was already spent when the app started, from disk. Its calls aren't in [calls]. */
    val before: DaySpend? = null,
)

/** Thrown before a call that today's budget can't pay for. The message is shown to the user as it is. */
class OverBudget : Exception("You've used today's AI budget. It resets tomorrow.")

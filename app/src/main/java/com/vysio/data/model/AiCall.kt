package com.vysio.data.model

/** How a call ended, from what the user saw. A call can succeed and still fail them: EMPTY and BLOCKED aren't crashes. */
enum class Outcome { OK, EMPTY, BLOCKED, ERROR, OVER_BUDGET }

/**
 * One AI call. Counts and labels only: never the prompt, the answer, a note or an exception message.
 * [error] is the exception's type, like "IOException". [at] is when it ended.
 */
data class AiCall(
    val feature: Feature,
    val model: String,
    val ms: Long,
    val outcome: Outcome,
    val inputTokens: Int = 0,
    val outputTokens: Int = 0,
    val cachedTokens: Int = 0,
    val eur: Double = 0.0,
    val error: String? = null,
    val at: Long = 0,
)

/** Where calls go: Measure and the health screen in the app, a list in tests. */
fun interface AiLog {
    /** Called when a call starts. Returns what to run when it ends. */
    fun start(feature: Feature): (AiCall) -> Unit
}

/** Send every call to all of them. */
class AllLogs(private vararg val logs: AiLog) : AiLog {
    override fun start(feature: Feature): (AiCall) -> Unit {
        val ends = logs.map { it.start(feature) }
        return { call -> ends.forEach { it(call) } }
    }
}

/** A fixed list, so the reasons can be counted. Never free text: that would be the user's words. */
enum class FeedbackReason(val label: String, val wire: String) {
    WRONG("Wrong", "wrong"),
    TOO_LONG("Too long", "too_long"),
    NOT_IN_NOTES("Not in my notes", "not_in_notes"),
    OTHER("Other", "other"),
}

/** A thumbs up or down under an answer. [why] only with a thumbs down. */
data class Feedback(val feature: Feature, val helpful: Boolean, val why: FeedbackReason? = null)

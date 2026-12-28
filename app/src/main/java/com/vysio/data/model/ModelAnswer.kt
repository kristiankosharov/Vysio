package com.vysio.data.model

/** Gemini's answer as it came back, before anything is checked against the notes. */
data class ModelAnswer(val found: Boolean, val answer: String, val citations: List<ModelCitation>)

/** What the model says it quoted: a source number and the words it copied. Not trusted yet. */
data class ModelCitation(val source: Int, val quote: String)

/** An answer, or why there is none. No Firebase exception leaves the data layer. */
sealed interface AnswerReply {
    data class Answered(val answer: ModelAnswer) : AnswerReply
    data class Failed(val error: AnswerError) : AnswerReply
}

/**
 * OFFLINE: no network or a timeout, worth trying again. GARBLED: the reply wasn't the JSON we asked for.
 * BUDGET: today's AI budget is used up, so the call was never made.
 */
enum class AnswerError { OFFLINE, QUOTA, BLOCKED, SERVICE, GARBLED, BUDGET }

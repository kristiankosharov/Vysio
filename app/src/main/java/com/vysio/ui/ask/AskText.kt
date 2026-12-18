package com.vysio.ui.ask

import com.vysio.data.model.AnswerError
import com.vysio.domain.model.AskFailure
import com.vysio.domain.model.AskStage

/** Questions to try on an empty screen. */
val exampleQuestions = listOf(
    "When is my next appointment?",
    "How much do I have to pay?",
    "What do I need to buy?",
)

fun stageLine(stage: AskStage): String = when (stage) {
    AskStage.Searching -> "Searching your notes…"
    is AskStage.Reading -> if (stage.sources == 1) "Reading 1 note…" else "Reading ${stage.sources} notes…"
}

/** Null when nothing was sent: the line is hidden. */
fun sentLine(sent: Int): String? = when {
    sent <= 0 -> null
    sent == 1 -> "1 piece of your notes was sent to Gemini."
    else -> "$sent pieces of your notes were sent to Gemini."
}

fun failureLine(reason: AskFailure): String = when (reason) {
    is AskFailure.ModelMissing -> "The search model isn't on the phone. Put it in ${reason.folder}"
    is AskFailure.SearchFailed -> "Couldn't search your notes: ${reason.message}"
    is AskFailure.Gemini -> when (reason.error) {
        AnswerError.OFFLINE -> "Couldn't reach Gemini. Check your connection."
        AnswerError.QUOTA -> "Gemini is busy right now. Wait a minute."
        AnswerError.BLOCKED -> "Gemini wouldn't answer this one."
        AnswerError.SERVICE -> "Gemini had a problem."
        AnswerError.GARBLED -> "Gemini's answer came back garbled."
    }
}

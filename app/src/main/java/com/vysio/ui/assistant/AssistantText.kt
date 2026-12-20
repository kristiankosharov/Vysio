package com.vysio.ui.assistant

import com.vysio.data.model.AnswerError
import com.vysio.domain.model.ToolRun
import com.vysio.domain.tools.CreateTaskTool
import com.vysio.domain.tools.SearchNotesTool
import com.vysio.domain.tools.SetReminderTool
import com.vysio.domain.tools.ToolRunner
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull
import java.time.LocalDate

/** Things to try on an empty chat. */
val exampleMessages = listOf(
    "What bills do I have?",
    "Add a task to call the plumber",
    "Remind me to pay the rent tomorrow at 9",
)

/** A piece of a note that searchNotes sent to Gemini. Tapping it opens the note with [text] highlighted. */
data class NoteSource(val noteId: Long, val title: String, val date: LocalDate?, val text: String)

/** Every piece searchNotes found in one turn, in order. The same piece found twice is listed once. */
fun sourcesOf(runs: List<ToolRun>): List<NoteSource> = runs
    .filter { it.tool == SearchNotesTool.NAME }
    .flatMap { (it.result["results"] as? JsonArray).orEmpty() }
    .mapNotNull { piece ->
        val o = piece as? JsonObject ?: return@mapNotNull null
        fun text(key: String) = (o[key] as? JsonPrimitive)?.contentOrNull
        val id = (o["id"] as? JsonPrimitive)?.longOrNull ?: return@mapNotNull null
        NoteSource(id, text("title").orEmpty(), text("date")?.let { runCatching { LocalDate.parse(it) }.getOrNull() }, text("text").orEmpty())
    }
    .distinct()

/** How many pieces of notes went to Gemini in one turn, counting repeats. */
fun piecesSent(runs: List<ToolRun>): Int = runs
    .filter { it.tool == SearchNotesTool.NAME }
    .sumOf { (it.result["results"] as? JsonArray)?.size ?: 0 }

/** Null when nothing was sent: the line is hidden. */
fun sentLine(sent: Int): String? = when {
    sent <= 0 -> null
    sent == 1 -> "1 piece of your notes was sent to Gemini."
    else -> "$sent pieces of your notes were sent to Gemini."
}

const val NOTIFICATIONS_OFF =
    "Notifications are off for Vysio, so reminders won't show. You can turn them on in Settings."

/** The small grey line for a tool that ran: what really happened, read from its result. */
fun ranLine(run: ToolRun): String {
    val error = (run.result["error"] as? JsonPrimitive)?.contentOrNull
    val status = (run.result["status"] as? JsonPrimitive)?.contentOrNull
    val declined = error == ToolRunner.DECLINED
    return when (run.tool) {
        SearchNotesTool.NAME -> when {
            error != null -> "Couldn't search notes"
            (run.result["results"] as? JsonArray).isNullOrEmpty() -> "Searched notes: nothing found"
            else -> "Searched notes"
        }
        CreateTaskTool.NAME -> when {
            declined -> "Didn't add the task: you said no"
            error != null -> "Couldn't add the task"
            status == CreateTaskTool.EXISTS -> "That task was already on your list"
            else -> "Added a task"
        }
        SetReminderTool.NAME -> when {
            declined -> "Didn't set the reminder: you said no"
            error != null -> "Couldn't set the reminder"
            else -> "Set a reminder"
        }
        else -> "Asked for a tool Vysio doesn't have"
    }
}

fun failureLine(error: AnswerError): String = when (error) {
    AnswerError.OFFLINE -> "Couldn't reach Gemini. Check your connection."
    AnswerError.QUOTA -> "Gemini is busy right now. Wait a minute."
    AnswerError.BLOCKED -> "Gemini wouldn't answer this one."
    AnswerError.SERVICE -> "Gemini had a problem."
    AnswerError.GARBLED -> "Gemini's answer came back garbled."
}

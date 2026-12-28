package com.vysio.ui.conversation

import com.vysio.data.model.AnswerError
import com.vysio.domain.agent.Step
import com.vysio.domain.tools.CreateTaskTool
import com.vysio.domain.tools.ListTasksTool
import com.vysio.domain.tools.MakePlanTool
import com.vysio.domain.tools.RememberTool
import com.vysio.domain.tools.SearchNotesTool
import com.vysio.domain.tools.SetReminderTool
import com.vysio.domain.tools.ToolRunner
import com.vysio.domain.tools.textOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull
import java.time.LocalDate
import java.util.Locale

/** Things to try on an empty conversation: questions and jobs, so both are clearly fine. */
val examples = listOf(
    "What bills do I have?",
    "Remind me to pay the rent tomorrow at 9",
    "Plan my week from my notes",
)

const val STOPPED_BY_YOU = "You pressed Stop."
const val NOTHING_CHANGED = "Nothing was changed"
const val NO_ANSWER = "I have no answer."
const val NO_RECOGNIZER = "This phone has no speech recognizer. Install or turn on Google's voice typing."
const val ENDED_IN_BACKGROUND = "I stopped because the app went to the background."
const val LIVE_SERVER_DOWN = "The live voice server isn't answering, so I'm using Google speech for this one."
const val FRESH_AFTER_A_BREAK = "New conversation: the last message was a while ago."
const val NOTIFICATIONS_OFF =
    "Notifications are off for Vysio, so reminders won't show. You can turn them on in Settings."
const val MIC_DENIED = "Live voice needs the microphone. Allow it in Settings, or type instead."
fun liveFailed(why: String) = "The live session stopped: $why"
const val AGORA_NOTICE =
    "Your voice, and the notes I look up, are sent to Agora and its AI services. Your notebook stays on this phone."

enum class StepIcon { SEARCH, TASKS, REMINDER, PLAN, MEMORY, OTHER }

/** One row of a turn's steps. [failed] rows are amber, with [reason] under them, and are never folded away. */
data class StepLine(val text: String, val icon: StepIcon, val failed: Boolean = false, val reason: String? = null)

fun iconOf(tool: String): StepIcon = when (tool) {
    SearchNotesTool.NAME -> StepIcon.SEARCH
    ListTasksTool.NAME, CreateTaskTool.NAME -> StepIcon.TASKS
    SetReminderTool.NAME -> StepIcon.REMINDER
    MakePlanTool.NAME -> StepIcon.PLAN
    RememberTool.NAME -> StepIcon.MEMORY
    else -> StepIcon.OTHER
}

/** Friendly words for a step: "Searching notes for electricity bill", "Found 2 notes". Null for the end steps. */
fun stepLine(step: Step): StepLine? = when (step) {
    is Step.Calling -> StepLine(callingText(step), iconOf(step.tool))
    is Step.Result -> resultLine(step)
    is Step.Answer, is Step.Stopped -> null
}

/**
 * What a turn's steps fold into: the latest row (what it's doing now, or the last outcome), then every
 * failed row. A failure is never folded away.
 */
fun foldedSteps(steps: List<Step>): List<StepLine> {
    val latest = steps.lastOrNull()?.let(::stepLine)
    val failed = steps.filterIsInstance<Step.Result>().map(::resultLine).filter { it.failed }
    return (listOfNotNull(latest?.takeIf { !it.failed }) + failed)
}

private fun callingText(step: Step.Calling): String {
    val a = step.args
    return when (step.tool) {
        SearchNotesTool.NAME -> "Searching notes for ${a.textOrNull("query") ?: "something"}"
        ListTasksTool.NAME -> "Checking your task list"
        CreateTaskTool.NAME -> "Adding a task" + (a.textOrNull("title")?.let { ": $it" } ?: "")
        SetReminderTool.NAME -> "Setting a reminder" + (a.textOrNull("message")?.let { ": $it" } ?: "")
        MakePlanTool.NAME -> "Making a plan"
        RememberTool.NAME -> "Remembering" + (a.textOrNull("fact")?.let { ": $it" } ?: "")
        else -> "Asking for ${step.tool}"
    }
}

private fun resultLine(step: Step.Result): StepLine {
    val icon = iconOf(step.tool)
    val r = step.result
    if (!step.ok) {
        val text = when (step.tool) {
            SearchNotesTool.NAME -> "Couldn't search notes"
            ListTasksTool.NAME -> "Couldn't read your tasks"
            CreateTaskTool.NAME -> "Didn't add the task"
            SetReminderTool.NAME -> "Didn't set the reminder"
            MakePlanTool.NAME -> "The plan wasn't shown"
            RememberTool.NAME -> "Didn't remember it"
            else -> "Vysio has no tool called ${step.tool}"
        }
        return StepLine(text, icon, failed = true, reason = reasonOf(r))
    }
    val text = when (step.tool) {
        SearchNotesTool.NAME -> count(notesFound(r), "note", "Found nothing", "Found")
        ListTasksTool.NAME -> count((r["tasks"] as? JsonArray)?.size ?: 0, "open task", "No open tasks", "")
        CreateTaskTool.NAME -> if (r.text("status") == CreateTaskTool.EXISTS) "It was already on your list" else "Task added"
        SetReminderTool.NAME -> "Reminder set" + (r.text("when")?.let { " for ${it.replace('T', ' ')}" } ?: "")
        MakePlanTool.NAME -> "Plan shown above"
        RememberTool.NAME -> "Saved to memory"
        else -> "Done"
    }
    return StepLine(text, icon)
}

/** The tool's own error, in the user's words where we wrote it for the model. */
fun reasonOf(result: JsonObject): String = when (val e = result.text("error")) {
    ToolRunner.DECLINED -> "You said no."
    ToolRunner.FAILED -> "Something went wrong inside the tool."
    null -> "No reason given."
    else -> e
}

/** Pieces from the same note count once. */
private fun notesFound(r: JsonObject): Int = (r["results"] as? JsonArray).orEmpty()
    .map { (it as? JsonObject)?.get("id")?.toString() }
    .distinct().size

private fun count(n: Int, noun: String, none: String, prefix: String): String = when (n) {
    0 -> none
    1 -> "$prefix 1 $noun".trim()
    else -> "$prefix $n ${noun}s".trim()
}

private fun JsonObject.text(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull

/** Under folded steps: "+1 more step", "+3 more steps". */
fun moreSteps(hidden: Int): String = if (hidden == 1) "+1 more step" else "+$hidden more steps"

/** "5 steps · 6,200 tokens". */
fun usageLine(steps: Int, tokens: Int): String =
    "${if (steps == 1) "1 step" else "$steps steps"} · ${String.format(Locale.US, "%,d", tokens)} tokens"

/** What really changed, or that nothing did. */
fun changeLines(changes: List<String>): List<String> = changes.ifEmpty { listOf(NOTHING_CHANGED) }

/** A piece of a note that searchNotes sent to Gemini. Tapping it opens the note with [text] highlighted. */
data class NoteSource(val noteId: Long, val title: String, val date: LocalDate?, val text: String)

private fun searches(steps: List<Step>) = steps.filterIsInstance<Step.Result>().filter { it.tool == SearchNotesTool.NAME }

/** Every piece searchNotes found in one turn, in order. The same piece found twice is listed once. */
fun sourcesOf(steps: List<Step>): List<NoteSource> = searches(steps)
    .flatMap { (it.result["results"] as? JsonArray).orEmpty() }
    .mapNotNull { piece ->
        val o = piece as? JsonObject ?: return@mapNotNull null
        fun text(key: String) = (o[key] as? JsonPrimitive)?.contentOrNull
        val id = (o["id"] as? JsonPrimitive)?.longOrNull ?: return@mapNotNull null
        NoteSource(id, text("title").orEmpty(), text("date")?.let { runCatching { LocalDate.parse(it) }.getOrNull() }, text("text").orEmpty())
    }
    .distinct()

/** How many pieces of notes went to Gemini in one turn, counting repeats. */
fun piecesSent(steps: List<Step>): Int = searches(steps).sumOf { (it.result["results"] as? JsonArray)?.size ?: 0 }

/** Null when nothing was sent: the line is hidden. */
fun sentLine(sent: Int): String? = when {
    sent <= 0 -> null
    sent == 1 -> "1 piece of your notes was sent to Gemini."
    else -> "$sent pieces of your notes were sent to Gemini."
}

/** Why the model couldn't be reached, in plain words. */
fun failureLine(error: AnswerError): String = when (error) {
    AnswerError.OFFLINE -> "Couldn't reach Gemini. Check your connection."
    AnswerError.QUOTA -> "Gemini is busy right now. Wait a minute."
    AnswerError.BLOCKED -> "Gemini wouldn't answer this one."
    AnswerError.SERVICE -> "Gemini had a problem."
    AnswerError.GARBLED -> "Gemini's answer came back garbled."
    AnswerError.BUDGET -> "You've used today's AI budget. It resets tomorrow."
}

/** One line of what a live session did. [failed] lines say why, so a spoken "done" can be checked. */
data class Happened(val text: String, val failed: Boolean = false)

/** "Searched notes", "Added a task: Call the plumber". [call] gives the inputs the result came from. */
fun happened(call: Step.Calling?, result: Step.Result): Happened {
    val a = call?.takeIf { it.tool == result.tool }?.args.orEmpty()
    fun with(text: String, key: String) = text + (a.textOrNull(key)?.let { ": $it" } ?: "")
    if (!result.ok) {
        val text = when (result.tool) {
            SearchNotesTool.NAME -> "Couldn't search notes"
            ListTasksTool.NAME -> "Couldn't read your tasks"
            CreateTaskTool.NAME -> with("Didn't add the task", "title")
            SetReminderTool.NAME -> with("Didn't set the reminder", "message")
            MakePlanTool.NAME -> "Didn't make a plan"
            RememberTool.NAME -> with("Didn't remember", "fact")
            else -> "No tool called ${result.tool}"
        }
        return Happened("$text. ${reasonOf(result.result)}", failed = true)
    }
    val text = when (result.tool) {
        SearchNotesTool.NAME -> "Searched notes"
        ListTasksTool.NAME -> "Checked your tasks"
        CreateTaskTool.NAME ->
            if (result.result["status"] == JsonPrimitive(CreateTaskTool.EXISTS)) with("Already on your list", "title")
            else with("Added a task", "title")
        SetReminderTool.NAME -> with("Set a reminder", "message")
        MakePlanTool.NAME -> "Made a plan"
        RememberTool.NAME -> with("Remembered", "fact")
        else -> "Ran ${result.tool}"
    }
    return Happened(text)
}

package com.vysio.ui.goals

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
import java.util.Locale

/** Goals to try on an empty screen. */
val exampleGoals = listOf(
    "Plan my week from my notes",
    "Make sure I don't miss any bill this month",
)

const val STOPPED_BY_YOU = "You pressed Stop."
const val NOTHING_CHANGED = "Nothing was changed"

enum class StepIcon { SEARCH, TASKS, REMINDER, PLAN, MEMORY, OTHER }

/** One row of the timeline. [failed] rows are amber, with [reason] under them. */
data class StepLine(val text: String, val icon: StepIcon, val failed: Boolean = false, val reason: String? = null)

fun iconOf(tool: String): StepIcon = when (tool) {
    SearchNotesTool.NAME -> StepIcon.SEARCH
    ListTasksTool.NAME, CreateTaskTool.NAME -> StepIcon.TASKS
    SetReminderTool.NAME -> StepIcon.REMINDER
    MakePlanTool.NAME -> StepIcon.PLAN
    RememberTool.NAME -> StepIcon.MEMORY
    else -> StepIcon.OTHER
}

/** Friendly words for the timeline: "Searching notes for electricity bill", "Found 2 notes". Null for the end steps. */
fun stepLine(step: Step): StepLine? = when (step) {
    is Step.Calling -> StepLine(callingText(step), iconOf(step.tool))
    is Step.Result -> resultLine(step)
    is Step.Answer, is Step.Stopped -> null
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

/** "5 steps · 6,200 tokens". */
fun usageLine(steps: Int, tokens: Int): String =
    "${if (steps == 1) "1 step" else "$steps steps"} · ${String.format(Locale.US, "%,d", tokens)} tokens"

/** What really changed, or that nothing did. */
fun changeLines(changes: List<String>): List<String> = changes.ifEmpty { listOf(NOTHING_CHANGED) }

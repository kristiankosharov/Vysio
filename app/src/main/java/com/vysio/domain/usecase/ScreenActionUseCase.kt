package com.vysio.domain.usecase

import com.vysio.data.repository.NoteRepository
import com.vysio.domain.model.ActionKind
import com.vysio.domain.model.Block
import com.vysio.domain.tools.CreateTaskTool
import com.vysio.domain.tools.SetReminderTool
import com.vysio.domain.tools.ToolError
import kotlinx.serialization.json.JsonPrimitive
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject

/** What the Allow card asks, and what a tap really did. */
data class ActionPlan(val question: String, val reminder: Boolean)

private val dayMonth = DateTimeFormatter.ofPattern("d MMM", Locale.UK)

/**
 * A button on a designed screen does only what Vysio's own tools do (Day 19), for a note that exists, after the
 * user taps Allow. The note is read again here: the screen may be minutes old.
 */
class ScreenActionUseCase @Inject constructor(
    private val notes: NoteRepository,
    private val setReminder: SetReminderTool,
    private val createTask: CreateTaskTool,
) {
    /** "Set a reminder on 17 Dec for Electricity bill?" Null if the note is gone or has no date any more. */
    suspend fun plan(action: Block.Action): ActionPlan? {
        val note = notes.getById(action.noteId) ?: return null
        return when (action.kind) {
            ActionKind.REMIND_DAY_BEFORE -> note.date?.let { ActionPlan("Set a reminder on ${it.minusDays(1).format(dayMonth)} for ${note.title}?", true) }
            ActionKind.ADD_TASK -> ActionPlan("Add the task \"${note.title}\"" + (note.date?.let { ", due ${it.format(dayMonth)}" } ?: "") + "?", false)
        }
    }

    /** Runs after Allow. The line to show: what happened, or why it couldn't. */
    suspend fun run(action: Block.Action): String {
        val note = notes.getById(action.noteId) ?: return "That note is gone."
        return try {
            when (action.kind) {
                ActionKind.REMIND_DAY_BEFORE -> {
                    val day = note.date?.minusDays(1) ?: return "That note has no date."
                    setReminder.run(mapOf("message" to JsonPrimitive("${note.title} is tomorrow"), "when" to JsonPrimitive("${day}T09:00")))
                    "Reminder set for ${day.format(dayMonth)}, 9:00."
                }
                ActionKind.ADD_TASK -> {
                    val args = buildMap {
                        put("title", JsonPrimitive(note.title))
                        note.date?.let { put("due", JsonPrimitive(it.toString())) }
                    }
                    val status = createTask.run(args)["status"]
                    if (status == JsonPrimitive(CreateTaskTool.EXISTS)) "\"${note.title}\" is already on your list." else "Added \"${note.title}\" to Tasks."
                }
            }
        } catch (e: ToolError) {
            e.message ?: "That didn't work."
        }
    }

    companion object {
        fun shortDate(d: LocalDate): String = d.format(dayMonth)
    }
}

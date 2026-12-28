package com.vysio.domain.tools

import com.vysio.data.model.ToolParam
import com.vysio.data.model.ToolSpec
import com.vysio.data.reminder.ReminderScheduler
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.Clock
import java.time.Duration
import java.time.LocalDateTime
import javax.inject.Inject

/** A write tool: a notification on this phone later. Past dates and dates over a year away go back to the model. */
class SetReminderTool @Inject constructor(
    private val reminders: ReminderScheduler,
    private val clock: Clock,
) : VysioTool {
    override val name = NAME
    override val changesThings = true
    override val declaration = ToolSpec(
        name,
        "Show a notification on this phone at a date and time.",
        listOf(
            ToolParam("message", "The reminder text, under 12 words"),
            ToolParam("when", "Local date and time as YYYY-MM-DDTHH:MM, for example 2026-12-18T09:00"),
        ),
    )

    override fun describe(args: Map<String, JsonElement>) =
        "Remind you: ${args.textOrNull("message")}, at ${args.textOrNull("when")?.replace('T', ' ')}"

    override suspend fun run(args: Map<String, JsonElement>): JsonObject {
        val message = args.text("message")
        val at = runCatching { LocalDateTime.parse(args.text("when")) }.getOrNull()
            ?: throw ToolError("when must look like 2026-12-18T09:00")
        val now = LocalDateTime.now(clock).withNano(0)
        // Real time between the two, in the phone's zone: over a clock change a day has 23 or 25 hours.
        val wait = Duration.between(now.atZone(clock.zone), at.atZone(clock.zone))
        if (wait.isNegative) throw ToolError("$at is in the past. It is now $now.")
        if (wait.toDays() > 366) throw ToolError("$at is more than a year away. Check the date with the user.")
        reminders.schedule(message, at, wait)
        return buildJsonObject { put("status", SET); put("when", at.toString()) }
    }

    companion object {
        const val NAME = "setReminder"
        const val SET = "set"
    }
}

package com.vysio.domain.tools

import com.vysio.data.model.ToolParam
import com.vysio.data.model.ToolSpec
import com.vysio.data.repository.TaskRepository
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.LocalDate
import javax.inject.Inject

/** A write tool. The result tells the model the truth: "created" or "already exists". */
class CreateTaskTool @Inject constructor(private val tasks: TaskRepository) : VysioTool {
    override val name = NAME
    override val changesThings = true
    override val declaration = ToolSpec(
        name,
        "Add one task to the user's to-do list. It does not send a notification; use setReminder for that.",
        listOf(
            ToolParam("title", "What to do, under 10 words"),
            ToolParam("due", "Due date as YYYY-MM-DD. Leave out if there is none", optional = true),
        ),
    )

    override fun describe(args: Map<String, JsonElement>) =
        "Add task: ${args.textOrNull("title")}" + (args.textOrNull("due")?.let { ", due $it" } ?: "")

    override suspend fun run(args: Map<String, JsonElement>): JsonObject {
        val due = args.textOrNull("due")?.let {
            runCatching { LocalDate.parse(it) }.getOrNull() ?: throw ToolError("due must look like 2026-12-18")
        }
        val created = tasks.add(args.text("title"), due)
        return buildJsonObject { put("status", if (created) CREATED else EXISTS) }
    }

    companion object {
        const val NAME = "createTask"
        const val CREATED = "created"
        const val EXISTS = "already exists"
    }
}

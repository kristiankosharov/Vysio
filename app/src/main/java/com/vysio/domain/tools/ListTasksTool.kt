package com.vysio.domain.tools

import com.vysio.data.model.ToolSpec
import com.vysio.data.repository.TaskRepository
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import javax.inject.Inject

/** A read tool: the model sees what's already there before it adds, and checks its work after. */
class ListTasksTool @Inject constructor(private val tasks: TaskRepository) : VysioTool {
    override val name = NAME
    override val changesThings = false
    override val declaration = ToolSpec(
        name, "List the user's open tasks. Use it before adding tasks, and after, to check your work.", emptyList(),
    )

    override fun describe(args: Map<String, JsonElement>) = "List tasks"

    override suspend fun run(args: Map<String, JsonElement>): JsonObject {
        val open = tasks.open()
        return buildJsonObject {
            putJsonArray("tasks") {
                open.forEach { t -> addJsonObject { put("title", t.title); put("due", t.due?.toString()) } }
            }
        }
    }

    companion object { const val NAME = "listTasks" }
}

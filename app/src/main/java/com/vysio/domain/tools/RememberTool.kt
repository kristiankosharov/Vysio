package com.vysio.domain.tools

import com.vysio.data.model.ToolParam
import com.vysio.data.model.ToolSpec
import com.vysio.data.repository.MemoryRepository
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import javax.inject.Inject

/** A write tool: the user sees and approves every fact before it's kept. */
class RememberTool @Inject constructor(private val memory: MemoryRepository) : VysioTool {
    override val name = NAME
    override val changesThings = true
    override val declaration = ToolSpec(
        name,
        "Save one lasting fact or preference about the user, like \"prefers reminders at 8 am\". " +
            "Not for tasks, dates or anything already in the notes.",
        listOf(ToolParam("fact", "One short sentence")),
    )

    override fun describe(args: Map<String, JsonElement>) = "Remember: ${args.textOrNull("fact")}"

    override suspend fun run(args: Map<String, JsonElement>): JsonObject {
        memory.add(args.text("fact").take(MAX_LENGTH))
        return buildJsonObject { put("status", "saved") }
    }

    companion object {
        const val NAME = "remember"
        const val MAX_LENGTH = 200
    }
}

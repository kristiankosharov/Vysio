package com.vysio.domain.tools

import com.vysio.data.model.ToolSpec
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** One small interface for every tool the assistant can use. */
interface VysioTool {
    val name: String
    val changesThings: Boolean            // true: ask the user first
    val declaration: ToolSpec             // what the model sees
    fun describe(args: Map<String, JsonElement>): String // what the user sees
    suspend fun run(args: Map<String, JsonElement>): JsonObject
    /** What the model gets of a [result]. The screen keeps the original, so notes read as they were written. */
    fun forModel(result: JsonObject): JsonObject = result
}

/** A message the model can read and act on, like "when must be in the future". */
class ToolError(message: String) : Exception(message)

fun Map<String, JsonElement>.textOrNull(key: String): String? =
    (this[key] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }

fun Map<String, JsonElement>.text(key: String): String =
    textOrNull(key) ?: throw ToolError("Missing \"$key\". Ask the user for it.")

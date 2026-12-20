package com.vysio.data.model

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/** What the model reads about a tool: when to use it, and what to fill in. Every parameter is text today. */
data class ToolSpec(val name: String, val description: String, val params: List<ToolParam>)

data class ToolParam(val name: String, val description: String, val optional: Boolean = false)

/** The model asking for a tool. [args] come straight from the model: check every one. */
data class ToolCall(val name: String, val args: Map<String, JsonElement>, val id: String?)

/** What a tool said, sent back to the model under the call's [id]. */
data class ToolResult(val name: String, val response: JsonObject, val id: String?)

/** The model's turn in a chat: words for the user, tools it wants run first, or no turn at all. */
sealed interface ModelTurn {
    data class Text(val text: String) : ModelTurn
    data class Calls(val calls: List<ToolCall>) : ModelTurn
    data class Failed(val error: AnswerError) : ModelTurn
}

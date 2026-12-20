package com.vysio.data.model

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/** What the model reads about a tool: when to use it, and what to fill in. */
data class ToolSpec(val name: String, val description: String, val params: List<ToolParam>)

/** A text parameter, or with [list] a list of texts (like makePlan's steps). */
data class ToolParam(val name: String, val description: String, val optional: Boolean = false, val list: Boolean = false)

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

/** One reply in an agent run: words, tools to run, and the tokens it cost. No calls means the model is done. */
data class Turn(val text: String?, val calls: List<ToolCall>, val tokens: Int)

/** What the agent sends: the goal first, then the results of each round. */
sealed interface BrainMessage {
    data class Goal(val text: String) : BrainMessage
    data class Results(val results: List<ToolResult>) : BrainMessage
}

/** The model couldn't be reached or wouldn't answer. No Firebase exception leaves the data layer. */
class BrainError(val error: AnswerError) : Exception("Gemini failed: $error")

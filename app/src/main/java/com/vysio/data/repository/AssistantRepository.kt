package com.vysio.data.repository

import com.vysio.data.model.ModelTurn
import com.vysio.data.model.ToolResult
import com.vysio.data.model.ToolSpec

interface AssistantRepository {
    /** A new conversation with a model that may ask for [tools]. */
    fun openChat(tools: List<ToolSpec>, extraRules: String = ""): AssistantChat
}

/** One conversation: it remembers what was said, so the results can follow the calls. */
interface AssistantChat {
    suspend fun send(message: String): ModelTurn
    /** Every result of one turn goes back together, in one message. */
    suspend fun sendResults(results: List<ToolResult>): ModelTurn
}

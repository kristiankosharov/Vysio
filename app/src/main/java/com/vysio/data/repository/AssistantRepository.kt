package com.vysio.data.repository

import com.vysio.data.model.BrainMessage
import com.vysio.data.model.ModelTurn
import com.vysio.data.model.ToolResult
import com.vysio.data.model.ToolSpec
import com.vysio.data.model.Turn

interface AssistantRepository {
    /** A new conversation with a model that may ask for [tools]. */
    fun openChat(tools: List<ToolSpec>, extraRules: String = ""): AssistantChat
    /** A new conversation for one goal of the agent. */
    fun openBrain(tools: List<ToolSpec>, extraRules: String): Brain
}

/** The agent talks to this, not to Gemini, so a test can give it a scripted brain and no network. */
fun interface Brain {
    /** Throws [com.vysio.data.model.BrainError] if the model can't be reached. */
    suspend fun send(message: BrainMessage): Turn
}

/** One conversation: it remembers what was said, so the results can follow the calls. */
interface AssistantChat {
    suspend fun send(message: String): ModelTurn
    /** Every result of one turn goes back together, in one message. */
    suspend fun sendResults(results: List<ToolResult>): ModelTurn
}

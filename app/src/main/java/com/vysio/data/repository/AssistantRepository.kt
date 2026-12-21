package com.vysio.data.repository

import com.vysio.data.model.BrainMessage
import com.vysio.data.model.ToolSpec
import com.vysio.data.model.Turn

interface AssistantRepository {
    /** A new conversation for the agent. It remembers earlier messages, so "at 4 pm" still means the dentist. */
    fun openBrain(tools: List<ToolSpec>, extraRules: String): Brain
}

/** The agent talks to this, not to Gemini, so a test can give it a scripted brain and no network. */
fun interface Brain {
    /** Throws [com.vysio.data.model.BrainError] if the model can't be reached. */
    suspend fun send(message: BrainMessage): Turn
}

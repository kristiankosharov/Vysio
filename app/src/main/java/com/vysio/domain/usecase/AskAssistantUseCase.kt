package com.vysio.domain.usecase

import com.vysio.data.model.ModelTurn
import com.vysio.data.model.ToolResult
import com.vysio.data.repository.AssistantChat
import com.vysio.data.repository.AssistantRepository
import com.vysio.domain.model.AssistantReply
import com.vysio.domain.model.ToolRun
import com.vysio.domain.tools.ToolRunner
import javax.inject.Inject

/** The model asks, our code runs the tools, and again, until the model answers or [MAX_ROUNDS] runs out. */
class AskAssistantUseCase @Inject constructor(private val assistant: AssistantRepository) {

    /** One conversation: keep it for the next message, so "at 4 pm" still means the dentist. */
    fun openChat(runner: ToolRunner): AssistantChat = assistant.openChat(runner.tools.map { it.declaration })

    suspend operator fun invoke(
        message: String,
        runner: ToolRunner,
        chat: AssistantChat = openChat(runner),
        onRan: (ToolRun) -> Unit = {},
    ): AssistantReply {
        var turn = chat.send(message)
        // Often two rounds: searchNotes to find the date, then setReminder with it.
        repeat(MAX_ROUNDS) {
            val calls = when (val t = turn) {
                is ModelTurn.Text -> return AssistantReply.Said(t.text)
                is ModelTurn.Failed -> return AssistantReply.Failed(t.error)
                is ModelTurn.Calls -> t.calls
            }
            // The model may ask for two tools at once: run them all, then send every result back together.
            val results = calls.map { call ->
                ToolResult(call.name, runner.run(call), call.id).also { onRan(ToolRun(it.name, it.response)) }
            }
            turn = chat.sendResults(results)
        }
        return when (val t = turn) {
            is ModelTurn.Text -> AssistantReply.Said(t.text)
            is ModelTurn.Failed -> AssistantReply.Failed(t.error)
            is ModelTurn.Calls -> AssistantReply.Said(TOO_MANY_STEPS)
        }
    }

    companion object {
        const val MAX_ROUNDS = 5
        const val TOO_MANY_STEPS = "That needed too many steps. Try asking for one thing at a time."
    }
}

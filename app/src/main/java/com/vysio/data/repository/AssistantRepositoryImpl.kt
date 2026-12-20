package com.vysio.data.repository

import com.google.firebase.ai.Chat
import com.google.firebase.ai.type.FunctionResponsePart
import com.google.firebase.ai.type.GenerateContentResponse
import com.google.firebase.ai.type.content
import com.vysio.data.ai.ToolChatStarter
import com.vysio.data.ai.assistantInstruction
import com.vysio.data.ai.toDeclaration
import com.vysio.data.model.BrainError
import com.vysio.data.model.BrainMessage
import com.vysio.data.model.ModelTurn
import com.vysio.data.model.ToolCall
import com.vysio.data.model.ToolResult
import com.vysio.data.model.ToolSpec
import com.vysio.data.model.Turn
import kotlinx.coroutines.CancellationException
import java.time.Clock
import java.time.LocalDateTime
import javax.inject.Inject

class AssistantRepositoryImpl @Inject constructor(
    private val starter: ToolChatStarter,
    private val clock: Clock,
) : AssistantRepository {
    override fun openChat(tools: List<ToolSpec>, extraRules: String): AssistantChat =
        GeminiAssistantChat(start(tools, extraRules))

    override fun openBrain(tools: List<ToolSpec>, extraRules: String): Brain = GeminiBrain(start(tools, extraRules))

    private fun start(tools: List<ToolSpec>, extraRules: String) =
        starter.start(tools.map { it.toDeclaration() }, assistantInstruction(LocalDateTime.now(clock), extraRules))
}

private class GeminiBrain(private val chat: Chat) : Brain {
    override suspend fun send(message: BrainMessage): Turn = try {
        val reply = when (message) {
            is BrainMessage.Goal -> chat.sendMessage(message.text)
            is BrainMessage.Results -> chat.sendMessage(content { message.results.forEach { part(FunctionResponsePart(it.name, it.response, it.id)) } })
        }
        Turn(reply.text, reply.functionCalls.map { ToolCall(it.name, it.args, it.id) }, reply.usageMetadata?.totalTokenCount ?: 0)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        throw BrainError(e.toAnswerError())
    }
}

private class GeminiAssistantChat(private val chat: Chat) : AssistantChat {
    override suspend fun send(message: String) = turn { chat.sendMessage(message) }

    override suspend fun sendResults(results: List<ToolResult>) = turn {
        chat.sendMessage(content { results.forEach { part(FunctionResponsePart(it.name, it.response, it.id)) } })
    }

    private inline fun turn(call: () -> GenerateContentResponse): ModelTurn = try {
        val response = call()
        val calls = response.functionCalls
        if (calls.isEmpty()) ModelTurn.Text(response.text.orEmpty())
        else ModelTurn.Calls(calls.map { ToolCall(it.name, it.args, it.id) })
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        ModelTurn.Failed(e.toAnswerError())
    }
}

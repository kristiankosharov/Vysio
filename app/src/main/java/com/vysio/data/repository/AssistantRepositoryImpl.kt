package com.vysio.data.repository

import com.google.firebase.ai.Chat
import com.google.firebase.ai.type.FunctionResponsePart
import com.google.firebase.ai.type.content
import com.vysio.data.ai.ToolChatStarter
import com.vysio.data.ai.ANSWER_MODEL
import com.vysio.data.ai.assistantInstruction
import com.vysio.data.ai.cost
import com.vysio.data.cost.CostMeter
import com.vysio.data.ai.toDeclaration
import com.vysio.data.model.BrainError
import com.vysio.data.model.BrainMessage
import com.vysio.data.model.Feature
import com.vysio.data.model.ToolCall
import com.vysio.data.model.ToolSpec
import com.vysio.data.model.Turn
import kotlinx.coroutines.CancellationException
import java.time.Clock
import java.time.LocalDateTime
import javax.inject.Inject

class AssistantRepositoryImpl @Inject constructor(
    private val starter: ToolChatStarter,
    private val clock: Clock,
    private val meter: CostMeter,
) : AssistantRepository {
    override fun openBrain(tools: List<ToolSpec>, extraRules: String): Brain = GeminiBrain(start(tools, extraRules), meter)

    private fun start(tools: List<ToolSpec>, extraRules: String) =
        starter.start(tools.map { it.toDeclaration() }, assistantInstruction(LocalDateTime.now(clock), extraRules))
}

/**
 * Day 20's brain, now with a budget. The chat resends its whole history every step, so the start of each
 * prompt repeats: that is where Gemini's implicit caching pays, from step 2 on.
 */
private class GeminiBrain(private val chat: Chat, private val meter: CostMeter) : Brain {
    override suspend fun send(message: BrainMessage): Turn = try {
        meter.check(Feature.AGENT) // stop before the call, not after
        val reply = when (message) {
            is BrainMessage.Goal -> chat.sendMessage(message.text)
            is BrainMessage.Results -> chat.sendMessage(content { message.results.forEach { part(FunctionResponsePart(it.name, it.response, it.id)) } })
        }
        reply.usageMetadata?.let { meter.record(it.cost(Feature.AGENT, ANSWER_MODEL)) }
        Turn(reply.text, reply.functionCalls.map { ToolCall(it.name, it.args, it.id) }, reply.usageMetadata?.totalTokenCount ?: 0)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        throw BrainError(e.toAnswerError())
    }
}

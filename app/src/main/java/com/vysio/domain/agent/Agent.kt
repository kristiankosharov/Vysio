package com.vysio.domain.agent

import com.vysio.data.model.AnswerError
import com.vysio.data.model.BrainError
import com.vysio.data.model.BrainMessage
import com.vysio.data.model.ToolResult
import com.vysio.data.repository.Brain
import com.vysio.domain.tools.CreateTaskTool
import com.vysio.domain.tools.ToolRunner
import com.vysio.domain.usecase.outputProblems
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** What the agent is doing, one step at a time, so the screen can show each as it happens. */
sealed interface Step {
    data class Calling(val tool: String, val args: Map<String, JsonElement>) : Step
    /** [change]: what really changed, if this call changed something. The screen keeps it if the user presses Stop. */
    data class Result(val tool: String, val ok: Boolean, val result: JsonObject, val change: String? = null) : Step
    data class Answer(val text: String, val changes: List<String>, val steps: Int, val tokens: Int) : Step
    data class Stopped(val why: String, val changes: List<String>) : Step
}

/**
 * The loop: send, run the tools the model asks for, send the results back, until it answers or a limit
 * stops it. [Step.Answer.changes] is kept by this code from the tools' results, never from the model's words.
 */
class Agent(
    private val brain: Brain,
    private val runner: ToolRunner,
    private val maxSteps: Int = 8,
    private val maxTokens: Int = 40_000,
    known: String = "",
) {
    /** Where an answer's numbers may come from: [known], what the user said, and what the tools really returned. Kept for follow-ups. */
    private val facts = StringBuilder(known)

    fun run(goal: String): Flow<Step> = flow {
        val changes = mutableListOf<String>()     // what really happened, kept by code
        val seen = HashMap<String, Int>()         // the same call again and again = stuck
        var tokens = 0
        facts.append(' ').append(goal)
        var message: BrainMessage = BrainMessage.Goal(goal)

        for (step in 1..maxSteps) {
            val turn = try {
                brain.send(message)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                emit(Step.Stopped(stopLine(e), changes.toList()))
                return@flow
            }
            tokens += turn.tokens

            if (turn.calls.isEmpty()) {
                val text = turn.text.orEmpty()
                val problem = outputProblems(text, facts.toString()).firstOrNull()
                // The kind of problem, never the value: that would hand the user the very thing it stopped.
                if (problem != null) emit(Step.Stopped("The answer had ${problem.substringBefore(":")}, so I'm not showing it.", changes.toList()))
                else emit(Step.Answer(text, changes.toList(), step, tokens))
                return@flow
            }
            if (tokens > maxTokens) {
                emit(Step.Stopped("Token limit reached ($tokens)", changes.toList()))
                return@flow
            }

            val results = turn.calls.map { call ->
                val key = "${call.name} ${call.args}"
                val times = (seen[key] ?: 0) + 1
                seen[key] = times
                if (times > 2) {
                    emit(Step.Stopped("Stuck: called ${call.name} $times times with the same input", changes.toList()))
                    return@flow
                }
                emit(Step.Calling(call.name, call.args))
                val result = runner.run(call)
                val ok = "error" !in result
                val tool = runner.tools.find { it.name == call.name }
                val already = result["status"] == JsonPrimitive(CreateTaskTool.EXISTS)
                val change = if (ok && !already && tool?.changesThings == true) tool.describe(call.args) else null
                if (change != null) {
                    changes += change
                    seen.clear() // something changed, so looking again is fine
                    seen[key] = times
                }
                if (ok) facts.append(' ').append(result).append(' ').append(change.orEmpty())
                emit(Step.Result(call.name, ok, result, change))
                ToolResult(call.name, runner.forModel(call, result), call.id)
            }
            message = BrainMessage.Results(results)
        }
        emit(Step.Stopped("Stopped after $maxSteps steps", changes.toList()))
    }

    /** The budget isn't a failure to reach the model: the call was never made, on purpose. */
    private fun stopLine(e: Exception): String =
        if ((e as? BrainError)?.error == AnswerError.BUDGET) "You've used today's AI budget. It resets tomorrow."
        else "Couldn't reach the model: ${reason(e)}"

    private fun reason(e: Exception): String = when ((e as? BrainError)?.error) {
        AnswerError.OFFLINE -> "no connection"
        AnswerError.QUOTA -> "Gemini is busy, wait a minute"
        AnswerError.BLOCKED -> "Gemini wouldn't answer this"
        AnswerError.GARBLED -> "the reply came back garbled"
        AnswerError.SERVICE, AnswerError.BUDGET, null -> "Gemini had a problem"
    }
}

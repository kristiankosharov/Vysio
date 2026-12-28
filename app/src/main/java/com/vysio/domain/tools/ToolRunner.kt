package com.vysio.domain.tools

import com.vysio.data.model.ToolCall
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Every call goes through one door: the tool must exist, a tool that changes something asks the
 * user first, and every problem becomes a clear error for the model. Nothing here trusts the model.
 */
class ToolRunner(val tools: List<VysioTool>, private val approve: suspend (tool: String, text: String) -> Boolean) {

    suspend fun run(call: ToolCall): JsonObject {
        val tool = tools.find { it.name == call.name }
            ?: return error("There is no tool called ${call.name}")
        return try {
            if (tool.changesThings && !approve(tool.name, tool.describe(call.args))) error(DECLINED)
            else tool.run(call.args)
        } catch (e: CancellationException) {
            throw e
        } catch (e: ToolError) {
            error(e.message.orEmpty()) // safe to show the model: we wrote it
        } catch (e: Exception) {
            error(FAILED) // the details stay out of the model
        }
    }

    /** Every result passes here on its way to a model, Gemini or the voice agent: note text leaves fenced. */
    fun forModel(call: ToolCall, result: JsonObject): JsonObject = tools.find { it.name == call.name }?.forModel(result) ?: result

    private fun error(text: String) = buildJsonObject { put("error", text) }

    companion object {
        const val DECLINED = "The user said no. Don't try it again."
        const val FAILED = "The tool failed. Tell the user."
    }
}

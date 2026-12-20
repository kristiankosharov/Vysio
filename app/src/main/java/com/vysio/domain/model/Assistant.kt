package com.vysio.domain.model

import com.vysio.data.model.AnswerError
import com.vysio.data.model.Task
import kotlinx.serialization.json.JsonObject
import java.time.LocalDate

/** A tool that ran (or was refused) and what it told the model. */
data class ToolRun(val tool: String, val result: JsonObject)

sealed interface AssistantReply {
    data class Said(val text: String) : AssistantReply
    data class Failed(val error: AnswerError) : AssistantReply
}

/** Not done, and its day has passed. */
fun Task.isOverdue(today: LocalDate): Boolean = !done && due != null && due < today

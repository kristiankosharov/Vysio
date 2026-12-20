package com.vysio.domain.tools

import com.vysio.data.model.ToolParam
import com.vysio.data.model.ToolSpec
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

/** It only shows the plan to the user. Writing a plan first helps the model stay on track. */
class MakePlanTool(private val onPlan: (List<String>) -> Unit) : VysioTool {
    override val name = NAME
    override val changesThings = false
    override val declaration = ToolSpec(
        name,
        "Show the user your plan. Call this first when a goal needs more than one step.",
        listOf(ToolParam("steps", "2 to 5 short steps", list = true)),
    )

    override fun describe(args: Map<String, JsonElement>) = "Show the plan"

    override suspend fun run(args: Map<String, JsonElement>): JsonObject {
        val steps = (args["steps"] as? JsonArray).orEmpty()
            .mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf(String::isNotEmpty) }
        if (steps.size !in 2..5) throw ToolError("Give 2 to 5 steps")
        onPlan(steps)
        return buildJsonObject { put("status", "shown") }
    }

    companion object { const val NAME = "makePlan" }
}

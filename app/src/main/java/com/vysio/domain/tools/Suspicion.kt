package com.vysio.domain.tools

import com.vysio.domain.usecase.looksLikeOrders
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/** Set when the agent reads a note that looks like it gives orders. One per agent or voice session. */
class Suspicion {
    @Volatile var reason: String? = null
}

/** The same tool, but what it read is checked: a note that gives orders sets [suspicion]. */
fun VysioTool.watchedBy(suspicion: Suspicion): VysioTool {
    val tool = this
    return object : VysioTool by tool {
        override suspend fun run(args: Map<String, JsonElement>): JsonObject =
            tool.run(args).also { if (looksLikeOrders(it.toString())) suspicion.reason = "a note that looks like it gives orders" }
    }
}

/** Use in place of gate::ask in ToolRunner. The agent can still ask and you still decide, but now you know to look closely. */
fun warningApprove(gate: ApprovalGate, suspicion: Suspicion): suspend (tool: String, text: String) -> Boolean = { tool, text ->
    val warning = suspicion.reason?.let { "Careful: Vysio just read $it. Check this before you allow it.\n\n" }.orEmpty()
    gate.ask(warning + text, tool)
}

package com.vysio.domain.tools

import com.vysio.data.model.EmbeddingOutcome
import com.vysio.data.model.ToolParam
import com.vysio.data.model.ToolSpec
import com.vysio.domain.usecase.AskNotesUseCase
import com.vysio.domain.usecase.fenced
import javax.inject.Inject
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

/** A read tool, so it never asks. It wraps Day 18's gather(); when nothing is found it says so. */
class SearchNotesTool @Inject constructor(private val notes: AskNotesUseCase) : VysioTool {
    override val name = NAME
    override val changesThings = false
    override val declaration = ToolSpec(
        name,
        "Search the user's saved notes by meaning. Use it for any question about bills, invites, " +
            "dates, plans or anything the user may have saved. Returns up to 5 matching pieces.",
        listOf(ToolParam("query", "What to look for, for example: electricity bill due date")),
    )

    override fun describe(args: Map<String, JsonElement>) = "Search notes for \"${args.textOrNull("query")}\""

    override suspend fun run(args: Map<String, JsonElement>): JsonObject {
        val sources = when (val found = notes.gather(args.text("query"))) {
            is EmbeddingOutcome.Done -> found.value
            is EmbeddingOutcome.ModelMissing -> throw ToolError("Search isn't set up on this phone yet. Tell the user.")
            is EmbeddingOutcome.Failed -> throw ToolError("Search failed. Tell the user.")
        }
        return buildJsonObject {
            putJsonArray("results") {
                sources.forEach { s ->
                    addJsonObject {
                        put("id", s.note.id) // lets the screen link the reply to the note
                        put("title", s.note.title)
                        put("date", s.note.date?.toString())
                        put("text", s.text)
                    }
                }
            }
            if (sources.isEmpty()) put("message", "No matching notes.")
        }
    }

    /** Each piece goes inside <note> tags, as in buildSafePrompt: the model can tell where other people's words are. */
    override fun forModel(result: JsonObject): JsonObject {
        val pieces = result["results"] as? JsonArray ?: return result
        val safe = pieces.map { piece ->
            val o = piece.jsonObject
            fun text(key: String) = fenced(o[key]?.jsonPrimitive?.contentOrNull.orEmpty())
            JsonObject(o + mapOf("title" to JsonPrimitive(text("title")), "text" to JsonPrimitive("<note>\n${text("text")}\n</note>")))
        }
        return JsonObject(result + ("results" to JsonArray(safe)))
    }

    companion object { const val NAME = "searchNotes" }
}

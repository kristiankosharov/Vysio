package com.vysio.domain.tools

import com.vysio.data.model.EmbeddingOutcome
import com.vysio.data.model.ToolParam
import com.vysio.data.model.ToolSpec
import com.vysio.domain.usecase.AskNotesUseCase
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import javax.inject.Inject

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

    companion object { const val NAME = "searchNotes" }
}

package com.vysio.ui.conversation

import com.vysio.data.model.AnswerError
import com.vysio.domain.agent.Step
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.addJsonObject
import java.time.LocalDate
import org.junit.Assert.assertNull
import org.junit.Assert.assertEquals
import org.junit.Test

class SourcesTextTest {
    private fun status(s: String) = buildJsonObject { put("status", s) }
    private fun error(e: String) = buildJsonObject { put("error", e) }
    private fun ran(tool: String, result: JsonObject) = Step.Result(tool, "error" !in result, result)

    @Test fun failureLines() {
        assertEquals(5, AnswerError.entries.map(::failureLine).toSet().size)
        assertEquals("Couldn't reach Gemini. Check your connection.", failureLine(AnswerError.OFFLINE))
    }

    private fun found(vararg pieces: Triple<Long, String, String?>) = ran("searchNotes", buildJsonObject {
        putJsonArray("results") {
            pieces.forEach { (id, text, date) -> addJsonObject { put("id", id); put("title", "Note $id"); put("date", date); put("text", text) } }
        }
    })

    @Test fun sourcesAreThePiecesSearchFoundOnceEach() {
        val runs = listOf(
            found(Triple(1, "Due 22 December", "2026-12-22"), Triple(2, "Milk, eggs", null)),
            Step.Calling("searchNotes", emptyMap()),
            ran("createTask", status("created")),
            found(Triple(1, "Due 22 December", "2026-12-22")), // searched again: same piece
            ran("searchNotes", error("Search failed. Tell the user.")),
            ran("searchNotes", buildJsonObject { putJsonArray("results") { add(buildJsonObject { put("title", "no id") }); add(JsonPrimitive("junk")) } }),
        )
        assertEquals(
            listOf(
                NoteSource(1, "Note 1", LocalDate.of(2026, 12, 22), "Due 22 December"),
                NoteSource(2, "Note 2", null, "Milk, eggs"),
            ),
            sourcesOf(runs),
        )
        assertEquals(5, piecesSent(runs)) // everything that went to Gemini, repeats too
        assertEquals(NoteSource(3, "Note 3", null, "x"), sourcesOf(listOf(found(Triple(3, "x", "someday")))).single()) // a bad date is left out
    }

    @Test fun sentLines() {
        assertNull(sentLine(0))
        assertEquals("1 piece of your notes was sent to Gemini.", sentLine(1))
        assertEquals("4 pieces of your notes were sent to Gemini.", sentLine(4))
    }

    @Test fun examplesMixQuestionsAndJobs() {
        assertEquals(listOf("What bills do I have?", "Remind me to pay the rent tomorrow at 9", "Plan my week from my notes"), examples)
    }
}

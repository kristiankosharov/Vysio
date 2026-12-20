package com.vysio.ui.assistant

import com.vysio.data.model.AnswerError
import com.vysio.domain.model.ToolRun
import com.vysio.domain.tools.ToolRunner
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

class AssistantTextTest {
    private fun status(s: String) = buildJsonObject { put("status", s) }
    private fun error(e: String) = buildJsonObject { put("error", e) }
    private fun line(tool: String, result: JsonObject) = ranLine(ToolRun(tool, result))

    @Test fun searchLines() {
        assertEquals("Searched notes", line("searchNotes", buildJsonObject { putJsonArray("results") { add(buildJsonObject { put("title", "Bill") }) } }))
        assertEquals("Searched notes: nothing found", line("searchNotes", buildJsonObject { putJsonArray("results") {}; put("message", "No matching notes.") }))
        assertEquals("Couldn't search notes", line("searchNotes", error("Search failed. Tell the user.")))
    }

    @Test fun taskLines() {
        assertEquals("Added a task", line("createTask", status("created")))
        assertEquals("That task was already on your list", line("createTask", status("already exists")))
        assertEquals("Didn't add the task: you said no", line("createTask", error(ToolRunner.DECLINED)))
        assertEquals("Couldn't add the task", line("createTask", error("due must look like 2026-12-18")))
    }

    @Test fun reminderLines() {
        assertEquals("Set a reminder", line("setReminder", status("set")))
        assertEquals("Didn't set the reminder: you said no", line("setReminder", error(ToolRunner.DECLINED)))
        assertEquals("Couldn't set the reminder", line("setReminder", error("is in the past")))
    }

    @Test fun anUnknownTool() {
        assertEquals("Asked for a tool Vysio doesn't have", line("deleteEverything", error("There is no tool called deleteEverything")))
    }

    @Test fun failureLines() {
        assertEquals(5, AnswerError.entries.map(::failureLine).toSet().size)
        assertEquals("Couldn't reach Gemini. Check your connection.", failureLine(AnswerError.OFFLINE))
    }

    private fun found(vararg pieces: Triple<Long, String, String?>) = ToolRun("searchNotes", buildJsonObject {
        putJsonArray("results") {
            pieces.forEach { (id, text, date) -> addJsonObject { put("id", id); put("title", "Note $id"); put("date", date); put("text", text) } }
        }
    })

    @Test fun sourcesAreThePiecesSearchFoundOnceEach() {
        val runs = listOf(
            found(Triple(1, "Due 22 December", "2026-12-22"), Triple(2, "Milk, eggs", null)),
            ToolRun("createTask", status("created")),
            found(Triple(1, "Due 22 December", "2026-12-22")), // searched again: same piece
            ToolRun("searchNotes", error("Search failed. Tell the user.")),
            ToolRun("searchNotes", buildJsonObject { putJsonArray("results") { add(buildJsonObject { put("title", "no id") }); add(JsonPrimitive("junk")) } }),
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

    @Test fun theThreeExamples() {
        assertEquals(listOf("What bills do I have?", "Add a task to call the plumber", "Remind me to pay the rent tomorrow at 9"), exampleMessages)
    }
}

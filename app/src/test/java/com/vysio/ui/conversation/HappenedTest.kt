package com.vysio.ui.conversation

import com.vysio.domain.agent.Step
import com.vysio.domain.tools.CreateTaskTool
import com.vysio.domain.tools.ToolRunner
import com.vysio.testing.args
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Test

class HappenedTest {
    private val ok = buildJsonObject { put("status", "ok") }
    private val no = buildJsonObject { put("error", ToolRunner.DECLINED) }
    private fun call(tool: String, vararg a: Pair<String, String>) = Step.Calling(tool, args(*a))
    private fun line(tool: String, result: kotlinx.serialization.json.JsonObject = ok, vararg a: Pair<String, String>) =
        happened(call(tool, *a), Step.Result(tool, "error" !in result, result))

    @Test fun eachToolThatRanGetsOneLine() {
        assertEquals(Happened("Searched notes"), line("searchNotes", ok, "query" to "bill"))
        assertEquals(Happened("Checked your tasks"), line("listTasks"))
        assertEquals(Happened("Added a task: Call the plumber"), line("createTask", ok, "title" to "Call the plumber"))
        assertEquals(Happened("Set a reminder: Pay rent"), line("setReminder", ok, "message" to "Pay rent"))
        assertEquals(Happened("Made a plan"), line("makePlan"))
        assertEquals(Happened("Remembered: I like mornings"), line("remember", ok, "fact" to "I like mornings"))
        assertEquals(Happened("Ran somethingNew"), line("somethingNew"))
    }

    @Test fun alreadyThereIsNotCalledAdded() {
        val exists = buildJsonObject { put("status", JsonPrimitive(CreateTaskTool.EXISTS)) }
        assertEquals(Happened("Already on your list: Pay rent"), line("createTask", exists, "title" to "Pay rent"))
    }

    @Test fun failuresSayWhy() {
        assertEquals(Happened("Didn't add the task: Pay rent. You said no.", failed = true), line("createTask", no, "title" to "Pay rent"))
        assertEquals(Happened("Didn't set the reminder. You said no.", failed = true), line("setReminder", no))
        listOf(
            "searchNotes" to "Couldn't search notes", "listTasks" to "Couldn't read your tasks",
            "makePlan" to "Didn't make a plan", "remember" to "Didn't remember", "flyToGoa" to "No tool called flyToGoa",
        ).forEach { (tool, text) -> assertEquals(Happened("$text. You said no.", failed = true), line(tool, no)) }
    }

    @Test fun inputsOfAnotherCallAreNotUsed() =
        assertEquals(Happened("Added a task"), happened(call("searchNotes", "title" to "x"), Step.Result("createTask", true, ok)))
}

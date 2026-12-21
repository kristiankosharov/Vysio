package com.vysio.ui.conversation

import com.vysio.domain.agent.Step
import com.vysio.domain.tools.ToolRunner
import com.vysio.testing.args
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StepTextTest {
    private fun ok(vararg pairs: Pair<String, String>) = buildJsonObject { pairs.forEach { (k, v) -> put(k, v) } }
    private fun error(text: String) = buildJsonObject { put("error", text) }
    private fun found(vararg ids: Long) = buildJsonObject {
        putJsonArray("results") { ids.forEach { id -> addJsonObject { put("id", id) } } }
    }
    private fun tasks(n: Int) = buildJsonObject { putJsonArray("tasks") { repeat(n) { addJsonObject { put("title", "t$it") } } } }
    private fun result(tool: String, r: JsonObject) = stepLine(Step.Result(tool, "error" !in r, r))!!

    @Test fun callsInFriendlyWords() {
        fun calling(tool: String, vararg a: Pair<String, String>) = stepLine(Step.Calling(tool, args(*a)))!!
        assertEquals(StepLine("Searching notes for electricity bill", StepIcon.SEARCH), calling("searchNotes", "query" to "electricity bill"))
        assertEquals("Searching notes for something", calling("searchNotes").text)
        assertEquals(StepLine("Checking your task list", StepIcon.TASKS), calling("listTasks"))
        assertEquals(StepLine("Adding a task: Pay rent", StepIcon.TASKS), calling("createTask", "title" to "Pay rent"))
        assertEquals("Adding a task", calling("createTask").text)
        assertEquals(StepLine("Setting a reminder: Dentist", StepIcon.REMINDER), calling("setReminder", "message" to "Dentist"))
        assertEquals("Setting a reminder", calling("setReminder").text)
        assertEquals(StepLine("Making a plan", StepIcon.PLAN), calling("makePlan"))
        assertEquals(StepLine("Remembering: has a cat", StepIcon.MEMORY), calling("remember", "fact" to "has a cat"))
        assertEquals("Remembering", calling("remember").text)
        assertEquals(StepLine("Asking for bookFlight", StepIcon.OTHER), calling("bookFlight"))
    }

    @Test fun resultsSayWhatHappened() {
        assertEquals("Found nothing", result("searchNotes", found()).text)
        assertEquals("Found 1 note", result("searchNotes", found(4, 4)).text) // two pieces of one note
        assertEquals("Found 2 notes", result("searchNotes", found(1, 2)).text)
        assertEquals("No open tasks", result("listTasks", tasks(0)).text)
        assertEquals("1 open task", result("listTasks", tasks(1)).text)
        assertEquals("3 open tasks", result("listTasks", tasks(3)).text)
        assertEquals("Task added", result("createTask", ok("status" to "created")).text)
        assertEquals("It was already on your list", result("createTask", ok("status" to "already exists")).text)
        assertEquals("Reminder set for 2026-12-25 17:00", result("setReminder", ok("status" to "set", "when" to "2026-12-25T17:00")).text)
        assertEquals("Reminder set", result("setReminder", ok("status" to "set")).text)
        assertEquals("Plan shown above", result("makePlan", ok("status" to "shown")).text)
        assertEquals("Saved to memory", result("remember", ok("status" to "saved")).text)
        assertEquals("Done", result("other", ok()).text)
    }

    @Test fun failuresAreAmberWithTheReason() {
        assertEquals(StepLine("Didn't add the task", StepIcon.TASKS, failed = true, reason = "You said no."), result("createTask", error(ToolRunner.DECLINED)))
        assertEquals("Something went wrong inside the tool.", result("setReminder", error(ToolRunner.FAILED)).reason)
        assertEquals("Give 2 to 5 steps", result("makePlan", error("Give 2 to 5 steps")).reason)
        assertEquals(
            listOf("Couldn't search notes", "Couldn't read your tasks", "Didn't set the reminder", "The plan wasn't shown", "Didn't remember it", "Vysio has no tool called x"),
            listOf("searchNotes", "listTasks", "setReminder", "makePlan", "remember", "x").map { result(it, error("e")).text },
        )
        assertEquals("No reason given.", reasonOf(buildJsonObject { }))
    }

    @Test fun theEndStepsAreNotTimelineRows() {
        assertNull(stepLine(Step.Answer("x", emptyList(), 1, 1)))
        assertNull(stepLine(Step.Stopped("x", emptyList())))
    }

    @Test fun usageAndChanges() {
        assertEquals("5 steps · 6,200 tokens", usageLine(5, 6200))
        assertEquals("1 step · 80 tokens", usageLine(1, 80))
        assertEquals(listOf(NOTHING_CHANGED), changeLines(emptyList()))
        assertEquals(listOf("Add task: Pay rent"), changeLines(listOf("Add task: Pay rent")))
    }

    @Test fun moreStepsCountsRight() {
        assertEquals("+1 more step", moreSteps(1))
        assertEquals("+3 more steps", moreSteps(3))
    }

    @Test fun stepsFoldToTheLatestRowAndEveryFailure() {
        val search = Step.Calling("searchNotes", args("query" to "rent"))
        val found = Step.Result("searchNotes", true, buildJsonObject { putJsonArray("results") { addJsonObject { put("id", 1) } } })
        val add = Step.Calling("createTask", args("title" to "Pay rent"))
        val no = Step.Result("createTask", false, buildJsonObject { put("error", ToolRunner.DECLINED) })
        assertEquals(emptyList<StepLine>(), foldedSteps(emptyList()))
        assertEquals(listOf("Searching notes for rent"), foldedSteps(listOf(search)).map { it.text }) // working on it
        assertEquals(listOf("Found 1 note"), foldedSteps(listOf(search, found)).map { it.text })
        assertEquals(listOf("Adding a task: Pay rent"), foldedSteps(listOf(search, found, add)).map { it.text })
        // A failure is never folded away, even when it's the last step.
        assertEquals(listOf("Didn't add the task"), foldedSteps(listOf(search, found, add, no)).map { it.text })
        assertEquals(listOf("Found 1 note", "Didn't add the task"), foldedSteps(listOf(add, no, search, found)).map { it.text })
    }
}

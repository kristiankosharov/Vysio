package com.vysio.domain.tools

import com.vysio.data.model.Task
import com.vysio.testing.FakeMemory
import com.vysio.testing.FakeTaskRepository
import com.vysio.testing.args
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.addJsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class AgentToolsTest {

    // --- makePlan ---

    private var shown: List<String>? = null
    private val plan = MakePlanTool { shown = it }
    private fun steps(vararg s: String) = mapOf("steps" to JsonArray(s.map(::JsonPrimitive)))

    @Test fun makePlanOnlyShowsThePlan() = runTest {
        assertFalse(plan.changesThings)
        assertTrue(plan.declaration.params.single().list)
        assertEquals("Show the plan", plan.describe(emptyMap()))
        assertEquals(buildJsonObject { put("status", "shown") }, plan.run(steps(" Find bills ", "", "Add tasks")))
        assertEquals(listOf("Find bills", "Add tasks"), shown) // blank steps are dropped
    }

    @Test fun makePlanWantsTwoToFiveSteps() = runTest {
        listOf(steps("one"), steps("1", "2", "3", "4", "5", "6"), emptyMap(), mapOf("steps" to JsonPrimitive("a, b"))).forEach {
            val e = assertThrows(ToolError::class.java) { kotlinx.coroutines.runBlocking { plan.run(it) } }
            assertEquals("Give 2 to 5 steps", e.message)
        }
        assertEquals(null, shown)
    }

    // --- listTasks ---

    @Test fun listTasksShowsOnlyOpenTasks() = runTest {
        val repo = FakeTaskRepository(listOf(
            Task(1, "Pay rent", LocalDate.of(2026, 12, 28)),
            Task(2, "Old thing", null, done = true),
            Task(3, "Call mum", null),
        ))
        val tool = ListTasksTool(repo)
        assertFalse(tool.changesThings)
        assertEquals("List tasks", tool.describe(emptyMap()))
        val expected = buildJsonObject {
            putJsonArray("tasks") {
                addJsonObject { put("title", "Pay rent"); put("due", "2026-12-28") }
                addJsonObject { put("title", "Call mum"); put("due", JsonNull) }
            }
        }
        assertEquals(expected, tool.run(emptyMap()))
    }

    // --- remember ---

    @Test fun rememberIsAWriteToolThatKeepsShortFacts() = runTest {
        val memory = FakeMemory()
        val tool = RememberTool(memory)
        assertTrue(tool.changesThings) // the user approves every memory
        assertEquals("Remember: prefers reminders at 8 am", tool.describe(args("fact" to "prefers reminders at 8 am")))
        assertEquals(buildJsonObject { put("status", "saved") }, tool.run(args("fact" to " prefers reminders at 8 am ")))
        tool.run(args("fact" to "x".repeat(500)))
        assertEquals(listOf("prefers reminders at 8 am", "x".repeat(200)), memory.facts())
        assertThrows(ToolError::class.java) { kotlinx.coroutines.runBlocking { tool.run(emptyMap()) } }
    }

}

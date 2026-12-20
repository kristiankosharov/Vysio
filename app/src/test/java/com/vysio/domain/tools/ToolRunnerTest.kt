package com.vysio.domain.tools

import com.vysio.data.model.ToolCall
import com.vysio.data.model.ToolSpec
import com.vysio.testing.args
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ToolRunnerTest {

    private class Probe(override val name: String, override val changesThings: Boolean, val body: () -> JsonObject) : VysioTool {
        var runs = 0
        override val declaration = ToolSpec(name, "", emptyList())
        override fun describe(args: Map<String, JsonElement>) = "Do $name"
        override suspend fun run(args: Map<String, JsonElement>): JsonObject { runs++; return body() }
    }

    private val ok = buildJsonObject { put("status", "ok") }
    private fun err(text: String) = buildJsonObject { put("error", text) }
    private fun call(name: String) = ToolCall(name, args(), "id")

    private val read = Probe("read", false) { ok }
    private val write = Probe("write", true) { ok }
    private val asked = mutableListOf<Pair<String, String>>()
    private var allow = true
    private val runner = ToolRunner(listOf(read, write)) { tool, text -> asked += tool to text; allow }

    @Test fun aReadToolRunsWithoutAsking() = runTest {
        assertEquals(ok, runner.run(call("read")))
        assertTrue(asked.isEmpty())
    }

    @Test fun aWriteToolAsksFirst() = runTest {
        assertEquals(ok, runner.run(call("write")))
        assertEquals(listOf("write" to "Do write"), asked)

        allow = false
        assertEquals(err("The user said no. Don't try it again."), runner.run(call("write")))
        assertEquals(1, write.runs) // a no means it never ran
    }

    @Test fun anUnknownToolIsAnError() = runTest {
        assertEquals(err("There is no tool called deleteEverything"), runner.run(call("deleteEverything")))
    }

    @Test fun ourMessagesReachTheModelButCrashDetailsDoNot() = runTest {
        val picky = Probe("picky", false) { throw ToolError("when must be in the future") }
        val broken = Probe("broken", false) { throw IllegalStateException("db path /data/secret") }
        val r = ToolRunner(listOf(picky, broken)) { _, _ -> true }
        assertEquals(err("when must be in the future"), r.run(call("picky")))
        assertEquals(err("The tool failed. Tell the user."), r.run(call("broken")))
    }

    @Test fun cancellingIsNotSwallowed() {
        val r = ToolRunner(listOf(Probe("x", false) { throw CancellationException("left") })) { _, _ -> true }
        assertThrows(CancellationException::class.java) { runBlocking { r.run(call("x")) } }
    }

    @Test fun theGateWaitsForTheUser() = runTest {
        val gate = ApprovalGate()
        val r = ToolRunner(listOf(write)) { tool, text -> gate.ask(text, tool) }
        val result = async { r.run(call("write")) }
        testScheduler.runCurrent()
        val request = gate.pending.value!!
        assertEquals("Do write", request.text)
        assertEquals("write", request.tool)

        request.answer.complete(false)
        assertEquals(err(ToolRunner.DECLINED), result.await())
        assertNull(gate.pending.value) // the card goes away
    }
}

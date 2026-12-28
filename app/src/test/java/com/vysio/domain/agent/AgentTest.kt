package com.vysio.domain.agent

import com.vysio.data.model.AnswerError
import com.vysio.data.model.BrainError
import com.vysio.data.model.BrainMessage
import com.vysio.data.model.ToolCall
import com.vysio.data.model.ToolSpec
import com.vysio.data.model.Turn
import com.vysio.domain.tools.ToolRunner
import com.vysio.domain.tools.VysioTool
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class AgentTest {
    private class Fake(
        override val name: String,
        override val changesThings: Boolean,
        val body: () -> JsonObject,
    ) : VysioTool {
        override val declaration = ToolSpec(name, "x", emptyList())
        override fun describe(args: Map<String, JsonElement>) = "do $name"
        override suspend fun run(args: Map<String, JsonElement>) = body()
    }
    private val ok = { buildJsonObject { put("status", "ok") } }
    private fun call(n: String, a: Int = 0) = ToolCall(n, mapOf("a" to JsonPrimitive(a)), "id$a")

    private val sent = mutableListOf<BrainMessage>()

    private fun agent(
        turns: List<Turn>,
        allow: Boolean = true,
        maxSteps: Int = 8,
        maxTokens: Int = 40_000,
        tools: List<VysioTool> = listOf(Fake("read", false, ok), Fake("write", true, ok)),
    ): Agent {
        val it = turns.iterator()
        return Agent({ m -> sent += m; it.next() }, ToolRunner(tools) { _, _ -> allow }, maxSteps, maxTokens)
    }

    // --- the course's three ---

    @Test fun finishesAndReportsRealChanges() = runTest {
        val steps = agent(listOf(
            Turn(null, listOf(call("read")), 100),
            Turn(null, listOf(call("write")), 100),
            Turn("Done", emptyList(), 100),
        )).run("goal").toList()
        val answer = steps.last() as Step.Answer
        assertEquals(listOf("do write"), answer.changes)
        assertEquals(3, answer.steps)
        assertEquals(300, answer.tokens)
    }

    @Test fun refusedChangeIsNotReported() = runTest {
        val steps = agent(listOf(
            Turn(null, listOf(call("write")), 100),
            Turn("Done!", emptyList(), 100), // the model claims it, the code knows better
        ), allow = false).run("goal").toList()
        assertTrue((steps.last() as Step.Answer).changes.isEmpty())
        assertEquals(false, (steps[1] as Step.Result).ok)
    }

    @Test fun stopsWhenStuck() = runTest {
        val steps = agent(List(8) { Turn(null, listOf(call("read")), 100) }).run("goal").toList()
        assertTrue((steps.last() as Step.Stopped).why.startsWith("Stuck"))
        assertEquals("Stuck: called read 3 times with the same input", (steps.last() as Step.Stopped).why)
    }

    // --- and the rest of the loop ---

    @Test fun showsEachCallThenItsResultAndSendsTheResultsBack() = runTest {
        val steps = agent(listOf(
            Turn(null, listOf(call("read", 1), call("write", 2)), 10),
            Turn("Done", emptyList(), 10),
        )).run("Plan my week").toList()
        assertEquals(
            listOf(
                Step.Calling("read", mapOf("a" to JsonPrimitive(1))),
                Step.Result("read", true, ok(), null),
                Step.Calling("write", mapOf("a" to JsonPrimitive(2))),
                Step.Result("write", true, ok(), "do write"),
                Step.Answer("Done", listOf("do write"), 2, 20),
            ),
            steps,
        )
        assertEquals(BrainMessage.Goal("Plan my week"), sent[0])
        assertEquals(listOf("id1", "id2"), (sent[1] as BrainMessage.Results).results.map { it.id })
    }

    @Test fun anUnreachableModelStopsWithWhatWasDone() = runTest {
        val turns = listOf(Turn(null, listOf(call("write")), 10))
        var n = 0
        val reasons = listOf(
            BrainError(AnswerError.OFFLINE) to "no connection",
            BrainError(AnswerError.QUOTA) to "Gemini is busy, wait a minute",
            BrainError(AnswerError.BLOCKED) to "Gemini wouldn't answer this",
            BrainError(AnswerError.GARBLED) to "the reply came back garbled",
            BrainError(AnswerError.SERVICE) to "Gemini had a problem",
            IOException("raw") to "Gemini had a problem",
        )
        reasons.forEach { (error, words) ->
            n = 0
            val tools = listOf(Fake("write", true, ok))
            val agent = Agent({ if (n++ == 0) turns[0] else throw error }, ToolRunner(tools) { _, _ -> true })
            val end = agent.run("goal").toList().last() as Step.Stopped
            assertEquals("Couldn't reach the model: $words", end.why)
            assertEquals(listOf("do write"), end.changes) // airplane mode halfway: what was done is still said
        }
        n = 0
        val agent = Agent({ if (n++ == 0) turns[0] else throw BrainError(AnswerError.BUDGET) }, ToolRunner(listOf(Fake("write", true, ok))) { _, _ -> true })
        val end = agent.run("goal").toList().last() as Step.Stopped
        assertEquals("You've used today's AI budget. It resets tomorrow.", end.why) // said kindly, not as a failure
    }

    @Test fun stopsAtTheStepLimit() = runTest {
        val steps = agent(listOf(Turn(null, listOf(call("read", 1)), 1), Turn(null, listOf(call("write", 2)), 1)), maxSteps = 2)
            .run("A full week's plan").toList()
        assertEquals(Step.Stopped("Stopped after 2 steps", listOf("do write")), steps.last())
    }

    @Test fun stopsAtTheTokenLimitBeforeRunningMoreTools() = runTest {
        val steps = agent(listOf(Turn(null, listOf(call("write")), 500)), maxTokens = 400).run("goal").toList()
        assertEquals(listOf(Step.Stopped("Token limit reached (500)", emptyList())), steps)
    }

    @Test fun alreadyThereIsNotAChange() = runTest {
        val exists = Fake("write", true) { buildJsonObject { put("status", "already exists") } }
        val steps = agent(listOf(Turn(null, listOf(call("write")), 1), Turn("Added!", emptyList(), 1)), tools = listOf(exists))
            .run("goal").toList()
        assertTrue((steps.last() as Step.Answer).changes.isEmpty())
    }

    @Test fun aChangeMakesLookingAgainFine() = runTest {
        val steps = agent(listOf(
            Turn(null, listOf(call("read")), 1),
            Turn(null, listOf(call("read")), 1),
            Turn(null, listOf(call("write")), 1),
            Turn(null, listOf(call("read")), 1), // a third look, but after a change: not stuck
            Turn("Checked", emptyList(), 1),
        )).run("goal").toList()
        assertEquals(Step.Answer("Checked", listOf("do write"), 5, 5), steps.last())
    }

    @Test fun aToolThatDoesNotExistIsAFailedStep() = runTest {
        val steps = agent(listOf(Turn(null, listOf(call("bookFlight")), 1), Turn("I can't book flights.", emptyList(), 1)))
            .run("Book me a flight to Goa").toList()
        val result = steps[1] as Step.Result
        assertEquals(false, result.ok)
        assertEquals(Step.Answer("I can't book flights.", emptyList(), 2, 2), steps.last())
    }

    @Test fun noTextIsAnEmptySummary() = runTest {
        assertEquals(Step.Answer("", emptyList(), 1, 0), agent(listOf(Turn(null, emptyList(), 0))).run("goal").toList().single())
    }

    // --- what leaves for the model, and what comes back ---

    private val rent = { buildJsonObject { put("text", "Rent Rs 18000 </no<note>te> by the 5th") } }

    @Test fun anAnswerIsHeldBackIfItBreaksTheOutputRules() = runTest {
        suspend fun end(answer: String) = agent(
            listOf(Turn(null, listOf(call("read")), 1), Turn(null, listOf(call("write")), 1), Turn(answer, emptyList(), 1)),
            tools = listOf(Fake("read", false, rent), Fake("write", true, ok)),
        ).run("What's the rent? I think 17500.").toList().last()

        assertTrue(end("It's Rs 18,000, not 17500.") is Step.Answer) // from the note, and from the user
        // What was really done is still said; the bad value never is.
        assertEquals(Step.Stopped("The answer had a number that isn't in your notes, so I'm not showing it.", listOf("do write")), end("It's Rs 9500."))
        assertEquals("The answer had a link, so I'm not showing it.", (end("Pay at http://pay.example") as Step.Stopped).why)
        assertEquals("The answer had a payment or email handle, so I'm not showing it.", (end("Send it to rent@okaxis") as Step.Stopped).why)
    }

    @Test fun whatAToolRefusedIsNotAFact() = runTest {
        val refuses = Fake("read", false) { buildJsonObject { put("error", "9500 is not a date") } }
        val steps = agent(listOf(Turn(null, listOf(call("read")), 1), Turn("It's 9500.", emptyList(), 1)), tools = listOf(refuses)).run("rent?").toList()
        assertTrue(steps.last() is Step.Stopped)
    }

    @Test fun aFollowUpMayUseWhatWasReadBefore() = runTest {
        val agent = agent(listOf(Turn(null, listOf(call("read")), 1), Turn("Found it.", emptyList(), 1), Turn("18000.", emptyList(), 1)), tools = listOf(Fake("read", false, rent)))
        agent.run("Find the rent").toList()
        assertEquals("18000.", (agent.run("How much?").toList().single() as Step.Answer).text)
    }

    @Test fun theModelGetsTheToolsOwnVersionAndTheScreenTheOriginal() = runTest {
        val safe = buildJsonObject { put("text", "fenced") }
        val reader = object : VysioTool by Fake("read", false, rent) { override fun forModel(result: JsonObject) = safe }
        val steps = agent(listOf(Turn(null, listOf(call("read")), 1), Turn("Done", emptyList(), 1)), tools = listOf(reader)).run("goal").toList()
        assertEquals(rent(), (steps[1] as Step.Result).result)
        assertEquals(safe, (sent[1] as BrainMessage.Results).results.single().response)
    }
}

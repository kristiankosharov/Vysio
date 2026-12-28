package com.vysio.data.ai

import com.google.firebase.ai.type.BlockReason
import com.google.firebase.ai.type.FunctionCallPart
import com.google.firebase.ai.type.GenerateContentResponse
import com.vysio.data.model.AiCall
import com.vysio.data.model.AiLog
import com.vysio.data.model.AllLogs
import com.vysio.data.model.Feature
import com.vysio.data.model.OverBudget
import com.vysio.data.model.Outcome
import com.vysio.data.observe.RecentCalls
import com.vysio.testing.reply
import com.vysio.testing.testMeter
import com.vysio.testing.testToolkit
import com.vysio.testing.usage
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class AiToolkitTest {
    private val log = RecentCalls(100)
    private val meter = testMeter()
    private val toolkit = testToolkit(meter, log)

    @Test fun anAnswerIsOkTimedCostedAndMetered() = runTest {
        toolkit.call(Feature.ASK_NOTES) { reply("{}", usage(input = 1000, output = 100, cached = 400)) }
        val call = log.list().single()
        assertEquals(Outcome.OK, call.outcome)
        assertEquals(Feature.ASK_NOTES, call.feature)
        assertEquals(10L, call.ms)
        assertEquals(1000 to 400, call.inputTokens to call.cachedTokens)
        assertEquals(100, call.outputTokens)
        assertTrue(call.eur > 0)
        assertNull(call.error)
        assertEquals(call.eur, meter.snapshot.first().calls.single().cost.eur, 1e-12) // the same cost, once
    }

    @Test fun noTextIsEmptyButAToolCallIsOk() = runTest {
        toolkit.call(Feature.SNAP) { reply("  ") }
        val toolStep = mockk<GenerateContentResponse> {
            every { text } returns null
            every { promptFeedback } returns null
            every { usageMetadata } returns null
            every { functionCalls } returns listOf(mockk<FunctionCallPart>())
        }
        toolkit.call(Feature.AGENT) { toolStep }
        assertEquals(listOf(Outcome.EMPTY, Outcome.OK), log.list().map { it.outcome })
        assertEquals(0.0, log.list()[1].eur, 0.0) // no usage, no price
    }

    @Test fun aBlockedPromptIsBlocked() = runTest {
        val blocked = mockk<GenerateContentResponse> {
            every { text } returns null
            every { promptFeedback } returns mockk { every { blockReason } returns BlockReason.SAFETY }
            every { usageMetadata } returns null
            every { functionCalls } returns emptyList()
        }
        toolkit.call(Feature.ASK_NOTES) { blocked }
        assertEquals(Outcome.BLOCKED, log.list().single().outcome)
    }

    @Test fun overBudgetNeverCallsAndIsLogged() = runTest {
        var called = false
        val broke = testToolkit(testMeter(limitEur = 0.0), log)
        val result = runCatching { broke.call(Feature.AGENT) { called = true; reply("{}") } }
        assertTrue(result.exceptionOrNull() is OverBudget)
        assertFalse(called)
        assertEquals(Outcome.OVER_BUDGET, log.list().single().outcome)
        assertEquals("budget", log.list().single().error)
    }

    @Test fun anErrorIsLoggedByItsTypeNeverItsMessage() = runTest {
        val secret = "Dr. Mehta, my BP medicine"
        val result = runCatching { toolkit.call(Feature.ASK_NOTES) { throw IOException(secret) } }
        assertTrue(result.exceptionOrNull() is IOException) // thrown again, so the screen can say so
        val call = log.list().single()
        assertEquals(Outcome.ERROR, call.outcome)
        assertEquals("IOException", call.error)
        assertFalse(secret in call.toString())
        assertFalse(secret in call.line())
    }

    @Test fun everyLogHearsEveryCall() = runTest {
        val a = mutableListOf<AiCall>()
        val b = mutableListOf<AiCall>()
        val both = testToolkit(meter, AllLogs(AiLog { { a += it } }, AiLog { { b += it } }))
        both.call(Feature.JUDGE, "gemini-3.6-flash") { reply("{}") }
        assertEquals(a, b)
        assertEquals("gemini-3.6-flash", a.single().model)
    }

    @Test fun theLineIsNumbersAndLabels() {
        val line = AiCall(Feature.ASK_NOTES, ANSWER_MODEL, 812, Outcome.ERROR, 296, 64, 0, 0.000231, "IOException").line()
        assertEquals("ASK_NOTES gemini-3.5-flash-lite ERROR 812 ms, in 296 (cached 0) out 64, €0.000231, IOException", line)
    }
}

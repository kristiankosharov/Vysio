package com.vysio.data.cost

import com.google.firebase.ai.type.GenerateContentResponse
import com.google.firebase.ai.type.UsageMetadata
import com.vysio.data.ai.cost
import com.vysio.data.model.CallCost
import com.vysio.data.model.DaySpend
import com.vysio.data.model.Feature
import com.vysio.data.model.OverBudget
import com.vysio.data.model.Price
import com.vysio.testing.FakeSpendStore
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
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class CostMeterTest {
    private val table = mapOf("m" to Price(input = 1.0, cachedInput = 0.1, output = 10.0))

    private fun call(feature: Feature, eur: Double, input: Int = 0, cached: Int = 0) = CallCost(feature, "m", input, cached, 0, eur)

    @Test fun cachedInputIsCheaperAndOutputCostsMost() {
        // 1M fresh input = €1, 1M cached = €0.10, 1M output = €10.
        assertEquals(1.0, costOf(Feature.ASK_NOTES, "m", 1_000_000, 0, 0, table).eur, 1e-9)
        assertEquals(0.1, costOf(Feature.ASK_NOTES, "m", 1_000_000, 1_000_000, 0, table).eur, 1e-9)
        assertEquals(10.0, costOf(Feature.ASK_NOTES, "m", 0, 0, 1_000_000, table).eur, 1e-9)
        assertEquals(0.55, costOf(Feature.ASK_NOTES, "m", 1_000_000, 500_000, 0, table).eur, 1e-9)
    }

    @Test fun anUnknownModelAsksForItsPrice() {
        val e = assertThrows(IllegalStateException::class.java) { costOf(Feature.ASK_NOTES, "gemini-9", 1, 0, 0, table) }
        assertEquals("Add a price for gemini-9", e.message)
    }

    @Test fun pricesAreInEuros() {
        val p = prices.getValue("gemini-3.5-flash-lite")
        assertEquals(0.30 * EUR_PER_USD, p.input, 1e-12)
        assertEquals(2.50 * EUR_PER_USD, p.output, 1e-12)
    }

    @Test fun thinkingTokensAreBilledAsOutput() {
        val usage = mockk<UsageMetadata> {
            every { promptTokenCount } returns 1000
            every { cachedContentTokenCount } returns 400
            every { candidatesTokenCount } returns 50
            every { thoughtsTokenCount } returns 30
        }
        val cost = usage.cost(Feature.AGENT, "gemini-3.5-flash-lite")
        assertEquals(CallCost(Feature.AGENT, "gemini-3.5-flash-lite", 1000, 400, 80, cost.eur), cost)
        assertEquals(costOf(Feature.AGENT, "gemini-3.5-flash-lite", 1000, 400, 80).eur, cost.eur, 0.0)
    }

    @Test fun theBudgetStopsUserFeaturesOnlyAndResetsTomorrow() = runTest {
        var day = "2026-12-28"
        val meter = testMeter(limitEur = 0.02) { day }
        meter.check(Feature.ASK_NOTES) // nothing spent yet
        meter.record(call(Feature.EXAM, 1.0)) // the exam doesn't use up the user's day
        meter.check(Feature.ASK_NOTES)
        meter.record(call(Feature.ASK_NOTES, 0.015))
        meter.check(Feature.AGENT)
        meter.record(call(Feature.AGENT, 0.005))
        assertEquals(0.02, meter.spentToday(), 1e-9)

        listOf(Feature.ASK_NOTES, Feature.AGENT, Feature.SNAP).forEach { f ->
            val e = runCatching { meter.check(f) }.exceptionOrNull()
            assertTrue(e is OverBudget)
            assertEquals("You've used today's AI budget. It resets tomorrow.", e!!.message)
        }
        meter.check(Feature.EXAM) // debug screens are never stopped
        meter.check(Feature.JUDGE)

        day = "2026-12-29"
        assertEquals(0.0, meter.spentToday(), 0.0)
        meter.check(Feature.ASK_NOTES)
    }

    @Test fun overBudgetStopsBeforeTheCall() = runTest {
        val meter = testMeter(limitEur = 0.0)
        var called = false
        val stopped = runCatching { testToolkit(meter).call(Feature.ASK_NOTES) { called = true; mockk<GenerateContentResponse>() } }
        assertTrue(stopped.exceptionOrNull() is OverBudget)
        assertFalse(called) // the money was never spent
    }

    @Test fun aMeteredCallIsRecorded() = runTest {
        val meter = testMeter()
        val reply = reply("{}", usage(input = 2000))
        testToolkit(meter).call(Feature.SNAP) { reply }
        val calls = meter.snapshot.first().calls
        assertEquals(Feature.SNAP, calls.single().cost.feature)
        assertEquals(2000, calls.single().cost.input)
        assertTrue(meter.spentToday() > 0)
    }

    @Test fun byFeatureBiggestFirstAndTheCacheRate() = runTest {
        val meter = testMeter()
        meter.record(call(Feature.ASK_NOTES, 0.001, input = 1000))
        meter.record(call(Feature.AGENT, 0.004, input = 3000, cached = 2000))
        meter.record(call(Feature.ASK_NOTES, 0.001, input = 1000))
        meter.recordFree(Feature.ASK_NOTES)
        val s = meter.snapshot.first()
        assertEquals(listOf(Feature.AGENT, Feature.ASK_NOTES), s.calls.byFeature().map { it.first })
        assertEquals(0.002, s.calls.byFeature()[1].second, 1e-9)
        assertEquals(0.4, s.calls.cacheRate(), 1e-9) // 2,000 of 5,000 input tokens
        assertEquals(1, s.freeAnswers)
        assertEquals(0.0, emptyList<com.vysio.data.model.MeteredCall>().cacheRate(), 0.0)
    }

    @Test fun aRestartDoesNotGiveTheBudgetBack() = runTest {
        val disk = FakeSpendStore()
        val before = testMeter(limitEur = 0.02, store = disk)
        before.record(call(Feature.AGENT, 0.015))
        before.record(call(Feature.EXAM, 1.0)) // not the user's money: not kept
        assertEquals(DaySpend("2026-12-28", 0.015), disk.saved)

        var day = "2026-12-28"
        val after = testMeter(limitEur = 0.02, store = disk) { day }
        val shown = after.snapshot.first()
        assertEquals(0.015, shown.spentOn(shown.today), 1e-9) // the screens show it too
        after.check(Feature.AGENT)
        after.record(call(Feature.AGENT, 0.005))
        assertEquals(0.02, after.spentToday(), 1e-9) // counted once, not twice
        assertTrue(runCatching { after.check(Feature.SNAP) }.exceptionOrNull() is OverBudget)

        day = "2026-12-29"
        after.check(Feature.SNAP) // yesterday's spend doesn't count
    }
}

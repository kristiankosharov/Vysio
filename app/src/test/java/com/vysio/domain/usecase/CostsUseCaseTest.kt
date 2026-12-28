package com.vysio.domain.usecase

import com.vysio.data.model.CallCost
import com.vysio.data.model.Feature
import com.vysio.data.model.MeterSnapshot
import com.vysio.data.model.MeteredCall
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CostsUseCaseTest {
    private fun call(feature: Feature, eur: Double, day: String = "2026-12-28", at: Long = 0) =
        MeteredCall(day, at, CallCost(feature, "m", 1000, 250, 50, eur))

    @Test fun theReport() {
        val calls = listOf(
            call(Feature.ASK_NOTES, 0.001, day = "2026-12-27"),
            call(Feature.ASK_NOTES, 0.001),
            call(Feature.AGENT, 0.006),
            call(Feature.EXAM, 0.002),
        )
        val r = report(MeterSnapshot(calls, freeAnswers = 1, dailyLimitEur = 0.02, today = "2026-12-28"))
        assertEquals(0.007, r.spentToday, 1e-9) // yesterday and the exam don't count
        assertEquals(listOf(Feature.AGENT, Feature.ASK_NOTES, Feature.EXAM), r.features.map { it.feature })
        assertEquals(0.6, r.features.first().share, 1e-9)
        assertEquals(0.25, r.cacheRate, 1e-9)
        assertEquals(4, r.answers) // three paid notes answers and one free
        assertEquals(0.001, r.perAnswer!!, 1e-9)
        assertEquals(calls.reversed(), r.lastCalls)
    }

    @Test fun noAnswerYetHasNoPrice() {
        assertNull(report(MeterSnapshot(listOf(call(Feature.AGENT, 0.01)))).perAnswer)
    }

    @Test fun onlyTheLastTwentyCallsAreListed() {
        val calls = (1..25).map { call(Feature.ASK_NOTES, 0.001, at = it.toLong()) }
        val r = report(MeterSnapshot(calls))
        assertEquals(20, r.lastCalls.size)
        assertEquals(25L, r.lastCalls.first().at)
    }

    @Test fun aMonthForAThousandUsers() {
        assertEquals(1500.0, monthlyCost(users = 1000, questionsPerDay = 50, perAnswer = 0.001), 1e-9)
    }
}

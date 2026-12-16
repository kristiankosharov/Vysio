package com.vysio.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SeparationTest {

    private fun pair(score: Float, same: Boolean) = ScoredPair("a", "b", same, score)

    @Test fun aClearGapPutsTheLimitInTheMiddle() {
        val s = Separation.of(listOf(pair(0.9f, true), pair(0.7f, true), pair(0.5f, false), pair(0.2f, false)))
        assertEquals(0.7f, s.lowestSame!!, 1e-6f)
        assertEquals(0.5f, s.highestDifferent!!, 1e-6f)
        assertEquals(0.2f, s.gap!!, 1e-6f)
        assertEquals(0.6f, s.suggestedLimit!!, 1e-6f)
    }

    @Test fun overlapHasNoLimit() {
        val s = Separation.of(listOf(pair(0.4f, true), pair(0.6f, false)))
        assertEquals(-0.2f, s.gap!!, 1e-6f)
        assertNull(s.suggestedLimit)
    }

    @Test fun oneSideMissingHasNoGap() {
        val s = Separation.of(listOf(pair(0.4f, true)))
        assertEquals(0.4f, s.lowestSame!!, 1e-6f)
        assertNull(s.highestDifferent)
        assertNull(s.gap)
        assertNull(s.suggestedLimit)
        assertNull(Separation.of(emptyList()).gap)
    }

    @Test fun theTestPairsAreHalfSameHalfDifferent() {
        assertEquals(8, testPairs.size)
        assertEquals(4, testPairs.count { it.same })
    }
}

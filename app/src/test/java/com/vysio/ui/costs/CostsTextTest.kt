package com.vysio.ui.costs

import org.junit.Assert.assertEquals
import org.junit.Test

class CostsTextTest {
    @Test fun euros() {
        assertEquals("€1,234.50", euros(1234.5))
        assertEquals("€0.020", euros(0.02))
        assertEquals("€0.00041", euros(0.00041))
        assertEquals("€0.001", euros(0.001))
        assertEquals("€0", euros(0.0))
    }

    @Test fun lines() {
        assertEquals("38% of input came from the cache", cacheLine(0.38))
        assertEquals("1 answer for free", freeLine(1))
        assertEquals("7 answers for free", freeLine(7))
        assertEquals("1,240 in · 0 cached · 86 out", tokensLine(1240, 0, 86))
    }
}

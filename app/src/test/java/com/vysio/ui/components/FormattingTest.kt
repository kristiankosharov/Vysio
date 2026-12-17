package com.vysio.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

class FormattingTest {

    @Test fun wholeAmountsHaveNoDecimals() {
        assertEquals("42", formatAmount(42.0))
        assertEquals("42.5", formatAmount(42.5))
    }

    @Test fun datesRoundTripThroughDatePickerMillis() {
        val date = LocalDate.of(2026, 12, 18)
        assertEquals(1_797_552_000_000L, date.toUtcMillis()) // UTC midnight
        assertEquals(date, utcMillisToLocalDate(date.toUtcMillis()))
    }

    @Test fun prettyUsesTheMediumLocalizedFormat() {
        val default = Locale.getDefault()
        try {
            Locale.setDefault(Locale.US)
            assertEquals("Dec 18, 2026", LocalDate.of(2026, 12, 18).pretty())
        } finally {
            Locale.setDefault(default)
        }
    }

    @Test fun scoresHaveTwoDecimals() {
        assertEquals("0.83", formatScore(0.8251f))
        assertEquals("-0.10", formatScore(-0.1f))
    }

    @Test fun searchMatchLineRecallAndMilliseconds() {
        assertEquals("meaning 0.62 · 2 words", matchLine(0.6213f, 2))
        assertEquals("meaning 0.10 · 1 word", matchLine(0.1f, 1))
        assertEquals("80%", formatPercent(0.8f))
        assertEquals("3.4 ms", formatMs(3.44f))
        assertEquals("120 ms", formatMs(119.6f))
    }
}

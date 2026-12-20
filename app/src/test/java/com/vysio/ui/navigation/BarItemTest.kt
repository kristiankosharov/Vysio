package com.vysio.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BarItemTest {
    @Test fun fourTabsWithVysioInTheMiddleAndAddLast() {
        assertEquals(listOf(BarItem.NOTES, BarItem.TASKS, BarItem.VYSIO, BarItem.SEARCH, BarItem.ADD), BarItem.entries)
        assertEquals(BarItem.VYSIO, BarItem.center)
        assertEquals(Tab.entries, BarItem.entries.mapNotNull { it.tab })
        assertEquals(listOf("Notes", "Tasks", "Vysio", "Search", "Add note"), BarItem.entries.map { it.label })
    }

    @Test fun thePlusButtonSaysWhatATapDoes() {
        assertEquals("Add note", BarItem.addLabel(open = false))
        assertEquals("Close", BarItem.addLabel(open = true))
    }

    @Test fun theOverdueBadgeStaysSmall() {
        assertNull(BarItem.badge(0))
        assertEquals("3", BarItem.badge(3))
        assertEquals("9+", BarItem.badge(12))
    }
}

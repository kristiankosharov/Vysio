package com.vysio.ui.notes

import org.junit.Assert.assertEquals
import org.junit.Test

class NotesBottomBarTest {

    @Test fun askIsInTheMiddleBetweenSearchAndAddPhoto() {
        assertEquals(listOf(NotesBarItem.SEARCH, NotesBarItem.ASK, NotesBarItem.ADD), NotesBarItem.entries)
        assertEquals(NotesBarItem.ASK, NotesBarItem.center)
        assertEquals(listOf("Search", "Ask", "Add note"), NotesBarItem.entries.map { it.label })
    }

    @Test fun thePlusButtonSaysWhatATapDoes() {
        assertEquals("Add note", NotesBarItem.addLabel(open = false))
        assertEquals("Close", NotesBarItem.addLabel(open = true))
    }
}

package com.vysio.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TabStacksTest {
    @Test fun startsOnNotesWithEveryTabAtItsRoot() {
        val nav = TabStacks()
        assertEquals(Tab.NOTES, nav.tab)
        assertEquals("notes", nav.route)
        assertTrue(nav.atRoot)
        assertEquals(listOf("notes", "tasks", "vysio", "search"), Tab.entries.map { it.root })
    }

    @Test fun eachTabKeepsItsOwnStack() {
        val nav = TabStacks().open("note/3").select(Tab.VYSIO).open("note/7?rent")
        assertEquals("note/7?rent", nav.route)
        assertFalse(nav.atRoot)
        val notes = nav.select(Tab.NOTES)
        assertEquals("note/3", notes.route) // where it was left
        assertEquals("note/7?rent", notes.select(Tab.VYSIO).route)
    }

    @Test fun tappingTheOpenTabGoesToItsFirstScreen() {
        val nav = TabStacks().open("memory").open("note/1").select(Tab.NOTES)
        assertEquals("notes", nav.route)
        assertTrue(nav.atRoot)
    }

    @Test fun backGoesUpTheTabThenToNotesThenCloses() {
        val nav = TabStacks().select(Tab.SEARCH).open("note/2")
        val up = nav.back()!!
        assertEquals(Tab.SEARCH to "search", up.tab to up.route)
        val home = up.back()!!
        assertEquals(Tab.NOTES to "notes", home.tab to home.route)
        assertNull(home.back())
    }

    @Test fun savesAndRestoresEveryStack() {
        val nav = TabStacks().open("photo-lab").select(Tab.TASKS).select(Tab.VYSIO).open("note/9?Due%3A+22")
        val saved = nav.save()
        assertEquals("VYSIO\tvysio\tnote/9?Due%3A+22", saved.first())
        assertEquals(nav, TabStacks.restore(saved))
    }

    @Test fun somethingUnreadableStartsFresh() {
        assertEquals(TabStacks(), TabStacks.restore(emptyList()))
        assertEquals(TabStacks(), TabStacks.restore(listOf("NOPE\tx")))
        val partial = TabStacks.restore(listOf("TASKS"))
        assertEquals(Tab.TASKS to "tasks", partial.tab to partial.route)
        // A broken map still answers with the tab's root.
        assertEquals("search", TabStacks(Tab.SEARCH, emptyMap()).route)
    }
}

package com.vysio.ui.components

import androidx.compose.ui.graphics.Color
import com.vysio.data.model.NoteKind
import com.vysio.ui.theme.VysioColors
import org.junit.Assert.assertEquals
import org.junit.Test

class KindStyleTest {

    @Test fun everyKindHasItsOwnTwoColourGradient() {
        val accents = NoteKind.entries.map { it.accent() }
        accents.forEach { assertEquals(2, it.size) }
        assertEquals(NoteKind.entries.size, accents.toSet().size)
    }

    @Test fun onlyGoldGetsDarkText() {
        assertEquals(VysioColors.OnGold, NoteKind.HANDWRITTEN.onAccent())
        NoteKind.entries.filter { it != NoteKind.HANDWRITTEN }.forEach { assertEquals(Color.White, it.onAccent()) }
    }

    @Test fun labelsAreCapitalised() {
        assertEquals(listOf("Bill", "Invite", "Whiteboard", "Handwritten", "Other"), NoteKind.entries.map { it.label() })
    }
}

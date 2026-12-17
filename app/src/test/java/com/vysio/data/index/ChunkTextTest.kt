package com.vysio.data.index

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChunkTextTest {

    @Test fun aShortNoteStaysOnePiece() {
        assertEquals(listOf("Pay the power bill"), chunkText("  Pay the power bill \n"))
    }

    @Test fun blankTextHasNoPieces() {
        assertEquals(emptyList<String>(), chunkText("   "))
    }

    @Test fun cutsAtAParagraphFirst() {
        val first = "a".repeat(70)
        val text = "$first\n\n" + "b ".repeat(40)
        val pieces = chunkText(text, maxChars = 100, overlap = 10)
        assertEquals(first, pieces.first())
    }

    @Test fun cutsAtASentenceWhenThereIsNoLineBreak() {
        val text = "word ".repeat(12) + "end. " + "more ".repeat(30)
        val pieces = chunkText(text, maxChars = 100, overlap = 10)
        assertTrue(pieces.first(), pieces.first().endsWith("end."))
    }

    @Test fun piecesStayUnderTheLimitAndOverlapOnWholeWords() {
        val words = (1..300).map { "w$it" }
        val pieces = chunkText(words.joinToString(" "), maxChars = 120, overlap = 30)
        assertTrue(pieces.size > 1)
        pieces.forEach { assertTrue(it.length <= 120) }
        // Every piece is made of whole words, and the next one repeats the end of the last.
        pieces.forEach { piece -> piece.split(" ").forEach { assertTrue(it, it in words) } }
        pieces.zipWithNext { a, b -> assertTrue(a.split(" ").last() in b.split(" ")) }
        assertEquals("w300", pieces.last().split(" ").last())
    }

    @Test fun textWithNoSpacesStillEnds() {
        val pieces = chunkText("x".repeat(250), maxChars = 100, overlap = 20)
        assertEquals(listOf(100, 100, 50), pieces.map { it.length })
    }
}

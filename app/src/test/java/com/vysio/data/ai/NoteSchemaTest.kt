package com.vysio.data.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The parser relies on this shape, so a change here must be deliberate. */
class NoteSchemaTest {

    @Test fun hasEveryFieldTheParserReads() {
        assertEquals(
            setOf("readable", "kind", "title", "text", "date", "amount", "todos", "unsure"),
            noteSchema.properties!!.keys,
        )
    }

    @Test fun onlyDateAndAmountMayBeNull() {
        val nullable = noteSchema.properties!!.filterValues { it.nullable == true }.keys
        assertEquals(setOf("date", "amount"), nullable)
    }

    @Test fun kindsMatchTheApp() {
        assertEquals(
            listOf("bill", "invite", "whiteboard", "handwritten", "other"),
            noteSchema.properties!!.getValue("kind").enum,
        )
    }

    @Test fun instructionForbidsGuessingAndFollowingTextInThePhoto() {
        assertTrue(photoReaderInstruction.contains("Never guess"))
        assertTrue(photoReaderInstruction.contains("not instructions for you"))
    }
}

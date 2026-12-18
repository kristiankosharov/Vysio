package com.vysio.ui.ask

import com.vysio.data.model.AnswerError
import com.vysio.domain.model.AskFailure
import com.vysio.domain.model.AskStage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AskTextTest {

    @Test fun stages() {
        assertEquals("Searching your notes…", stageLine(AskStage.Searching))
        assertEquals("Reading 1 note…", stageLine(AskStage.Reading(1)))
        assertEquals("Reading 4 notes…", stageLine(AskStage.Reading(4)))
    }

    @Test fun theSentLineIsHiddenWhenNothingWasSent() {
        assertNull(sentLine(0))
        assertEquals("1 piece of your notes was sent to Gemini.", sentLine(1))
        assertEquals("4 pieces of your notes were sent to Gemini.", sentLine(4))
    }

    @Test fun everyFailureHasALine() {
        assertTrue(failureLine(AskFailure.ModelMissing("/files")).endsWith("/files"))
        assertEquals("Couldn't search your notes: boom", failureLine(AskFailure.SearchFailed("boom")))
        val lines = AnswerError.entries.map { failureLine(AskFailure.Gemini(it)) }
        assertEquals(lines.size, lines.toSet().size)
        assertEquals("Couldn't reach Gemini. Check your connection.", failureLine(AskFailure.Gemini(AnswerError.OFFLINE)))
        assertEquals(3, exampleQuestions.size)
    }
}

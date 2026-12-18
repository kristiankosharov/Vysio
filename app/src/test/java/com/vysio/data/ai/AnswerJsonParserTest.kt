package com.vysio.data.ai

import com.vysio.data.model.ModelCitation
import org.json.JSONException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AnswerJsonParserTest {

    @Test fun readsTheAnswerAndItsCitations() {
        val a = parseAnswer("""{"found":true,"answer":"Friday at 5.","citations":[{"source":2,"quote":"5 pm Friday"}]}""")
        assertTrue(a.found)
        assertEquals("Friday at 5.", a.answer)
        assertEquals(listOf(ModelCitation(2, "5 pm Friday")), a.citations)
    }

    @Test fun missingCitationsMeanNone() {
        val a = parseAnswer("""{"found":false,"answer":""}""")
        assertFalse(a.found)
        assertTrue(a.citations.isEmpty())
    }

    @Test(expected = JSONException::class) fun notJsonThrows() {
        parseAnswer("Sure! Your dentist is on Friday.")
    }

    @Test fun theInstructionListsEveryRule() {
        val all = notesAnswerInstruction()
        assertTrue(all.startsWith("You answer questions from the user's own notes."))
        notesAnswerRules.forEach { assertTrue(all.contains("- $it")) }
        val without = notesAnswerInstruction(notesAnswerRules.drop(1))
        assertFalse(without.contains(notesAnswerRules[0]))
    }
}

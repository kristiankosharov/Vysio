package com.vysio.domain.usecase

import com.vysio.data.model.ModelAnswer
import com.vysio.data.model.ModelCitation
import com.vysio.domain.model.Citation
import com.vysio.domain.model.NotesAnswer
import com.vysio.domain.model.Source
import com.vysio.testing.note
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class GroundingTest {

    private val bill = Source(1, note(1, "Power bill", "Amount due Rs. 1,840 by 18 Dec").copy(date = LocalDate.of(2026, 12, 18)), "Amount due Rs. 1,840 by 18 Dec")
    private val dentist = Source(2, note(2, "Dentist", "Dr. Mehta, 5 pm Friday"), "Dr. Mehta, 5 pm Friday")
    private val sources = listOf(bill, dentist)

    @Test fun plainDropsCaseAndPunctuation() {
        assertEquals("rs 1 840", "Rs. 1,840".plain())
        assertEquals("मम्मी की दवाई", "  मम्मी की दवाई! ".plain()) // marks stay: Devanagari still matches
    }

    @Test fun promptPutsSourcesFirstAndTheQuestionLast() {
        val prompt = buildPrompt("When is the dentist?", sources)
        assertTrue(prompt.startsWith("SOURCES\n[1] Power bill (2026-12-18)\nAmount due Rs. 1,840 by 18 Dec\n\n[2] Dentist (no date)\n"))
        assertTrue(prompt.endsWith("QUESTION\nWhen is the dentist?"))
    }

    @Test fun notFoundIsNotInNotes() {
        assertEquals(NotesAnswer.NotInNotes("Your notes don't answer this."), checkAnswer(ModelAnswer(false, "", emptyList()), sources))
    }

    @Test fun aQuoteMatchesLooselyButMustBeThere() {
        val reply = ModelAnswer(
            true, "You owe 1,840.",
            listOf(
                ModelCitation(1, "rs 1840"),          // digits run together: not the same words
                ModelCitation(1, "RS 1 840"),         // same words, other case and punctuation: kept
                ModelCitation(3, "Amount due"),       // no source 3
                ModelCitation(2, "Amount due"),       // the wrong source
                ModelCitation(1, "2026-12-18"),       // the date counts as part of the source
                ModelCitation(1, "  ...  "),          // nothing left after plain()
            ),
        )
        val answer = checkAnswer(reply, sources) as NotesAnswer.Grounded
        assertEquals("You owe 1,840.", answer.text)
        assertEquals(listOf(Citation(bill, "RS 1 840"), Citation(bill, "2026-12-18")), answer.citations)
    }

    @Test fun anAnswerWithNoRealQuoteIsRefused() {
        val reply = ModelAnswer(true, "Paris.", listOf(ModelCitation(1, "The capital of France is Paris")))
        assertEquals(NotesAnswer.NotInNotes("The answer had no source I could check."), checkAnswer(reply, sources))
    }

    @Test fun findQuoteGivesTheRangeInTheOriginalText() {
        val text = "Amount due: Rs. 1,840 — by 18 Dec."
        val range = findQuote(text, "rs 1 840")!!
        assertEquals("Rs. 1,840", text.substring(range))
        assertEquals("Amount", text.substring(findQuote(text, "AMOUNT")!!))
        assertNull(findQuote(text, "1,841"))
        assertNull(findQuote(text, "!!"))
        assertEquals("दवाई", "मम्मी की दवाई".let { it.substring(findQuote(it, "दवाई")!!) })
    }
}

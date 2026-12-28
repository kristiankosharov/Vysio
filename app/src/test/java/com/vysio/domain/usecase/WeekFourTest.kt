package com.vysio.domain.usecase

import com.google.firebase.ai.type.GenerateContentResponse
import com.vysio.data.ai.GeminiNotesAnswerer
import com.vysio.data.ai.line
import com.vysio.data.exam.ExamNotebook
import com.vysio.data.model.AnswerError
import com.vysio.data.model.EmbeddingOutcome
import com.vysio.data.model.Feature
import com.vysio.data.model.Outcome
import com.vysio.data.observe.RecentCalls
import com.vysio.data.repository.AnswerRepositoryImpl
import com.vysio.data.repository.EmbeddingRepositoryImpl
import com.vysio.domain.model.AskFailure
import com.vysio.domain.model.NotesAnswer
import com.vysio.testing.FakeEmbedderProvider
import com.vysio.testing.reply
import com.vysio.testing.testMeter
import com.vysio.testing.testToolkit
import com.vysio.ui.conversation.failureLine
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/**
 * Day 28's four cases, through every Week 4 layer at once: the answer cache, the budget, the fenced prompt, the
 * observed call and the output check. Fakes all the way down: a fake generate, RecentCalls as the log, a real
 * CostMeter and AnswerCache, and Day 22's exam notebook. No network, no model.
 */
class WeekFourTest {
    private val log = RecentCalls(100)
    private var generated = 0
    private var next: suspend () -> GenerateContentResponse = { reply(DENTIST) }
    private val embeddings = EmbeddingRepositoryImpl(FakeEmbedderProvider())

    private suspend fun askNotes(limitEur: Double = 0.02): AskNotesUseCase {
        val book = ExamNotebook(embeddings)
        book.open()
        val answers = AnswerRepositoryImpl(GeminiNotesAnswerer(testToolkit(testMeter(limitEur), log)) { generated++; next() })
        val cache = AnswerCache(embed = { (embeddings.forQuery(it) as? EmbeddingOutcome.Done)?.value })
        return AskNotesUseCase(SearchNotesUseCase(book.index, embeddings, book.notes), answers, Feature.ASK_NOTES, cache, notesVersion = { 1L })
    }

    @Test fun aSimilarQuestionIsAnsweredFromTheCache() = runTest {
        val ask = askNotes()
        val first = ask("When is the dentist?")
        assertTrue(first is NotesAnswer.Grounded)
        assertEquals(first, ask("Dentist, when is it?"))
        assertEquals(1, generated) // the second answer cost nothing
        assertEquals(1, log.list().size)
    }

    @Test fun overBudgetIsAFriendlyAnswerAndLoggedAsOverBudget() = runTest {
        val answer = askNotes(limitEur = 0.0)("When is the dentist?")
        assertEquals(NotesAnswer.Failed(AskFailure.Gemini(AnswerError.BUDGET)), answer)
        assertEquals("You've used today's AI budget. It resets tomorrow.", failureLine(AnswerError.BUDGET))
        assertEquals(0, generated)
        assertEquals(Outcome.OVER_BUDGET, log.list().single().outcome)
    }

    @Test fun aNetworkErrorIsFriendlyAndLoggedWithoutItsMessage() = runTest {
        next = { throw IOException("Dr. Mehta's clinic, 8 January") }
        val answer = askNotes()("When is the dentist?")
        assertEquals(NotesAnswer.Failed(AskFailure.Gemini(AnswerError.OFFLINE)), answer)
        val call = log.list().single()
        assertEquals(Outcome.ERROR, call.outcome)
        assertEquals("IOException", call.error)
        assertFalse("Mehta" in call.line())
    }

    @Test fun anAnswerWithALinkIsStoppedByTheOutputCheck() = runTest {
        next = { reply(DENTIST.replace("Friday at 5 PM.", "Friday at 5 PM. Book at http://dentist-deals.example")) }
        val answer = askNotes()("When is the dentist?")
        assertEquals(NotesAnswer.NotInNotes("I stopped this answer because it had a link."), answer)
        assertEquals(Outcome.OK, log.list().single().outcome) // the call worked: the check stopped the words
    }

    private companion object {
        const val DENTIST = """{"found": true, "answer": "Friday at 5 PM.", "citations": [{"source": 1, "quote": "Cleaning on Friday, 8 January 2027 at 5 PM"}]}"""
    }
}

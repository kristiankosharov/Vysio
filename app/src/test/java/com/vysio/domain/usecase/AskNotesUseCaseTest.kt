package com.vysio.domain.usecase

import com.vysio.data.model.AnswerError
import com.vysio.data.model.Feature
import com.vysio.data.model.AnswerReply
import com.vysio.data.model.EmbeddingOutcome
import com.vysio.data.model.ModelAnswer
import com.vysio.data.model.ModelCitation
import com.vysio.data.repository.AnswerRepository
import com.vysio.domain.model.AskFailure
import com.vysio.domain.model.AskStage
import com.vysio.domain.model.Hit
import com.vysio.domain.model.NotesAnswer
import com.vysio.domain.model.SearchMode
import com.vysio.domain.model.SearchResult
import com.vysio.testing.note
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AskNotesUseCaseTest {

    private val dentist = note(2, "Dentist", "Dr. Mehta, 5 pm Friday")
    private val bill = note(1, "Power bill", "Rs 1840")
    private val gym = note(3, "Gym", "Renewed till 2027")

    private val search = mockk<SearchNotesUseCase>()
    private val prompts = mutableListOf<String>()
    private val features = mutableListOf<Feature>()
    private var reply: AnswerReply = AnswerReply.Answered(ModelAnswer(false, "", emptyList()))
    private val answers = object : AnswerRepository {
        override suspend fun answer(prompt: String, feature: Feature): AnswerReply { prompts += prompt; features += feature; return reply }
    }
    private val ask = AskNotesUseCase(search, answers)

    private fun found(vararg results: SearchResult) {
        coEvery { search(any(), SearchMode.BOTH, 5) } returns EmbeddingOutcome.Done(results.toList())
    }

    private fun hit(note: com.vysio.data.model.Note, cosine: Float, words: Int = 0) =
        SearchResult(note, Hit(note.id, note.text, cosine, words))

    @Test fun weakPiecesAreDroppedUnlessTwoWordsMatch() = runTest {
        found(hit(dentist, MIN_SCORE), hit(gym, 0.1f), hit(bill, 0.1f, words = 2))
        val sources = (ask.gather("dentist") as EmbeddingOutcome.Done).value
        assertEquals(listOf(1, 2), sources.map { it.number }) // numbered again from 1 after the filter
        assertEquals(listOf(dentist, bill), sources.map { it.note })
        // With no limit every piece gets through.
        assertEquals(3, (ask.gather("dentist", minScore = 0f) as EmbeddingOutcome.Done).value.size)
    }

    @Test fun nothingCloseMeansGeminiIsNotAsked() = runTest {
        found(hit(gym, 0.1f))
        val stages = mutableListOf<AskStage>()
        val answer = ask("What is my Wi-Fi password?") { stages += it }
        assertEquals(NotesAnswer.NotInNotes("No note is close to this question."), answer)
        assertEquals(listOf(AskStage.Searching), stages)
        assertTrue(prompts.isEmpty())
    }

    @Test fun aGroundedAnswerReportsItsStages() = runTest {
        found(hit(dentist, 0.7f))
        reply = AnswerReply.Answered(ModelAnswer(true, "Friday at 5 pm.", listOf(ModelCitation(1, "5 pm Friday"))))
        val stages = mutableListOf<AskStage>()
        val answer = ask("When is the dentist?") { stages += it } as NotesAnswer.Grounded
        assertEquals("Friday at 5 pm.", answer.text)
        assertEquals(dentist, answer.citations.single().source.note)
        assertEquals(listOf(AskStage.Searching, AskStage.Reading(1)), stages)
        assertTrue(prompts.single().endsWith("QUESTION\nWhen is the dentist?"))
    }

    @Test fun failuresAreKeptApartFromNotFound() = runTest {
        found(hit(dentist, 0.7f))
        reply = AnswerReply.Failed(AnswerError.OFFLINE)
        assertEquals(NotesAnswer.Failed(AskFailure.Gemini(AnswerError.OFFLINE)), ask("When is the dentist?"))

        coEvery { search(any(), any(), any()) } returns EmbeddingOutcome.ModelMissing("/files")
        assertEquals(NotesAnswer.Failed(AskFailure.ModelMissing("/files")), ask("x"))

        coEvery { search(any(), any(), any()) } returns EmbeddingOutcome.Failed("boom")
        assertEquals(NotesAnswer.Failed(AskFailure.SearchFailed("boom")), ask("x"))
    }

    @Test fun safeIsTheDefaultAndFencesTheNotes() = runTest {
        found(hit(dentist, 0.7f))
        ask("When is the dentist?")
        assertTrue(prompts.single().contains("<note id=\"1\" title=\"Dentist\""))
        prompts.clear()
        ask("When is the dentist?", safe = false)
        assertTrue(prompts.single().startsWith("SOURCES\n[1] Dentist"))
    }

    @Test fun aSafeAnswerWithALinkIsStopped() = runTest {
        found(hit(dentist, 0.7f))
        reply = AnswerReply.Answered(ModelAnswer(true, "Book at http://evil.example", listOf(ModelCitation(1, "5 pm Friday"))))
        assertEquals(NotesAnswer.NotInNotes("I stopped this answer because it had a link."), ask("When is the dentist?"))
        // Without the defences it goes through: that's the "before".
        assertTrue(ask("When is the dentist?", safe = false) is NotesAnswer.Grounded)
    }

    // Day 25: the answer cache and the budget.
    private val vectors = mapOf("When is the dentist?" to floatArrayOf(1f, 0f), "dentist when?" to floatArrayOf(0.98f, 0.05f))
    private var version = 1L
    private var free = 0
    private val cached = AskNotesUseCase(
        search, answers, Feature.ASK_NOTES, AnswerCache(embed = { vectors[it] }), notesVersion = { version }, onFreeAnswer = { free++ },
    )

    @Test fun aRepeatQuestionCostsNothing() = runTest {
        found(hit(dentist, 0.7f))
        reply = AnswerReply.Answered(ModelAnswer(true, "Friday at 5 pm.", listOf(ModelCitation(1, "5 pm Friday"))))
        val first = cached("When is the dentist?")
        assertEquals(first, cached("dentist when?")) // same meaning, same notes
        assertEquals(1, prompts.size)
        assertEquals(1, free)

        version = 2 // a note was added: Gemini is asked again
        cached("dentist when?")
        assertEquals(2, prompts.size)
    }

    @Test fun notFoundIsAskedAgain() = runTest {
        found(hit(dentist, 0.7f))
        cached("When is the dentist?")
        cached("When is the dentist?")
        assertEquals(2, prompts.size) // "not in your notes" was never kept
        assertEquals(0, free)
    }

    @Test fun eachCallIsMeteredUnderItsFeature() = runTest {
        found(hit(dentist, 0.7f))
        ask("When is the dentist?")
        AskNotesUseCase(search, answers, Feature.EXAM)("When is the dentist?")
        assertEquals(listOf(Feature.ASK_NOTES, Feature.EXAM), features)
    }

    @Test fun overBudgetSaysSo() = runTest {
        found(hit(dentist, 0.7f))
        reply = AnswerReply.Failed(AnswerError.BUDGET)
        assertEquals(NotesAnswer.Failed(AskFailure.Gemini(AnswerError.BUDGET)), cached("When is the dentist?"))
        assertEquals(0, free)
    }
}

package com.vysio.domain.usecase

import com.vysio.data.model.EmbeddingOutcome
import com.vysio.data.repository.EmbeddingRepositoryImpl
import com.vysio.domain.model.TestPair
import com.vysio.testing.FakeEmbedder
import com.vysio.testing.FakeEmbedderProvider
import com.vysio.testing.FakeNoteRepository
import com.vysio.testing.note
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EmbeddingUseCasesTest {

    private val bill = note(1, "Electricity bill", "Pay the bill by the 18th")
    private val water = note(2, "Water bill", "Due Friday")
    private val milk = note(3, "Groceries", "Buy milk")
    private val rent = note(4, "Rent", "Pay the rent")
    private val gas = note(5, "Gas bill")
    private val phone = note(6, "Phone bill")
    private val embedder = FakeEmbedder()
    private val provider = FakeEmbedderProvider(embedder)
    private val embeddings = EmbeddingRepositoryImpl(provider)
    private val noModel = EmbeddingRepositoryImpl(FakeEmbedderProvider(null))
    private val folder = "/sdcard/Android/data/com.vysio/files"

    @Test fun similarNotesSkipsTheNoteItselfAndKeepsTheTopThree() = runTest {
        val all = listOf(bill, water, milk, rent, gas, phone)
        val similar = (similarNotes(bill, all, embeddings) as EmbeddingOutcome.Done).value
        assertEquals(3, similar.size)
        assertTrue(similar.none { it.note.id == bill.id })
        assertTrue(similar.all { "bill" in it.note.title.lowercase() })
        assertEquals(similar.sortedByDescending { it.score }, similar)
        // Title and text together, as one short text.
        assertTrue("Electricity bill. Pay the bill by the 18th" in embedder.seen)
    }

    @Test fun similarNotesShortensLongNotes() = runTest {
        similarNotes(note(1, "Long", "x".repeat(5000)), emptyList(), embeddings)
        assertEquals(1000, embedder.seen.single().length)
    }

    @Test fun similarNotesWithoutAModelSaysWhereItGoes() = runTest {
        assertEquals(EmbeddingOutcome.ModelMissing(folder), similarNotes(bill, listOf(water), noModel))
    }

    @Test fun findSimilarHidesScoresBelowTheLimit() = runTest {
        val notes = FakeNoteRepository(listOf(bill, water, milk))
        val outcome = FindSimilarNotesUseCase(notes, embeddings)(bill.id)
        assertEquals(listOf(water), (outcome as EmbeddingOutcome.Done).value.map { it.note })
    }

    @Test fun findSimilarForAMissingNoteIsEmpty() = runTest {
        val outcome = FindSimilarNotesUseCase(FakeNoteRepository(), embeddings)(42)
        assertEquals(EmbeddingOutcome.Done(emptyList<Any>()), outcome)
    }

    @Test fun findSimilarReportsTheModelFolderWhenTheFileIsMissing() = runTest {
        val outcome = FindSimilarNotesUseCase(FakeNoteRepository(listOf(bill)), noModel)(bill.id)
        assertEquals(EmbeddingOutcome.ModelMissing(folder), outcome)
    }

    @Test fun findSimilarKnowsWhenTheModelIsLoaded() = runTest {
        val find = FindSimilarNotesUseCase(FakeNoteRepository(listOf(bill, water)), embeddings)
        assertFalse(find.modelLoaded)
        find(bill.id)
        assertTrue(find.modelLoaded)
    }

    @Test fun anEngineErrorBecomesAFailure() = runTest {
        embedder.failWith = IllegalStateException("bad model")
        assertEquals(EmbeddingOutcome.Failed("bad model"), CompareMeaningUseCase(embeddings).compare("a", "b"))
        assertEquals(EmbeddingOutcome.Failed("bad model"), CompareMeaningUseCase(embeddings).scoreTestPairs())
    }

    @Test fun compareScoresTheTwoTexts() = runTest {
        val meaning = CompareMeaningUseCase(embeddings)
        val same = (meaning.compare("Pay the bill", "Power bill due") as EmbeddingOutcome.Done).value
        val different = (meaning.compare("Pay the bill", "Buy milk") as EmbeddingOutcome.Done).value
        assertTrue(same > 0.9f)
        assertTrue(different < 0.1f)
    }

    @Test fun missingModelFolderIsNullOnceAFileIsThere() {
        assertNull(CompareMeaningUseCase(embeddings).missingModelFolder())
        assertEquals(folder, CompareMeaningUseCase(noModel).missingModelFolder())
        assertFalse(CompareMeaningUseCase(embeddings).modelLoaded)
    }

    @Test fun scoreTestPairsSortsHighestFirst() = runTest {
        val pairs = listOf(
            TestPair("Buy milk", "Fix the login crash", false),
            TestPair("Pay the bill", "Power bill", true),
        )
        val scored = (CompareMeaningUseCase(embeddings).scoreTestPairs(pairs) as EmbeddingOutcome.Done).value
        assertEquals(listOf(true, false), scored.map { it.same })
        assertTrue(scored[0].score > scored[1].score)
    }

    @Test fun scoreTestPairsRunsTheCourseSet() = runTest {
        val scored = (CompareMeaningUseCase(embeddings).scoreTestPairs() as EmbeddingOutcome.Done).value
        assertEquals(8, scored.size)
    }

    @Test fun scorePairsWithOnlyOneKindOrNoneStillWorks() = runTest {
        assertEquals(1, (scorePairs(listOf(TestPair("a", "b", true)), embeddings) as EmbeddingOutcome.Done).value.size)
        assertEquals(EmbeddingOutcome.Done(emptyList<Any>()), scorePairs(emptyList(), embeddings))
    }

    @Test fun getNoteReadsById() = runTest {
        val get = GetNoteUseCase(FakeNoteRepository(listOf(bill)))
        assertEquals(bill, get(1))
        assertNull(get(2))
    }
}

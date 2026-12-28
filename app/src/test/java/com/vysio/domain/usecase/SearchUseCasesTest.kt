package com.vysio.domain.usecase

import com.vysio.data.model.EmbeddingOutcome
import com.vysio.data.model.Probe
import com.vysio.data.repository.EmbeddingRepositoryImpl
import com.vysio.data.repository.NoteIndexRepository
import com.vysio.data.repository.NoteIndexRepositoryImpl
import com.vysio.domain.model.SearchMode
import com.vysio.testing.FakeChunkDao
import com.vysio.testing.FakeEmbedder
import com.vysio.testing.FakeEmbedderProvider
import com.vysio.testing.FakeIndexScheduler
import com.vysio.testing.FakeNoteRepository
import com.vysio.testing.FakeProbeRepository
import com.vysio.testing.note
import kotlin.coroutines.ContinuationInterceptor
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchUseCasesTest {

    private val notes = FakeNoteRepository(
        listOf(
            note(1, "Power bill", "Electricity, due Friday"),
            note(2, "Groceries", "Milk and eggs"),
            note(3, "Dentist", "Friday at 5"),
        )
    )
    private val embedder = FakeEmbedder()
    private val provider = FakeEmbedderProvider(embedder)
    private val embeddings = EmbeddingRepositoryImpl(provider)
    private val index = NoteIndexRepositoryImpl(notes, FakeChunkDao(), embeddings)
    private val search = SearchNotesUseCase(index, embeddings, notes)

    @Test fun meaningFindsTheNoteWithoutSharedWords() = runTest {
        index.catchUp()
        // "bill" is a topic of the fake model; no word of the question is in the note.
        val found = (search("unpaid bills?", SearchMode.MEANING) as EmbeddingOutcome.Done).value
        assertEquals(1L, found.first().note.id)
        assertEquals("Power bill", found.first().note.title)
    }

    @Test fun wordsNeedsAWordAndNoQueryVector() = runTest {
        index.catchUp()
        embedder.seen.clear()
        val found = (search("friday", SearchMode.WORDS) as EmbeddingOutcome.Done).value
        assertEquals(setOf(1L, 3L), found.map { it.note.id }.toSet())
        assertTrue(embedder.seen.isEmpty())
    }

    @Test fun bothPutsANoteThatWinsTwiceFirst() = runTest {
        index.catchUp()
        val found = (search("dentist friday", SearchMode.BOTH) as EmbeddingOutcome.Done).value
        assertEquals(3L, found.first().note.id)
    }

    @Test fun aHitWhoseNoteIsGoneIsSkipped() = runTest {
        index.catchUp()
        notes.saved.value = notes.saved.value.filterNot { it.id == 3L }
        val found = (search("dentist", SearchMode.WORDS) as EmbeddingOutcome.Done).value
        assertTrue(found.isEmpty())
    }

    @Test fun noModelAndFailuresPassThrough() = runTest {
        embedder.failWith = IllegalStateException("bad")
        assertEquals(EmbeddingOutcome.Failed("bad"), search("bill", SearchMode.MEANING))
        provider.embedder = null
        assertTrue(search("bill", SearchMode.WORDS) is EmbeddingOutcome.ModelMissing)
    }

    @Test fun theTestReportsRecallTimeAndWhatFailed() = runTest {
        index.catchUp()
        val probes = FakeProbeRepository(
            listOf(
                Probe(1, "what do I owe for electricity", noteId = 1), // a shared word
                Probe(2, "rent and bills", noteId = 1),               // meaning only
                Probe(3, "dentist", noteId = 3),                        // both
            )
        )
        var clock = 0L
        val run = RunSearchTestUseCase(search, probes, notes) { clock.also { clock += 3_000_000 } }
        val report = (run() as EmbeddingOutcome.Done).value

        assertEquals(SearchMode.entries, report.modes.map { it.mode })
        val words = report.modes.first { it.mode == SearchMode.WORDS }
        assertEquals(2f / 3, words.recallAt5, 1e-6f)
        assertEquals(1f, report.modes.first { it.mode == SearchMode.BOTH }.recallAt5, 1e-6f)
        assertEquals(1f, words.msPerSearch, 1e-6f) // 3 ms over 3 questions

        val failed = report.failed.single()
        assertEquals("rent and bills", failed.probe.question)
        assertEquals("Power bill", failed.expectedTitle)
        assertFalse(failed.found.getValue(SearchMode.WORDS))
        assertEquals(emptyList<String>(), failed.top.getValue(SearchMode.WORDS))
    }

    @Test fun noQuestionsNoReportAndNoModelSaysSo() = runTest {
        val empty = RunSearchTestUseCase(search, FakeProbeRepository(), notes)
        assertTrue((empty() as EmbeddingOutcome.Done).value.modes.isEmpty())

        provider.embedder = null
        val run = RunSearchTestUseCase(search, FakeProbeRepository(listOf(Probe(1, "q", 1))), notes)
        assertTrue(run() is EmbeddingOutcome.ModelMissing)
        embedder.failWith = IllegalStateException("bad")
        provider.embedder = embedder
        assertEquals(EmbeddingOutcome.Failed("bad"), run())
    }

    @Test fun probesAndIndexing() = runTest {
        val repo = FakeProbeRepository()
        val manage = ManageProbesUseCase(repo)
        manage.add("  ", 1)
        manage.add("Dentist?", 3)
        assertEquals(listOf("Dentist?"), manage.observe().first().map { it.question })
        manage.delete(1)
        assertTrue(repo.getAll().isEmpty())

        val scheduler = FakeIndexScheduler()
        val indexNotes = IndexNotesUseCase(scheduler)
        indexNotes.soon()
        assertEquals(1, scheduler.requests)
        assertFalse(indexNotes.running().first())
    }

    @Test fun scoringRunsOnTheComputeDispatcher() = runTest {
        index.catchUp()
        var used = 0
        val compute = object : CoroutineDispatcher() {
            override fun dispatch(context: CoroutineContext, block: Runnable) { used++; block.run() }
        }
        var readOn: Any? = null
        val watched = object : NoteIndexRepository by index {
            override suspend fun chunks() = index.chunks().also { readOn = currentCoroutineContext()[ContinuationInterceptor] }
        }
        SearchNotesUseCase(watched, embeddings, notes, compute)("dentist", SearchMode.BOTH)
        assertTrue(used > 0)
        assertEquals(compute, readOn)
    }
}

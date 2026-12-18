package com.vysio.ui.search

import androidx.appstate.transform.testing.TransformTestScope
import androidx.appstate.transform.testing.transformTest
import com.vysio.data.repository.EmbeddingRepositoryImpl
import com.vysio.data.repository.NoteIndexRepositoryImpl
import com.vysio.domain.model.SearchMode
import com.vysio.domain.usecase.IndexNotesUseCase
import com.vysio.domain.usecase.SearchNotesUseCase
import com.vysio.testing.FakeChunkDao
import com.vysio.testing.FakeEmbedder
import com.vysio.testing.FakeEmbedderProvider
import com.vysio.testing.FakeIndexScheduler
import com.vysio.testing.FakeNoteRepository
import com.vysio.testing.note
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SearchViewModelTest {

    private val notes = FakeNoteRepository(listOf(note(1, "Power bill", "Due Friday"), note(2, "Groceries", "Milk and eggs")))
    private val embedder = FakeEmbedder()
    private val provider = FakeEmbedderProvider(embedder)
    private val embeddings = EmbeddingRepositoryImpl(provider)
    private val index = NoteIndexRepositoryImpl(notes, FakeChunkDao(), embeddings)
    private val scheduler = FakeIndexScheduler()

    @Before fun indexTheNotes() = runBlocking { index.catchUp(); embedder.seen.clear() }

    private fun TransformTestScope.newViewModel() = SearchViewModel(
        SearchNotesUseCase(index, embeddings, notes),
        IndexNotesUseCase(scheduler),
        stateDispatcher = testDispatcher,
        scope = backgroundScope,
    )

    /** transformTest's advanceUntilIdle doesn't move the virtual clock, so let the 300 ms pass first. */
    private fun TransformTestScope.settle() {
        testCoroutineScheduler.advanceTimeBy(SEARCH_DELAY_MS)
        testCoroutineScheduler.runCurrent()
        advanceUntilIdle()
        advance()
    }

    @Test fun opensWithBothAndAsksForIndexing() = transformTest {
        val vm = newViewModel()
        settle()
        assertEquals(SearchMode.BOTH, vm.state.value.mode)
        assertEquals(1, scheduler.requests)
        assertFalse(vm.state.value.searched)
    }

    @Test fun waits300msAfterTheLastKeyThenSearchesOnce() = transformTest {
        val vm = newViewModel()
        vm.onQueryChange("pow")
        testCoroutineScheduler.advanceTimeBy(200)
        vm.onQueryChange("power")
        testCoroutineScheduler.advanceTimeBy(299)
        testCoroutineScheduler.runCurrent()
        assertTrue(embedder.seen.isEmpty()) // still waiting
        settle()
        assertEquals(listOf("power"), embedder.seen) // the first query was cancelled before it ran
        val state = vm.state.value
        assertEquals("Power bill", state.results.first().note.title)
        assertTrue(state.searched)
        assertFalse(state.searching)
    }

    @Test fun aNewSearchCancelsTheOneInFlight() = transformTest {
        val vm = newViewModel()
        embedder.gate = CompletableDeferred()
        vm.onQueryChange("milk")
        settle()
        assertTrue(vm.state.value.searching)
        vm.onQueryChange("bill")
        embedder.gate!!.complete(Unit)
        settle()
        assertEquals("Power bill", vm.state.value.results.first().note.title)
        assertEquals("bill", vm.state.value.query)
    }

    @Test fun aModeChangeSearchesAtOnce() = transformTest {
        val vm = newViewModel()
        vm.onQueryChange("eggs")
        settle()
        vm.onModeChange(SearchMode.WORDS)
        vm.onModeChange(SearchMode.WORDS) // same mode: nothing new
        testCoroutineScheduler.runCurrent()
        settle()
        assertEquals(SearchMode.WORDS, vm.state.value.mode)
        assertEquals(listOf(2L), vm.state.value.results.map { it.note.id })
    }

    @Test fun nothingFoundIsAnEmptySearchedList() = transformTest {
        val vm = newViewModel()
        vm.onModeChange(SearchMode.WORDS)
        vm.onQueryChange("passport")
        settle()
        assertTrue(vm.state.value.searched)
        assertTrue(vm.state.value.results.isEmpty())
    }

    @Test fun clearingTheFieldClearsTheResults() = transformTest {
        val vm = newViewModel()
        vm.onQueryChange("bill")
        settle()
        vm.onQueryChange("  ")
        settle()
        assertTrue(vm.state.value.results.isEmpty())
        assertFalse(vm.state.value.searched)
        assertFalse(vm.state.value.searching)
    }

    @Test fun showsIndexingAndAsksAgainWhenItEnds() = transformTest {
        val vm = newViewModel()
        vm.onQueryChange("bill")
        settle()
        scheduler.running.value = true
        settle()
        assertTrue(vm.state.value.indexing)
        embedder.seen.clear()
        scheduler.running.value = false
        settle()
        assertFalse(vm.state.value.indexing)
        assertEquals(listOf("bill"), embedder.seen) // searched again with the new pieces
    }

    @Test fun aMissingModelShowsTheFolderUntilItIsPushed() = transformTest {
        provider.embedder = null
        val vm = newViewModel()
        vm.onQueryChange("bill")
        settle()
        assertEquals(provider.modelFolder, vm.state.value.missingModelFolder)

        provider.embedder = embedder
        vm.recheckModel()
        settle()
        assertNull(vm.state.value.missingModelFolder)
        assertEquals(2, scheduler.requests)
        assertEquals("Power bill", vm.state.value.results.first().note.title)
    }

    @Test fun anErrorIsShown() = transformTest {
        val vm = newViewModel()
        embedder.failWith = IllegalStateException("bad model")
        vm.onQueryChange("bill")
        settle()
        assertEquals("bad model", vm.state.value.error)
        assertTrue(vm.state.value.results.isEmpty())
    }

    @Test fun prefilledWordsAreSearchedAtOnceAndOnlyOnce() = transformTest {
        val vm = newViewModel()
        vm.prefill("") // nothing to search
        vm.prefill("bill")
        advanceUntilIdle(); advance() // no 300 ms wait
        assertEquals("bill", vm.state.value.query)
        assertEquals("Power bill", vm.state.value.results.first().note.title)
        vm.onQueryChange("")
        vm.prefill("bill") // e.g. after a rotation: the user's own change wins
        settle()
        assertEquals("", vm.state.value.query)
    }
}

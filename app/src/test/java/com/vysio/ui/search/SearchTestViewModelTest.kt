package com.vysio.ui.search

import androidx.appstate.transform.testing.TransformTestScope
import androidx.appstate.transform.testing.transformTest
import com.vysio.data.repository.EmbeddingRepositoryImpl
import com.vysio.data.repository.NoteIndexRepositoryImpl
import com.vysio.domain.usecase.ManageProbesUseCase
import com.vysio.domain.usecase.ObserveNotesUseCase
import com.vysio.domain.usecase.RunSearchTestUseCase
import com.vysio.domain.usecase.SearchNotesUseCase
import com.vysio.testing.FakeChunkDao
import com.vysio.testing.FakeEmbedder
import com.vysio.testing.FakeEmbedderProvider
import com.vysio.testing.FakeNoteRepository
import com.vysio.testing.FakeProbeRepository
import com.vysio.testing.note
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SearchTestViewModelTest {

    private val notes = FakeNoteRepository(listOf(note(1, "Power bill", "Due Friday"), note(2, "Groceries", "Milk")))
    private val embedder = FakeEmbedder()
    private val provider = FakeEmbedderProvider(embedder)
    private val embeddings = EmbeddingRepositoryImpl(provider)
    private val index = NoteIndexRepositoryImpl(notes, FakeChunkDao(), embeddings)
    private val probes = FakeProbeRepository()

    @Before fun indexTheNotes() = runBlocking { index.catchUp(); Unit }

    private fun TransformTestScope.newViewModel() = SearchTestViewModel(
        ManageProbesUseCase(probes),
        RunSearchTestUseCase(SearchNotesUseCase(index, embeddings, notes), probes, notes),
        ObserveNotesUseCase(notes),
        stateDispatcher = testDispatcher,
        scope = backgroundScope,
    )

    private fun TransformTestScope.settle() {
        advanceUntilIdle()
        advance()
    }

    @Test fun addedQuestionsShowTheirNoteAndCanBeDeleted() = transformTest {
        val vm = newViewModel()
        vm.add("What do I owe?", 1)
        vm.add("Lost note", 99)
        settle()
        val rows = vm.state.value.probes
        assertEquals(listOf("Power bill", "?"), rows.map { it.noteTitle })
        assertEquals(2, vm.state.value.notes.size)

        vm.delete(rows.last().probe.id)
        settle()
        assertEquals(1, vm.state.value.probes.size)
    }

    @Test fun runFillsTheReport() = transformTest {
        val vm = newViewModel()
        vm.add("unpaid bills", 1)
        vm.add("milk", 2)
        settle()
        vm.run()
        settle()
        val report = vm.state.value.report!!
        assertEquals(1f, report.modes.last().recallAt5, 1e-6f) // Both found both
        assertEquals(listOf("unpaid bills"), report.failed.map { it.probe.question }) // words can't
        assertFalse(vm.state.value.running)
    }

    @Test fun oneRunAtATime() = transformTest {
        val vm = newViewModel()
        vm.add("bill", 1)
        settle()
        embedder.gate = CompletableDeferred()
        vm.run()
        settle()
        assertTrue(vm.state.value.running)
        vm.run() // ignored
        embedder.gate!!.complete(Unit)
        settle()
        assertFalse(vm.state.value.running)
        assertEquals(2, embedder.seen.count { it == "bill" }) // Meaning and Both, once each
    }

    @Test fun aMissingModelOrAnErrorIsShown() = transformTest {
        val vm = newViewModel()
        vm.add("bill", 1)
        settle()
        provider.embedder = null
        vm.run()
        settle()
        assertEquals(provider.modelFolder, vm.state.value.missingModelFolder)

        provider.embedder = embedder
        embedder.failWith = IllegalStateException("bad")
        vm.run()
        settle()
        assertEquals("bad", vm.state.value.error)

        embedder.failWith = null
        vm.run()
        settle()
        assertNull(vm.state.value.error)
        assertNull(vm.state.value.missingModelFolder)
    }
}

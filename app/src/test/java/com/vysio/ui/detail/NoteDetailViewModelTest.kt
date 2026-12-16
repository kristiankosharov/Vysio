package com.vysio.ui.detail

import androidx.appstate.transform.testing.TransformTestScope
import androidx.appstate.transform.testing.transformTest
import com.vysio.data.repository.EmbeddingRepositoryImpl
import com.vysio.domain.usecase.FindSimilarNotesUseCase
import com.vysio.domain.usecase.GetNoteUseCase
import com.vysio.testing.FakeEmbedder
import com.vysio.testing.FakeEmbedderProvider
import com.vysio.testing.FakeNoteRepository
import com.vysio.testing.note
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NoteDetailViewModelTest {

    private val bill = note(1, "Electricity bill")
    private val water = note(2, "Water bill")
    private val milk = note(3, "Buy milk")
    private val notes = FakeNoteRepository(listOf(bill, water, milk))
    private val embedder = FakeEmbedder()
    private val provider = FakeEmbedderProvider(embedder)

    private fun TransformTestScope.newViewModel() = NoteDetailViewModel(
        GetNoteUseCase(notes), FindSimilarNotesUseCase(notes, EmbeddingRepositoryImpl(provider)),
        stateDispatcher = testDispatcher,
        scope = backgroundScope,
    )

    private fun TransformTestScope.settle() {
        advanceUntilIdle()
        advance()
    }

    @Test fun showsTheNoteAndItsSimilarNotes() = transformTest {
        val vm = newViewModel()
        assertTrue(vm.state.value.loading)
        vm.show(1)
        settle()
        val state = vm.state.value
        assertFalse(state.loading)
        assertEquals(bill, state.note)
        assertEquals(listOf(water), (state.similar as SimilarState.Found).notes.map { it.note })
    }

    @Test fun theFirstSearchSaysTheModelIsLoading() = transformTest {
        val vm = newViewModel()
        embedder.gate = CompletableDeferred()
        vm.show(1)
        settle()
        assertEquals(SimilarState.Loading(firstLoad = true), vm.state.value.similar)

        embedder.gate!!.complete(Unit)
        settle()
        assertTrue(vm.state.value.similar is SimilarState.Found)

        embedder.gate = CompletableDeferred()
        vm.refreshSimilar()
        settle()
        assertEquals(SimilarState.Loading(firstLoad = false), vm.state.value.similar)
        embedder.gate!!.complete(Unit)
    }

    @Test fun showingTheSameNoteAgainDoesNotSearchAgain() = transformTest {
        val vm = newViewModel()
        vm.show(1)
        settle()
        val calls = embedder.seen.size
        vm.show(1)
        settle()
        assertEquals(calls, embedder.seen.size)
    }

    @Test fun aMissingModelShowsTheFolderAndRetryFindsItLater() = transformTest {
        provider.embedder = null
        val vm = newViewModel()
        vm.show(1)
        settle()
        assertEquals(SimilarState.ModelMissing(provider.modelFolder), vm.state.value.similar)

        provider.embedder = embedder // the model was pushed
        vm.refreshSimilar()
        settle()
        assertTrue(vm.state.value.similar is SimilarState.Found)
    }

    @Test fun anErrorCanBeRetried() = transformTest {
        embedder.failWith = IllegalStateException("bad model")
        val vm = newViewModel()
        vm.show(1)
        settle()
        assertEquals(SimilarState.Failed("bad model"), vm.state.value.similar)
    }

    @Test fun aDeletedNoteIsNullOnceLoaded() = transformTest {
        val vm = newViewModel()
        vm.show(99)
        settle()
        assertFalse(vm.state.value.loading)
        assertNull(vm.state.value.note)
        assertEquals(SimilarState.Found(emptyList()), vm.state.value.similar)
    }

    @Test fun refreshBeforeShowDoesNothing() = transformTest {
        val vm = newViewModel()
        vm.refreshSimilar()
        settle()
        assertTrue(embedder.seen.isEmpty())
    }
}

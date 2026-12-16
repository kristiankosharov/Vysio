package com.vysio.ui.meaning

import androidx.appstate.transform.testing.TransformTestScope
import androidx.appstate.transform.testing.transformTest
import com.vysio.data.repository.EmbeddingRepositoryImpl
import com.vysio.domain.usecase.CompareMeaningUseCase
import com.vysio.testing.FakeEmbedder
import com.vysio.testing.FakeEmbedderProvider
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MeaningLabViewModelTest {

    private val embedder = FakeEmbedder()
    private val provider = FakeEmbedderProvider(embedder)

    private fun TransformTestScope.newViewModel() = MeaningLabViewModel(
        CompareMeaningUseCase(EmbeddingRepositoryImpl(provider)),
        stateDispatcher = testDispatcher,
        scope = backgroundScope,
    )

    private fun TransformTestScope.settle() {
        advanceUntilIdle()
        advance()
    }

    @Test fun compareShowsTheScoreAndAddsItToTheHistory() = transformTest {
        val vm = newViewModel()
        vm.compare(" Pay the bill ", "Power bill")
        settle()
        val state = vm.state.value
        assertTrue(state.score!! > 0.9f)
        assertEquals("Pay the bill", state.history.single().a)
        assertFalse(state.history.single().same)
        assertNull(state.work)
    }

    @Test fun blankTextsAreNotCompared() = transformTest {
        val vm = newViewModel()
        vm.compare("  ", "Power bill")
        settle()
        assertNull(vm.state.value.score)
        assertTrue(embedder.seen.isEmpty())
    }

    @Test fun theHistoryIsHighestFirstAndTheSwitchMovesTheBounds() = transformTest {
        val vm = newViewModel()
        vm.compare("Buy milk", "Pay the bill")   // ~0
        settle() // one request at a time
        vm.compare("Pay the bill", "Power bill") // ~1
        settle()
        val history = vm.state.value.history
        assertEquals(listOf("Pay the bill", "Buy milk"), history.map { it.a })

        vm.setSame(0, true)
        settle()
        val separation = vm.state.value.separation
        assertEquals(history[0].score, separation.lowestSame!!, 1e-6f)
        assertEquals(history[1].score, separation.highestDifferent!!, 1e-6f)
        assertTrue(separation.suggestedLimit != null)
    }

    @Test fun scoringTheTestPairsFillsTheHistory() = transformTest {
        val vm = newViewModel()
        vm.scoreTestPairs()
        settle()
        val state = vm.state.value
        assertEquals(8, state.history.size)
        assertEquals(4, state.history.count { it.same })
        assertNull(state.score)

        vm.clearHistory()
        settle()
        assertTrue(vm.state.value.history.isEmpty())
    }

    @Test fun oneRequestAtATimeAndTheFirstSaysTheModelIsLoading() = transformTest {
        val vm = newViewModel()
        embedder.gate = CompletableDeferred()
        vm.compare("a bill", "a bill")
        settle()
        assertEquals(LabWork.COMPARING, vm.state.value.work)
        assertTrue(vm.state.value.loadingModel)

        vm.scoreTestPairs() // ignored while comparing
        embedder.gate!!.complete(Unit)
        settle()
        assertEquals(1, vm.state.value.history.size)
        assertFalse(vm.state.value.loadingModel)
        assertNull(vm.state.value.work)
    }

    @Test fun aMissingModelShowsTheFolderUntilItIsPushed() = transformTest {
        provider.embedder = null
        val vm = newViewModel()
        settle()
        assertEquals(provider.modelFolder, vm.state.value.missingModelFolder)

        vm.compare("a", "b")
        settle()
        assertEquals(provider.modelFolder, vm.state.value.missingModelFolder)

        provider.embedder = embedder
        vm.recheckModel()
        settle()
        assertNull(vm.state.value.missingModelFolder)
    }

    @Test fun anErrorIsShownAndClearedByTheNextRequest() = transformTest {
        val vm = newViewModel()
        embedder.failWith = IllegalStateException("bad model")
        vm.compare("a", "b")
        settle()
        assertEquals("bad model", vm.state.value.error)

        embedder.failWith = null
        vm.compare("a", "b")
        settle()
        assertNull(vm.state.value.error)
    }
}

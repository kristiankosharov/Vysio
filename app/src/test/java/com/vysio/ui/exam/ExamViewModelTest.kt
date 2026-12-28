package com.vysio.ui.exam

import com.vysio.domain.model.examCases
import androidx.appstate.transform.testing.TransformTestScope
import com.vysio.data.model.Feature
import androidx.appstate.transform.testing.transformTest
import com.vysio.data.model.AnswerReply
import com.vysio.data.model.ExamRun
import com.vysio.data.model.ModelAnswer
import com.vysio.data.repository.AnswerRepository
import com.vysio.data.repository.EmbeddingRepositoryImpl
import com.vysio.data.repository.ExamHistoryRepository
import com.vysio.domain.usecase.RunExamUseCase
import com.vysio.testing.FakeEmbedder
import com.vysio.testing.FakeEmbedderProvider
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExamViewModelTest {

    private class MemoryHistory(start: List<ExamRun> = emptyList()) : ExamHistoryRepository {
        val saved = start.toMutableList()
        override suspend fun save(run: ExamRun) { saved += run }
        override suspend fun runs() = saved.toList()
        override suspend fun saveAnswers(answers: List<com.vysio.data.model.ExamAnswer>) = Unit
        override suspend fun lastAnswers() = emptyList<com.vysio.data.model.ExamAnswer>()
    }

    private val history = MemoryHistory(listOf(ExamRun("old", 1, 10, 20, emptyList())))
    private val embedder = FakeEmbedder()
    private val provider = FakeEmbedderProvider(embedder)
    private var gate: CompletableDeferred<Unit>? = null
    private val answers = object : AnswerRepository {
        override suspend fun answer(prompt: String, feature: Feature): AnswerReply {
            gate?.await()
            return AnswerReply.Answered(ModelAnswer(false, "", emptyList()))
        }
    }

    private fun TransformTestScope.newViewModel() = ExamViewModel(
        RunExamUseCase(EmbeddingRepositoryImpl(provider), answers, history),
        pauseMs = 0,
        stateDispatcher = testDispatcher,
        scope = backgroundScope,
    )

    private fun TransformTestScope.settle() {
        advanceUntilIdle()
        advance()
    }

    @Test fun showsTheSavedHistory() = transformTest {
        val vm = newViewModel()
        settle()
        assertEquals(listOf("old"), vm.state.value.history.map { it.label })
        assertNull(vm.state.value.result)
    }

    @Test fun aRunFillsTheReportAndTheHistory() = transformTest {
        val vm = newViewModel()
        settle()
        vm.run("  baseline ")
        settle()
        val state = vm.state.value
        assertFalse(state.running)
        assertEquals("baseline", state.result!!.card.label)
        assertEquals(6, state.result!!.card.score)
        assertEquals(listOf("old", "baseline"), state.history.map { it.label })
        assertEquals(examCases.size, state.question)
    }

    @Test fun aBlankLabelGetsANumber() = transformTest {
        val vm = newViewModel()
        settle()
        vm.run(" ")
        settle()
        assertEquals("run 2", vm.state.value.result!!.card.label)
    }

    @Test fun oneRunAtATime() = transformTest {
        gate = CompletableDeferred()
        val vm = newViewModel()
        settle()
        vm.run("a")
        settle()
        assertTrue(vm.state.value.running)
        assertTrue(vm.state.value.question >= 1)
        vm.run("b")
        gate!!.complete(Unit)
        settle()
        assertEquals(listOf("old", "a"), history.saved.map { it.label })
    }

    @Test fun noModelShowsTheDownloadCard() = transformTest {
        provider.embedder = null
        val vm = newViewModel()
        vm.run("x")
        settle()
        assertEquals(provider.modelFolder, vm.state.value.missingModelFolder)
        assertFalse(vm.state.value.running)
    }

    @Test fun aFailingModelShowsTheError() = transformTest {
        embedder.failWith = IllegalStateException("broken")
        val vm = newViewModel()
        vm.run("x")
        settle()
        assertTrue(vm.state.value.error != null)
        assertNull(vm.state.value.result)
    }
}

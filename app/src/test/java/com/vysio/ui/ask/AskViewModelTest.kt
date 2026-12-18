package com.vysio.ui.ask

import androidx.appstate.transform.testing.TransformTestScope
import androidx.appstate.transform.testing.transformTest
import com.vysio.data.model.AnswerError
import com.vysio.data.model.AnswerReply
import com.vysio.data.model.EmbeddingOutcome
import com.vysio.data.model.ModelAnswer
import com.vysio.data.model.ModelCitation
import com.vysio.data.repository.AnswerRepository
import com.vysio.domain.model.AskFailure
import com.vysio.domain.model.AskStage
import com.vysio.domain.model.Hit
import com.vysio.domain.model.NotesAnswer
import com.vysio.domain.model.SearchResult
import com.vysio.domain.usecase.AskNotesUseCase
import com.vysio.domain.usecase.SearchNotesUseCase
import com.vysio.testing.note
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AskViewModelTest {

    private val dentist = note(2, "Dentist", "Dr. Mehta, 5 pm Friday")
    private val search = mockk<SearchNotesUseCase>().also {
        coEvery { it(any(), any(), any()) } answers {
            val q = firstArg<String>()
            EmbeddingOutcome.Done(if ("dentist" in q) listOf(SearchResult(dentist, Hit(2, dentist.text, 0.7f, 1))) else emptyList())
        }
    }
    private var gate: CompletableDeferred<Unit>? = null
    private var reply: AnswerReply = AnswerReply.Answered(ModelAnswer(true, "Friday at 5 pm.", listOf(ModelCitation(1, "5 pm Friday"))))
    private var calls = 0
    private val answers = object : AnswerRepository {
        override suspend fun answer(prompt: String): AnswerReply { calls++; gate?.await(); return reply }
    }

    private fun TransformTestScope.newViewModel() =
        AskViewModel(AskNotesUseCase(search, answers), stateDispatcher = testDispatcher, scope = backgroundScope)

    private fun TransformTestScope.settle() { advanceUntilIdle(); advance() }

    @Test fun showsTheStageWhileWorkingThenKeepsTheAnswer() = transformTest {
        val vm = newViewModel()
        gate = CompletableDeferred()
        vm.ask("  When is the dentist?  ")
        settle()
        assertEquals(Working("When is the dentist?", AskStage.Reading(1)), vm.state.value.working)

        vm.ask("A second question while busy") // ignored
        gate!!.complete(Unit)
        settle()
        val state = vm.state.value
        assertNull(state.working)
        val exchange = state.exchanges.single()
        assertEquals("When is the dentist?", exchange.question)
        assertEquals(1, exchange.sent)
        assertTrue(exchange.answer is NotesAnswer.Grounded)
        assertEquals(1, calls)
    }

    @Test fun notInNotesIsAnAnswerAndNothingWasSent() = transformTest {
        val vm = newViewModel()
        vm.ask("What is my Wi-Fi password?")
        vm.ask("   ") // blank: ignored
        settle()
        val exchange = vm.state.value.exchanges.single()
        assertTrue(exchange.answer is NotesAnswer.NotInNotes)
        assertEquals(0, exchange.sent)
        assertEquals(0, calls)
    }

    @Test fun aNetworkErrorKeepsTheQuestionForTryAgain() = transformTest {
        val vm = newViewModel()
        reply = AnswerReply.Failed(AnswerError.OFFLINE)
        vm.ask("When is the dentist?")
        settle()
        assertEquals(FailedAsk("When is the dentist?", AskFailure.Gemini(AnswerError.OFFLINE), sent = 1), vm.state.value.failed)
        assertTrue(vm.state.value.exchanges.isEmpty())

        reply = AnswerReply.Answered(ModelAnswer(true, "Friday.", listOf(ModelCitation(1, "Friday"))))
        vm.retry()
        settle()
        assertNull(vm.state.value.failed)
        assertEquals("When is the dentist?", vm.state.value.exchanges.single().question)
        vm.retry() // nothing failed: nothing to do
        settle()
        assertEquals(2, calls)
    }
}

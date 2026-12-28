package com.vysio.data.repository

import com.google.firebase.ai.type.FirebaseAIException
import com.google.firebase.ai.type.PromptBlockedException
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseStoppedException
import com.vysio.data.ai.GeminiNotesAnswerer
import com.vysio.data.model.AnswerError
import com.vysio.data.model.AnswerReply
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkClass
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.json.JSONException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.UnknownHostException

class AnswerRepositoryImplTest {

    private val answerer = mockk<GeminiNotesAnswerer>()
    private val repository = AnswerRepositoryImpl(answerer)

    @Test fun parsesTheReply() = runTest {
        coEvery { answerer.ask("p", any()) } returns """{"found":true,"answer":"Yes","citations":[]}"""
        val reply = repository.answer("p") as AnswerReply.Answered
        assertTrue(reply.answer.found)
    }

    @Test fun aBadReplyIsGarbled() = runTest {
        coEvery { answerer.ask("p", any()) } returns "not json"
        assertEquals(AnswerReply.Failed(AnswerError.GARBLED), repository.answer("p"))
    }

    @Test fun noNetworkIsOffline() = runTest {
        coEvery { answerer.ask("p", any()) } throws UnknownHostException("no dns")
        assertEquals(AnswerReply.Failed(AnswerError.OFFLINE), repository.answer("p"))
    }

    @Test(expected = CancellationException::class) fun cancellationIsNotAnError() = runTest {
        coEvery { answerer.ask("p", any()) } throws CancellationException("left the screen")
        repository.answer("p")
    }

    @Test fun firebaseErrorsAreSorted() {
        fun <T : Throwable> mock(type: Class<T>, cause: Throwable? = null): T =
            mockkClass(type.kotlin).also { every { it.cause } returns cause }
        assertEquals(AnswerError.QUOTA, mock(QuotaExceededException::class.java).toAnswerError())
        assertEquals(AnswerError.BLOCKED, mock(PromptBlockedException::class.java).toAnswerError())
        assertEquals(AnswerError.BLOCKED, mock(ResponseStoppedException::class.java).toAnswerError())
        assertEquals(AnswerError.OFFLINE, mock(RequestTimeoutException::class.java).toAnswerError())
        assertEquals(AnswerError.OFFLINE, mock(FirebaseAIException::class.java, IOException("reset")).toAnswerError())
        assertEquals(AnswerError.SERVICE, mock(FirebaseAIException::class.java).toAnswerError())
        assertEquals(AnswerError.GARBLED, JSONException("x").toAnswerError())
        assertEquals(AnswerError.BUDGET, com.vysio.data.model.OverBudget().toAnswerError())
        assertEquals(AnswerError.OFFLINE, IllegalStateException("?").toAnswerError())
    }
}

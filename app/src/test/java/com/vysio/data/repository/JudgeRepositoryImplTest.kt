package com.vysio.data.repository

import com.vysio.data.ai.JUDGE_MODEL
import com.vysio.data.ai.JudgeCaller
import com.vysio.data.ai.LONGER_RULE
import com.vysio.data.model.AnswerError
import com.vysio.data.model.JudgeReply
import com.vysio.data.model.JudgeSetup
import com.vysio.data.model.Verdict
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class JudgeRepositoryImplTest {
    private val calls = mutableListOf<Triple<String, String, String>>()
    private var reply: () -> String = { """{"reason":"ok","faithful":true,"answersIt":true,"clear":true}""" }
    private val repository = JudgeRepositoryImpl(JudgeCaller { m, i, p -> calls += Triple(m, i, p); reply() })

    @Test fun sendsTheSetupsModelAndRubric() = runTest {
        val r = repository.judge(JudgeSetup(dropLongerRule = true), "prompt")
        assertEquals(JudgeReply.Judged(Verdict("ok", true, true, true)), r)
        val (model, instruction, prompt) = calls.single()
        assertEquals(JUDGE_MODEL, model)
        assertFalse(LONGER_RULE in instruction)
        assertEquals("prompt", prompt)
    }

    @Test fun aBadReplyIsGarbled() = runTest {
        reply = { "not json" }
        assertEquals(JudgeReply.Failed(AnswerError.GARBLED), repository.judge(JudgeSetup(), "p"))
    }

    @Test fun noNetworkIsOfflineAfterOneRetry() = runTest {
        reply = { throw IOException("down") }
        assertEquals(JudgeReply.Failed(AnswerError.OFFLINE), repository.judge(JudgeSetup(), "p"))
        assertEquals(2, calls.size)
    }

    @Test fun aTimeoutIsTriedOnceMore() = runTest {
        var first = true
        reply = {
            if (first) { first = false; throw IOException("deadline") }
            """{"reason":"ok","faithful":true,"answersIt":true,"clear":true}"""
        }
        assertTrue(repository.judge(JudgeSetup(), "p") is JudgeReply.Judged)
        assertEquals(2, calls.size)
    }

    @Test fun aGarbledReplyIsNotRetried() = runTest {
        reply = { "not json" }
        repository.judge(JudgeSetup(), "p")
        assertEquals(1, calls.size)
    }

    @Test(expected = CancellationException::class) fun cancellingIsNotAFailure() = runTest {
        reply = { throw CancellationException("stop") }
        repository.judge(JudgeSetup(), "p")
    }
}

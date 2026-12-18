package com.vysio.data.ai

import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.type.GenerateContentResponse
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class GeminiNotesAnswererTest {

    @Test fun sendsThePromptAndReturnsTheText() = runTest {
        val model = mockk<GenerativeModel>()
        coEvery { model.generateContent("SOURCES…") } returns mockk<GenerateContentResponse> { every { text } returns "{}" }
        coEvery { model.generateContent("empty") } returns mockk<GenerateContentResponse> { every { text } returns null }
        var created = 0
        val answerer = GeminiNotesAnswerer { created++; model }

        assertEquals(0, created) // Firebase isn't touched until the first call
        assertEquals("{}", answerer.ask("SOURCES…"))
        assertEquals("", answerer.ask("empty"))
        assertEquals(2, created)
    }
}

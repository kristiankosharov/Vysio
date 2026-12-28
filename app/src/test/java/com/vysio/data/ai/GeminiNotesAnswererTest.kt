package com.vysio.data.ai

import com.google.firebase.ai.GenerativeModel
import com.vysio.testing.testMeter
import com.vysio.data.model.Feature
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
        coEvery { model.generateContent("SOURCES…") } returns mockk<GenerateContentResponse> { every { text } returns "{}"; every { usageMetadata } returns null }
        coEvery { model.generateContent("empty") } returns mockk<GenerateContentResponse> { every { text } returns null; every { usageMetadata } returns null }
        var created = 0
        val answerer = GeminiNotesAnswerer({ created++; model }, testMeter())

        assertEquals(0, created) // Firebase isn't touched until the first call
        assertEquals("{}", answerer.ask("SOURCES…", Feature.ASK_NOTES))
        assertEquals("", answerer.ask("empty", Feature.ASK_NOTES))
        assertEquals(2, created)
    }
}

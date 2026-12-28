package com.vysio.data.ai

import android.graphics.Bitmap
import com.vysio.testing.testMeter
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.GenerateContentResponse
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.TextPart
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class GeminiPhotoReaderTest {

    @Test fun sendsThePhotoAndTodaysDateInOneMessage() = runTest {
        val photo = mockk<Bitmap>()
        val response = mockk<GenerateContentResponse> { every { usageMetadata } returns null }
        val model = mockk<GenerativeModel>()
        val sent = slot<Content>()
        coEvery { model.generateContent(capture(sent), *anyVararg()) } returns response
        var created = 0
        val reader = GeminiPhotoReader({ created++; model }, testMeter())

        assertEquals(0, created) // Firebase isn't touched until the first call
        val result = reader.ask(photo, today = LocalDate.of(2026, 12, 15))

        assertSame(response, result)
        assertEquals(1, created)
        val parts = sent.captured.parts
        assertSame(photo, (parts[0] as ImagePart).image)
        val prompt = (parts[1] as TextPart).text
        assertTrue(prompt, prompt.startsWith("Today is 2026-12-15."))
    }
}

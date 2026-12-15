package com.vysio.data.ai

import android.graphics.Bitmap
import android.net.Uri
import com.google.firebase.ai.type.ContentModality
import com.google.firebase.ai.type.GenerateContentResponse
import com.google.firebase.ai.type.ModalityTokenCount
import com.google.firebase.ai.type.UsageMetadata
import com.vysio.data.photo.PhotoStorage
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.OutputStream

class PhotoSizeExperimentTest {

    private val uri = mockk<Uri>()
    private val storage = mockk<PhotoStorage>()
    private val reader = mockk<GeminiPhotoReader>()
    private val experiment = PhotoSizeExperiment(storage, reader)

    /** A photo whose JPEG is [kb] KB, so the reported size can be checked. */
    private fun photoOf(kb: Int) = mockk<Bitmap> {
        every { compress(Bitmap.CompressFormat.JPEG, 80, any()) } answers {
            thirdArg<OutputStream>().write(ByteArray(kb * 1024)); true
        }
    }

    private fun tokens(modality: ContentModality, count: Int) = mockk<ModalityTokenCount> {
        every { this@mockk.modality } returns modality
        every { tokenCount } returns count
    }

    @Test fun readsThePhotoAtThreeSizes() = runTest {
        listOf(384 to 20, 1024 to 90, 2048 to 300).forEach { (side, kb) ->
            val photo = photoOf(kb)
            coEvery { storage.load(uri, side) } returns photo
            val usage = mockk<UsageMetadata> {
                every { promptTokensDetails } returns listOf(tokens(ContentModality.TEXT, 30), tokens(ContentModality.IMAGE, 258))
            }
            coEvery { reader.ask(photo, any()) } returns mockk<GenerateContentResponse> {
                every { usageMetadata } returns usage
                every { text } returns "{\"side\":$side}"
            }
        }

        val results = experiment.compareSizes(uri)

        assertEquals(listOf(384, 1024, 2048), results.map { it.maxSide })
        assertEquals(listOf(20, 90, 300), results.map { it.kb })
        assertEquals(listOf(258, 258, 258), results.map { it.imageTokens })
        assertEquals("{\"side\":2048}", results.last().json)
        assertTrue(results.all { it.ms >= 0 })
        coVerify(exactly = 3) { reader.ask(any(), any()) }
    }

    @Test fun missingUsageAndTextAreReportedAsUnknownAndEmpty() = runTest {
        val photo = photoOf(1)
        coEvery { storage.load(uri, any()) } returns photo
        coEvery { reader.ask(photo, any()) } returns mockk<GenerateContentResponse> {
            every { usageMetadata } returns null
            every { text } returns null
        }

        val results = experiment.compareSizes(uri)

        assertTrue(results.all { it.imageTokens == null })
        assertTrue(results.all { it.json.isEmpty() })
        assertNull(results.first().imageTokens)
    }
}

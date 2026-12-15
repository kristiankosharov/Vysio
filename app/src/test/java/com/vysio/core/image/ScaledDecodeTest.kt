package com.vysio.core.image

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.util.Size
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import io.mockk.verify
import org.junit.After
import org.junit.Assert.assertSame
import org.junit.Test

class ScaledDecodeTest {

    private val source = mockk<ImageDecoder.Source>()
    private val photo = mockk<Bitmap>()
    private val decoder = mockk<ImageDecoder>(relaxed = true)

    @After fun tearDown() = unmockkAll()

    /** Runs decodeScaled with ImageDecoder reporting a [width]×[height] photo. */
    private fun decode(width: Int, height: Int, maxSide: Int): Bitmap {
        val info = mockk<ImageDecoder.ImageInfo> {
            every { size } returns mockk<Size> {
                every { this@mockk.width } returns width
                every { this@mockk.height } returns height
            }
        }
        mockkStatic(ImageDecoder::class)
        every { ImageDecoder.decodeBitmap(source, any<ImageDecoder.OnHeaderDecodedListener>()) } answers {
            secondArg<ImageDecoder.OnHeaderDecodedListener>().onHeaderDecoded(decoder, info, source)
            photo
        }
        return decodeScaled(source, maxSide)
    }

    @Test fun aLargePhotoIsShrunkToMaxSideKeepingItsShape() {
        assertSame(photo, decode(4000, 3000, maxSide = 1600))
        verify { decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE }
        verify { decoder.setTargetSize(1600, 1200) }
    }

    @Test fun aSmallPhotoKeepsItsSize() {
        decode(800, 600, maxSide = 1600)
        verify(exactly = 0) { decoder.setTargetSize(any(), any()) }
    }
}

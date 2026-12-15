package com.vysio.data.photo

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import com.vysio.core.image.decodeScaled
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.OutputStream

class PhotoStorageTest {

    @get:Rule val folder = TemporaryFolder()

    private val resolver = mockk<ContentResolver>()
    private val context = mockk<Context> {
        every { contentResolver } returns resolver
        every { filesDir } answers { folder.root }
    }
    private val storage = PhotoStorage(context, Dispatchers.Unconfined)

    @After fun tearDown() = unmockkAll()

    @Test fun loadDecodesTheUriScaledDown() = runTest {
        val uri = mockk<Uri>()
        val source = mockk<ImageDecoder.Source>()
        val photo = mockk<Bitmap>()
        mockkStatic(ImageDecoder::class)
        mockkStatic("com.vysio.core.image.ScaledDecodeKt")
        every { ImageDecoder.createSource(resolver, uri) } returns source
        every { decodeScaled(source, 1536) } returns photo

        assertSame(photo, storage.load(uri))
    }

    @Test fun saveWritesAJpegCopyIntoFilesDir() = runTest {
        val jpeg = byteArrayOf(1, 2, 3)
        val photo = mockk<Bitmap> {
            every { compress(Bitmap.CompressFormat.JPEG, 85, any()) } answers { thirdArg<OutputStream>().write(jpeg); true }
        }

        val path = storage.save(photo)

        val file = File(path)
        assertTrue(file.parentFile == folder.root && file.name.startsWith("photo-") && file.name.endsWith(".jpg"))
        assertArrayEquals(jpeg, file.readBytes())
    }

    @Test fun deleteRemovesTheFile() = runTest {
        val file = folder.newFile("photo-1.jpg")
        storage.delete(file.absolutePath)
        assertFalse(file.exists())
    }
}

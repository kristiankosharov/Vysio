package com.vysio.data.repository

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import com.google.firebase.ai.type.FirebaseAIException
import com.google.firebase.ai.type.GenerateContentResponse
import com.google.firebase.ai.type.PromptBlockedException
import com.google.firebase.ai.type.QuotaExceededException
import com.vysio.data.ai.GeminiPhotoReader
import com.vysio.data.model.NoteKind
import com.vysio.data.model.OverBudget
import com.vysio.data.model.PhotoError
import com.vysio.data.model.PhotoReading
import com.vysio.data.photo.PhotoStorage
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.json.JSONException
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.io.FileNotFoundException

class PhotoRepositoryImplTest {

    private val uri = mockk<Uri>()
    private val photo = mockk<Bitmap>()
    private val storage = mockk<PhotoStorage>(relaxUnitFun = true)
    private val reader = mockk<GeminiPhotoReader>()
    private val repository = PhotoRepositoryImpl(storage, reader)

    private val goodJson = """{"readable":true,"kind":"bill","title":"Power","text":"Total 10",
        "date":null,"amount":10,"todos":[],"unsure":["10"]}"""

    @Before fun setUp() {
        mockkStatic(Uri::class)
        every { Uri.parse("content://photo") } returns uri // what toUri() calls (it is inline)
        coEvery { storage.load(uri, any()) } returns photo
        coEvery { storage.save(photo) } returns "/saved.jpg"
    }

    @After fun tearDown() = unmockkAll()

    private fun answer(json: String) {
        val response = mockk<GenerateContentResponse> { every { text } returns json }
        coEvery { reader.ask(photo, any()) } returns response
    }

    @Test fun aReadablePhotoIsKeptAndBecomesANote() = runTest {
        answer(goodJson)
        val reading = repository.read("content://photo") as PhotoReading.Read
        assertEquals(NoteKind.BILL, reading.note.kind)
        assertEquals("/saved.jpg", reading.note.photoPath)
        assertEquals(listOf("10"), reading.unsure)
        coVerify(exactly = 0) { storage.delete(any()) }
    }

    @Test fun anUnreadablePhotoIsNotKept() = runTest {
        answer("""{"readable":false,"kind":"other","title":"","text":"","date":null,"amount":null,"todos":[],"unsure":[]}""")
        assertEquals(PhotoReading.Unreadable, repository.read("content://photo"))
        coVerify { storage.delete("/saved.jpg") }
    }

    @Test fun garbledJsonDeletesTheCopyAndReportsGarbled() = runTest {
        answer("not json")
        assertEquals(PhotoReading.Failed(PhotoError.GARBLED), repository.read("content://photo"))
        coVerify { storage.delete("/saved.jpg") }
    }

    @Test fun aMissingTextAnswerIsGarbledToo() = runTest {
        val response = mockk<GenerateContentResponse> { every { text } returns null }
        coEvery { reader.ask(photo, any()) } returns response
        assertEquals(PhotoReading.Failed(PhotoError.GARBLED), repository.read("content://photo"))
    }

    @Test fun serviceErrorsBecomePhotoErrors() = runTest {
        coEvery { reader.ask(photo, any()) } throws mockk<QuotaExceededException>()
        assertEquals(PhotoReading.Failed(PhotoError.QUOTA), repository.read("content://photo"))
        coVerify(exactly = 0) { storage.save(any()) }
    }

    @Test(expected = CancellationException::class)
    fun cancellationIsNotSwallowed() = runTest {
        coEvery { reader.ask(photo, any()) } throws CancellationException("left the screen")
        repository.read("content://photo")
    }

    @Test fun deleteRemovesTheCopy() = runTest {
        repository.delete("/old.jpg")
        coVerify { storage.delete("/old.jpg") }
    }

    @Test fun everyExceptionMapsToItsError() {
        val cases = mapOf(
            mockk<ImageDecoder.DecodeException>() to PhotoError.NOT_A_PHOTO,
            FileNotFoundException() to PhotoError.CANT_OPEN,
            SecurityException() to PhotoError.CANT_OPEN,
            mockk<QuotaExceededException>() to PhotoError.QUOTA,
            mockk<PromptBlockedException>() to PhotoError.BLOCKED,
            mockk<FirebaseAIException>() to PhotoError.SERVICE,
            JSONException("bad") to PhotoError.GARBLED,
            OverBudget() to PhotoError.BUDGET,
            IllegalStateException() to PhotoError.UNKNOWN,
        )
        cases.forEach { (error, expected) -> assertEquals(error.javaClass.name, expected, error.toPhotoError()) }
        assertEquals(PhotoError.entries.toSet(), cases.values.toSet()) // every PhotoError is reachable
    }
}

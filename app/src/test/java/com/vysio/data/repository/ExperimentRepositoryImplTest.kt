package com.vysio.data.repository

import android.net.Uri
import com.google.firebase.ai.type.QuotaExceededException
import com.vysio.data.ai.PhotoSizeExperiment
import com.vysio.data.model.PhotoError
import com.vysio.data.model.SizeExperimentOutcome
import com.vysio.data.model.SizeResult
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class ExperimentRepositoryImplTest {

    private val uri = mockk<Uri>()
    private val experiment = mockk<PhotoSizeExperiment>()
    private val repository = ExperimentRepositoryImpl(experiment)

    @Before fun setUp() {
        mockkStatic(Uri::class)
        every { Uri.parse("content://photo") } returns uri // what toUri() calls (it is inline)
    }

    @After fun tearDown() = unmockkAll()

    @Test fun resultsComeBackAsDone() = runTest {
        val results = listOf(SizeResult(384, 20, 258, 900, "{}"))
        coEvery { experiment.compareSizes(uri) } returns results
        assertEquals(SizeExperimentOutcome.Done(results), repository.compareSizes("content://photo"))
    }

    @Test fun errorsComeBackAsFailed() = runTest {
        coEvery { experiment.compareSizes(uri) } throws mockk<QuotaExceededException>()
        assertEquals(SizeExperimentOutcome.Failed(PhotoError.QUOTA), repository.compareSizes("content://photo"))
    }

    @Test(expected = CancellationException::class)
    fun cancellationIsNotSwallowed() = runTest {
        coEvery { experiment.compareSizes(uri) } throws CancellationException()
        repository.compareSizes("content://photo")
    }
}

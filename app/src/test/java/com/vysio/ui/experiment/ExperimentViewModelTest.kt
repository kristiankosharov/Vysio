package com.vysio.ui.experiment

import com.vysio.data.model.PhotoError
import com.vysio.data.model.SizeExperimentOutcome
import com.vysio.data.model.SizeResult
import com.vysio.data.repository.ExperimentRepository
import com.vysio.domain.usecase.RunSizeExperimentUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ExperimentViewModelTest {

    private val results = listOf(384, 1024, 2048).map { SizeResult(it, it / 10, 258, 1000L, "{}") }

    private class FakeExperiments(var outcome: SizeExperimentOutcome) : ExperimentRepository {
        val uris = mutableListOf<String>()
        override suspend fun compareSizes(uri: String): SizeExperimentOutcome { uris += uri; return outcome }
    }

    private val experiments = FakeExperiments(SizeExperimentOutcome.Done(results))
    private lateinit var vm: ExperimentViewModel

    @Before fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        vm = ExperimentViewModel(RunSizeExperimentUseCase(experiments))
    }

    @After fun tearDown() = Dispatchers.resetMain()

    @Test fun showsTheThreeResults() {
        vm.onPhoto("content://x")
        assertFalse(vm.state.running)
        assertEquals(results, vm.state.results)
        assertNull(vm.state.error)
    }

    @Test fun aFailureShowsTheErrorAndRetryRunsTheSamePhoto() {
        experiments.outcome = SizeExperimentOutcome.Failed(PhotoError.QUOTA)
        vm.onPhoto("content://x")
        assertEquals(PhotoError.QUOTA, vm.state.error)

        experiments.outcome = SizeExperimentOutcome.Done(results)
        vm.retry()
        assertEquals(listOf("content://x", "content://x"), experiments.uris)
        assertEquals(results, vm.state.results)
        assertNull(vm.state.error)
    }

    @Test fun retryBeforeAnyPhotoDoesNothing() {
        vm.retry()
        assertEquals(ExperimentState(), vm.state)
        assertEquals(emptyList<String>(), experiments.uris)
    }
}

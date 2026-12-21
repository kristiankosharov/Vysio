package com.vysio.ui.components

import androidx.appstate.transform.testing.TransformTestScope
import androidx.appstate.transform.testing.transformTest
import com.vysio.data.model.EMBEDDING_MODEL
import com.vysio.data.model.ModelState
import com.vysio.data.repository.EmbeddingRepositoryImpl
import com.vysio.data.repository.ModelDownloadRepository
import com.vysio.domain.usecase.DownloadModelUseCase
import com.vysio.testing.FakeEmbedder
import com.vysio.testing.FakeEmbedderProvider
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ModelDownloadViewModelTest {

    private class FakeDownloads : ModelDownloadRepository {
        val state = MutableStateFlow<ModelState>(ModelState.NotDownloaded)
        var starts = 0
        var cancels = 0
        override fun state() = state
        override fun start() { starts++ }
        override fun cancel() { cancels++ }
    }

    private val downloads = FakeDownloads()
    private val provider = FakeEmbedderProvider(embedder = null) // no model on the phone yet

    private fun TransformTestScope.newViewModel() = ModelDownloadViewModel(
        DownloadModelUseCase(downloads, EmbeddingRepositoryImpl(provider)),
        stateDispatcher = testDispatcher,
        scope = backgroundScope,
    )

    private fun TransformTestScope.settle() { advanceUntilIdle(); advance() }

    @Test fun showsTheModelAndFollowsTheDownload() = transformTest {
        val vm = newViewModel()
        assertNull(vm.state.value.model) // until WorkManager answers
        assertEquals(EMBEDDING_MODEL.name, vm.state.value.name)
        assertEquals(EMBEDDING_MODEL.sizeMb, vm.state.value.sizeMb)
        settle()
        assertEquals(ModelState.NotDownloaded, vm.state.value.model)

        downloads.state.value = ModelState.Downloading(40, 164)
        settle()
        assertEquals(ModelState.Downloading(40, 164), vm.state.value.model)

        downloads.state.value = ModelState.Ready
        settle()
        assertEquals(ModelState.Ready, vm.state.value.model)
    }

    @Test fun theCardGoesOnceAModelIsOnThePhone() = transformTest {
        val vm = newViewModel()
        settle()
        assertEquals(provider.modelFolder, vm.state.value.missingFolder)

        provider.embedder = FakeEmbedder() // downloaded, or pushed with adb
        vm.recheck()
        settle()
        assertNull(vm.state.value.missingFolder)
    }

    @Test fun startAndCancelGoToTheRepository() = transformTest {
        val vm = newViewModel()
        vm.start()
        vm.cancel()
        assertEquals(1, downloads.starts)
        assertEquals(1, downloads.cancels)
    }
}

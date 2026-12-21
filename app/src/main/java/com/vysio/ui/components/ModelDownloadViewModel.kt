package com.vysio.ui.components

import androidx.appstate.transform.transform
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vysio.data.model.ModelState
import com.vysio.di.DefaultDispatcher
import com.vysio.domain.usecase.DownloadModelUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Inject

/** [model] is null until WorkManager first answers. [missingFolder] is null once any model is on the phone. */
@Immutable
data class ModelDownloadState(
    val name: String,
    val sizeMb: Long,
    val model: ModelState? = null,
    val missingFolder: String? = null,
)

/** Behind the Download button on the model-missing card. WorkManager's state outlives the card, so it is the truth. */
@HiltViewModel
class ModelDownloadViewModel internal constructor(
    private val download: DownloadModelUseCase,
    stateDispatcher: CoroutineDispatcher,
    scope: CoroutineScope,
) : ViewModel(scope) {

    @Inject constructor(
        download: DownloadModelUseCase,
        @DefaultDispatcher stateDispatcher: CoroutineDispatcher,
    ) : this(download, stateDispatcher, CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate))

    private val model = download.state()
    private var missingFolder by mutableStateOf(download.missingModelFolder())

    val state: State<ModelDownloadState> = transform(
        initialValue = ModelDownloadState(download.model.name, download.model.sizeMb, missingFolder = missingFolder),
        scope = viewModelScope,
        dispatcher = stateDispatcher,
    ) {
        val current by model.collectAsState(initial = null)
        ModelDownloadState(download.model.name, download.model.sizeMb, current, missingFolder)
    }

    /** Looks for the model file again: after the download, or after `adb push`. */
    fun recheck() {
        missingFolder = download.missingModelFolder()
    }

    /** Download, or Try again after a failure. */
    fun start() = download.start()

    fun cancel() = download.cancel()
}

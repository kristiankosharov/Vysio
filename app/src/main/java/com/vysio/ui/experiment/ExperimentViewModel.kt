package com.vysio.ui.experiment

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vysio.data.model.PhotoError
import com.vysio.data.model.SizeExperimentOutcome
import com.vysio.data.model.SizeResult
import com.vysio.domain.usecase.RunSizeExperimentUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class ExperimentState(
    val photoUri: String? = null,
    val running: Boolean = false,
    val results: List<SizeResult> = emptyList(),
    val error: PhotoError? = null,
)

@HiltViewModel
class ExperimentViewModel @Inject constructor(
    private val runExperiment: RunSizeExperimentUseCase,
) : ViewModel() {

    // Same pattern as SnapViewModel: one Compose state, written only here, on the main thread.
    var state by mutableStateOf(ExperimentState())
        private set

    private var job: Job? = null

    fun onPhoto(uri: String) {
        job?.cancel()
        state = ExperimentState(photoUri = uri, running = true)
        job = viewModelScope.launch {
            state = when (val outcome = runExperiment(uri)) {
                is SizeExperimentOutcome.Done -> state.copy(running = false, results = outcome.results)
                is SizeExperimentOutcome.Failed -> state.copy(running = false, error = outcome.error)
            }
        }
    }

    fun retry() {
        state.photoUri?.let(::onPhoto)
    }
}

package com.vysio.ui.meaning

import androidx.appstate.transform.transform
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vysio.di.DefaultDispatcher
import com.vysio.data.model.EmbeddingOutcome
import com.vysio.domain.model.ScoredPair
import com.vysio.domain.model.Separation
import com.vysio.domain.usecase.CompareMeaningUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class LabWork { COMPARING, SCORING }

@Immutable
data class MeaningLabState(
    val work: LabWork? = null,
    val loadingModel: Boolean = false, // the first request loads the model: slow
    val score: Float? = null,          // the last Compare
    val history: List<ScoredPair> = emptyList(), // highest score first
    val separation: Separation = Separation(null, null),
    val missingModelFolder: String? = null,
    val error: String? = null,
)

@HiltViewModel
class MeaningLabViewModel internal constructor(
    private val meaning: CompareMeaningUseCase,
    stateDispatcher: CoroutineDispatcher,
    scope: CoroutineScope,
) : ViewModel(scope) {

    @Inject constructor(
        meaning: CompareMeaningUseCase,
        @DefaultDispatcher stateDispatcher: CoroutineDispatcher,
    ) : this(meaning, stateDispatcher, CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate))

    // Only written here, on the main thread. The two text fields live in the screen.
    private var work by mutableStateOf<LabWork?>(null)
    private var loadingModel by mutableStateOf(false)
    private var score by mutableStateOf<Float?>(null)
    private var history by mutableStateOf(emptyList<ScoredPair>())
    private var missingFolder by mutableStateOf(meaning.missingModelFolder())
    private var error by mutableStateOf<String?>(null)

    val state: State<MeaningLabState> = transform(
        initialValue = MeaningLabState(missingModelFolder = missingFolder),
        scope = viewModelScope,
        dispatcher = stateDispatcher,
    ) {
        MeaningLabState(
            work = work,
            loadingModel = loadingModel,
            score = score,
            history = history,
            separation = Separation.of(history),
            missingModelFolder = missingFolder,
            error = error,
        )
    }

    fun compare(a: String, b: String) {
        if (a.isBlank() || b.isBlank()) return
        run(LabWork.COMPARING, { meaning.compare(a, b) }) { value ->
            score = value
            add(listOf(ScoredPair(a.trim(), b.trim(), same = false, score = value)))
        }
    }

    /** The eight pairs with a known answer: read the gap at the bottom. */
    fun scoreTestPairs() = run(LabWork.SCORING, { meaning.scoreTestPairs() }, ::add)

    /** The "Same meaning" switch on one history row. */
    fun setSame(index: Int, same: Boolean) {
        history = history.mapIndexed { i, pair -> if (i == index) pair.copy(same = same) else pair }
    }

    fun clearHistory() {
        history = emptyList()
        score = null
    }

    /** Looks for the model file again, e.g. after `adb push`. */
    fun recheckModel() {
        missingFolder = meaning.missingModelFolder()
        error = null
    }

    private fun add(pairs: List<ScoredPair>) {
        history = (history + pairs).sortedByDescending { it.score }
    }

    private fun <T> run(kind: LabWork, request: suspend () -> EmbeddingOutcome<T>, onDone: (T) -> Unit) {
        if (work != null) return
        work = kind
        loadingModel = !meaning.modelLoaded
        error = null
        viewModelScope.launch {
            when (val outcome = request()) {
                is EmbeddingOutcome.Done -> onDone(outcome.value)
                is EmbeddingOutcome.ModelMissing -> missingFolder = outcome.folder
                is EmbeddingOutcome.Failed -> error = outcome.message
            }
            work = null
            loadingModel = false
        }
    }
}

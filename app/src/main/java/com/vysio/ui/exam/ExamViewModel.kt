package com.vysio.ui.exam

import android.util.Log
import androidx.appstate.transform.transform
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vysio.data.model.EmbeddingOutcome
import com.vysio.data.model.ExamRun
import com.vysio.di.DefaultDispatcher
import com.vysio.domain.model.ExamResult
import com.vysio.domain.model.examCases
import com.vysio.domain.usecase.RunExamUseCase
import com.vysio.domain.usecase.reportLines
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class ExamState(
    val history: List<ExamRun> = emptyList(), // oldest first
    val running: Boolean = false,
    val question: Int = 0, // the one being asked, from 1
    val total: Int = examCases.size,
    val result: ExamResult? = null,
    val missingModelFolder: String? = null,
    val error: String? = null,
)

@HiltViewModel
class ExamViewModel internal constructor(
    private val runExam: RunExamUseCase,
    private val pauseMs: Long,
    stateDispatcher: CoroutineDispatcher,
    scope: CoroutineScope,
) : ViewModel(scope) {

    @Inject constructor(
        runExam: RunExamUseCase,
        @DefaultDispatcher stateDispatcher: CoroutineDispatcher,
    ) : this(runExam, 4_000, stateDispatcher, CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate))

    private var history by mutableStateOf(emptyList<ExamRun>())
    private var running by mutableStateOf(false)
    private var question by mutableIntStateOf(0)
    private var result by mutableStateOf<ExamResult?>(null)
    private var missingFolder by mutableStateOf<String?>(null)
    private var error by mutableStateOf<String?>(null)

    init {
        viewModelScope.launch { history = runExam.history() }
    }

    val state: State<ExamState> = transform(
        initialValue = ExamState(),
        scope = viewModelScope,
        dispatcher = stateDispatcher,
    ) {
        ExamState(history, running, question, examCases.size, result, missingFolder, error)
    }

    /** Twenty questions with a 4-second pause: about two minutes. One run at a time. */
    fun run(label: String) {
        if (running) return
        running = true
        error = null
        question = 0
        viewModelScope.launch {
            val name = label.trim().ifEmpty { "run ${history.size + 1}" }
            when (val outcome = runExam(name, pauseMs = pauseMs, onProgress = { question = it })) {
                is EmbeddingOutcome.Done -> {
                    result = outcome.value
                    history = outcome.value.history
                    missingFolder = null
                    reportLines(outcome.value.card, outcome.value.regressions).forEach { Log.i(TAG, it) }
                }
                is EmbeddingOutcome.ModelMissing -> missingFolder = outcome.folder
                is EmbeddingOutcome.Failed -> error = outcome.message
            }
            running = false
        }
    }

    private companion object { const val TAG = "Exam" }
}

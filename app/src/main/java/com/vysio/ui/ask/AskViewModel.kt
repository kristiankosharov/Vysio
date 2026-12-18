package com.vysio.ui.ask

import androidx.appstate.transform.transform
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vysio.di.DefaultDispatcher
import com.vysio.domain.model.AskFailure
import com.vysio.domain.model.AskStage
import com.vysio.domain.model.NotesAnswer
import com.vysio.domain.usecase.AskNotesUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

/** One question and its answer. [sent]: how many pieces of notes went to Gemini (0: none). */
data class Exchange(val id: Int, val question: String, val answer: NotesAnswer, val sent: Int)

/** The question being answered and how far it got. */
data class Working(val question: String, val stage: AskStage)

/** A question with no answer (no network, no model…). The screen puts it back in the field. */
data class FailedAsk(val question: String, val reason: AskFailure, val sent: Int)

@Immutable
data class AskState(
    val exchanges: List<Exchange> = emptyList(), // oldest first
    val working: Working? = null,
    val failed: FailedAsk? = null,
)

@HiltViewModel
class AskViewModel internal constructor(
    private val askNotes: AskNotesUseCase,
    stateDispatcher: CoroutineDispatcher,
    scope: CoroutineScope,
) : ViewModel(scope) {

    @Inject constructor(
        askNotes: AskNotesUseCase,
        @DefaultDispatcher stateDispatcher: CoroutineDispatcher,
    ) : this(askNotes, stateDispatcher, CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate))

    // Only written here, on the main thread.
    private var exchanges by mutableStateOf(emptyList<Exchange>())
    private var working by mutableStateOf<Working?>(null)
    private var failed by mutableStateOf<FailedAsk?>(null)

    val state: State<AskState> = transform(
        initialValue = AskState(),
        scope = viewModelScope,
        dispatcher = stateDispatcher,
    ) {
        AskState(exchanges, working, failed)
    }

    /** One question at a time: a second Send while working is ignored. */
    fun ask(question: String) {
        val q = question.trim()
        if (q.isEmpty() || working != null) return
        failed = null
        working = Working(q, AskStage.Searching)
        viewModelScope.launch {
            var sent = 0
            val answer = askNotes(q) { stage ->
                if (stage is AskStage.Reading) sent = stage.sources
                working = Working(q, stage)
            }
            if (answer is NotesAnswer.Failed) failed = FailedAsk(q, answer.reason, sent)
            else exchanges = exchanges + Exchange(exchanges.size, q, answer, sent)
            working = null
        }
    }

    fun retry() {
        failed?.let { ask(it.question) }
    }
}

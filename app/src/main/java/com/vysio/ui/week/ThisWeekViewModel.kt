package com.vysio.ui.week

import androidx.appstate.transform.transform
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vysio.data.model.Feature
import com.vysio.data.model.Feedback
import com.vysio.data.model.FeedbackReason
import com.vysio.data.model.Note
import com.vysio.di.DefaultDispatcher
import com.vysio.domain.model.Block
import com.vysio.domain.model.Designed
import com.vysio.domain.tools.ApprovalGate
import com.vysio.domain.tools.CreateTaskTool
import com.vysio.domain.tools.SetReminderTool
import com.vysio.domain.usecase.AiHealthUseCase
import com.vysio.domain.usecase.DesignScreenUseCase
import com.vysio.domain.usecase.ObserveNotesUseCase
import com.vysio.domain.usecase.ScreenActionUseCase
import com.vysio.ui.components.Approval
import com.vysio.ui.components.FeedbackStage
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Nothing asked yet, the model is designing, a designed screen, or the plain notes list instead. */
sealed interface WeekPhase {
    data object Idle : WeekPhase
    data object Loading : WeekPhase
    data class Shown(val designed: Designed.Shown) : WeekPhase
    data class Fallback(val why: String) : WeekPhase
}

/** [notes]: the fallback list, newest first. [message]: what the last button did. */
@Immutable
data class WeekState(
    val request: String = "",
    val phase: WeekPhase = WeekPhase.Idle,
    val notes: List<Note> = emptyList(),
    val approval: Approval? = null,
    val message: String? = null,
    val feedback: FeedbackStage = FeedbackStage.NONE,
)

/** The three suggestion chips, and the request each one sends. */
val weekSuggestions = listOf(
    "This week" to "What do I need to sort out this week?",
    "What to buy" to "What should I buy?",
    "Plan my Saturday" to "Plan my Saturday",
)

/**
 * Day 27. The ViewModel keeps the designed screen, so it survives a rotation. A button asks first, through the same
 * ApprovalGate as the agent (Day 19), and only then runs Vysio's own tool.
 */
@HiltViewModel
class ThisWeekViewModel internal constructor(
    private val design: suspend (String) -> Designed,
    private val actions: ScreenActionUseCase,
    notes: Flow<List<Note>>,
    private val sendFeedback: (Feedback) -> Unit,
    stateDispatcher: CoroutineDispatcher,
    scope: CoroutineScope,
) : ViewModel(scope) {

    @Inject constructor(
        design: DesignScreenUseCase,
        actions: ScreenActionUseCase,
        notes: ObserveNotesUseCase,
        health: AiHealthUseCase,
        @DefaultDispatcher stateDispatcher: CoroutineDispatcher,
    ) : this({ design(it) }, actions, notes(), health::send, stateDispatcher, CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate))

    private val gate = ApprovalGate()
    private val allNotes = notes
    private var request by mutableStateOf("")
    private var phase by mutableStateOf<WeekPhase>(WeekPhase.Idle)
    private var message by mutableStateOf<String?>(null)
    private var feedback by mutableStateOf(FeedbackStage.NONE)
    private var job: Job? = null
    private var actionJob: Job? = null

    val state: State<WeekState> = transform(
        initialValue = WeekState(),
        scope = viewModelScope,
        dispatcher = stateDispatcher,
    ) {
        val pending by gate.pending.collectAsState()
        val list by allNotes.collectAsState(initial = emptyList())
        WeekState(
            request = request,
            phase = phase,
            notes = list,
            approval = pending?.let { Approval(it.text, it.tool == SetReminderTool.NAME) },
            message = message,
            feedback = feedback,
        )
    }

    /** A new request replaces the one still loading. Blank: nothing happens. */
    fun ask(text: String) {
        val r = text.trim()
        if (r.isEmpty() || gate.pending.value != null) return
        request = r
        job?.cancel()
        phase = WeekPhase.Loading
        message = null
        feedback = FeedbackStage.NONE
        job = viewModelScope.launch {
            phase = when (val d = design(r)) {
                is Designed.Shown -> WeekPhase.Shown(d)
                is Designed.Fallback -> WeekPhase.Fallback(d.why)
            }
        }
    }

    /** Nothing happens until Allow. Another tap cancels the action still waiting and starts the new one. A note deleted since the screen was drawn: the button says so instead. */
    fun onAction(action: Block.Action) {
        actionJob?.cancel()
        actionJob = viewModelScope.launch {
            val plan = actions.plan(action) ?: run { message = "That note changed. Ask again."; return@launch }
            val allowed = gate.ask(plan.question, if (plan.reminder) SetReminderTool.NAME else CreateTaskTool.NAME)
            // Once allowed it finishes and says so, whatever is tapped next.
            message = if (allowed) withContext(NonCancellable) { actions.run(action) } else "Nothing was changed."
        }
    }

    fun answer(allow: Boolean) { gate.pending.value?.answer?.complete(allow) }

    fun notificationsOff() { message = "Notifications are off, so the reminder can't show. Turn them on in Settings." }

    fun thumbsUp() = send(true, null)
    fun thumbsDown() { if (feedback == FeedbackStage.NONE) feedback = FeedbackStage.WHY }
    fun why(reason: FeedbackReason) = send(false, reason)

    private fun send(helpful: Boolean, why: FeedbackReason?) {
        if (feedback == FeedbackStage.SENT || phase !is WeekPhase.Shown) return
        sendFeedback(Feedback(Feature.DESIGN_SCREEN, helpful, why))
        feedback = FeedbackStage.SENT
    }
}

package com.vysio.ui.goals

import androidx.appstate.transform.transform
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vysio.di.DefaultDispatcher
import com.vysio.domain.agent.Step
import com.vysio.domain.tools.ApprovalGate
import com.vysio.domain.tools.SetReminderTool
import com.vysio.domain.usecase.NewAgentUseCase
import com.vysio.ui.components.Approval
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * [goal]: the goal being worked on, or the last one. [steps]: the Calling and Result steps so far.
 * [end]: the Answer or the Stopped step, once there is one.
 */
@Immutable
data class GoalsState(
    val goal: String? = null,
    val running: Boolean = false,
    val plan: List<String> = emptyList(),
    val steps: List<Step> = emptyList(),
    val end: Step? = null,
    val approval: Approval? = null,
    val notificationsOff: Boolean = false,
)

@HiltViewModel
class GoalsViewModel internal constructor(
    private val newAgent: NewAgentUseCase,
    stateDispatcher: CoroutineDispatcher,
    scope: CoroutineScope,
) : ViewModel(scope) {

    @Inject constructor(
        newAgent: NewAgentUseCase,
        @DefaultDispatcher stateDispatcher: CoroutineDispatcher,
    ) : this(newAgent, stateDispatcher, CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate))

    private val gate = ApprovalGate()

    // Only written here, on the main thread.
    private var run by mutableStateOf(GoalsState())
    private var job: Job? = null

    val state: State<GoalsState> = transform(
        initialValue = GoalsState(),
        scope = viewModelScope,
        dispatcher = stateDispatcher,
    ) {
        val request by gate.pending.collectAsState()
        run.copy(approval = request?.let { Approval(it.text, it.tool == SetReminderTool.NAME) })
    }

    /** One goal at a time: Start while running is ignored. */
    fun start(goal: String) {
        val g = goal.trim()
        if (g.isEmpty() || run.running) return
        run = GoalsState(goal = g, running = true)
        job = viewModelScope.launch {
            try {
                newAgent(gate, onPlan = { run = run.copy(plan = it) }).run(g).collect { step ->
                    run = when (step) {
                        is Step.Answer, is Step.Stopped -> run.copy(end = step)
                        else -> run.copy(steps = run.steps + step)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Never hidden: whatever broke ends the run with what was already done.
                run = run.copy(end = Step.Stopped("Something went wrong: ${e.message ?: e::class.simpleName}", changesSoFar()))
            }
            run = run.copy(running = false)
        }
    }

    /** Cancels the run. What was already done stays on screen, and the end says so. */
    fun stop() {
        if (!run.running) return
        job?.cancel()
        run = run.copy(running = false, end = Step.Stopped(STOPPED_BY_YOU, changesSoFar()))
    }

    /** The answer to the card at the bottom. Nothing waiting: nothing happens. */
    fun answer(allow: Boolean) {
        gate.pending.value?.answer?.complete(allow)
    }

    /** The reminder is set, but Android won't show it. */
    fun notificationsOff() {
        run = run.copy(notificationsOff = true)
    }

    private fun changesSoFar() = run.steps.mapNotNull { (it as? Step.Result)?.change }
}

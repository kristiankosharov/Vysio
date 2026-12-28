package com.vysio.ui.conversation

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
import com.vysio.domain.agent.Agent
import com.vysio.domain.agent.Step
import com.vysio.domain.agent.spoken
import com.vysio.domain.tools.ApprovalGate
import com.vysio.domain.tools.SetReminderTool
import com.vysio.domain.usecase.NewAgentUseCase
import com.vysio.ui.components.Approval
import com.vysio.ui.components.FeedbackStage
import com.vysio.data.model.Feature
import com.vysio.data.model.Feedback
import com.vysio.data.model.FeedbackReason
import com.vysio.domain.usecase.AiHealthUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import java.time.Clock
import java.time.Duration
import java.time.Instant
import javax.inject.Inject

/** What the conversation shows, oldest first. */
sealed interface Item {
    val id: Int

    /**
     * One message and everything the agent did for it. [steps]: the Calling and Result steps. [end]: the
     * Answer or the Stopped step, null while it works. [spoken]: said with the microphone, so the end is read out.
     */
    data class Exchange(
        override val id: Int,
        val said: String,
        val spoken: Boolean = false,
        val plan: List<String> = emptyList(),
        val steps: List<Step> = emptyList(),
        val end: Step? = null,
        val feedback: FeedbackStage = FeedbackStage.NONE,
    ) : Item

    /**
     * A live voice session, written as it happens: what was said, and every tool it ran on this phone.
     * [active] while the session runs.
     */
    data class Live(
        override val id: Int,
        val lines: List<LiveLine> = emptyList(),
        val happened: List<Happened> = emptyList(),
        val active: Boolean = false,
    ) : Item

    data class Notice(override val id: Int, val text: String) : Item
}

/** One line of a live session's transcript. [final] is false while it's still being said. */
data class LiveLine(val fromUser: Boolean, val text: String, val final: Boolean = true)

/** [live]: a live voice session is on, so the message bar shows its controls instead. */
@Immutable
data class ConversationState(
    val items: List<Item> = emptyList(),
    val running: Boolean = false,
    val approval: Approval? = null,
    val live: Boolean = false,
)

/**
 * One conversation for Ask, Goal and Talk: every message, typed or spoken, is a run of the Day 20 agent.
 * The agent (and its chat) carries over to the next message, so follow-ups work, and each message still
 * gets its own step, token and repeated-call limits.
 */
@HiltViewModel
class ConversationViewModel internal constructor(
    private val newAgent: NewAgentUseCase,
    private val clock: Clock,
    stateDispatcher: CoroutineDispatcher,
    scope: CoroutineScope,
    private val sendFeedback: (Feedback) -> Unit = {},
) : ViewModel(scope) {

    @Inject constructor(
        newAgent: NewAgentUseCase,
        clock: Clock,
        @DefaultDispatcher stateDispatcher: CoroutineDispatcher,
        health: AiHealthUseCase,
    ) : this(newAgent, clock, stateDispatcher, CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate), health::send)

    private val gate = ApprovalGate()

    // Only written here, on the main thread.
    private var items by mutableStateOf(emptyList<Item>())
    private var runningId by mutableStateOf<Int?>(null)
    private var liveId by mutableStateOf<Int?>(null)
    private var current: Deferred<String>? = null
    private var nextId = 0
    // Dropped after a stop, a failure or a long break: a half-finished turn is never continued.
    private var agent: Agent? = null
    private var lastMessageAt: Instant? = null

    val state: State<ConversationState> = transform(
        initialValue = ConversationState(),
        scope = viewModelScope,
        dispatcher = stateDispatcher,
    ) {
        val request by gate.pending.collectAsState()
        ConversationState(
            items = items,
            running = runningId != null,
            approval = request?.let { Approval(it.text, it.tool == SetReminderTool.NAME) },
            live = liveId != null,
        )
    }

    /** A typed message. One at a time: Send while working is ignored. */
    fun send(message: String) {
        start(message, spoken = false)
    }

    /** A spoken message: the words to say back once it's done. Empty when nothing was heard or it's busy. */
    suspend fun reply(heard: String): String = start(heard, spoken = true)?.await().orEmpty()

    private fun start(message: String, spoken: Boolean): Deferred<String>? {
        val m = message.trim()
        if (m.isEmpty() || runningId != null || liveId != null) return null
        val now = clock.instant()
        val last = lastMessageAt
        if (agent != null && last != null && Duration.between(last, now) > BREAK) {
            agent = null
            add { Item.Notice(it, FRESH_AFTER_A_BREAK) }
        }
        lastMessageAt = now
        val id = add { Item.Exchange(it, m, spoken) }
        runningId = id
        val turn = viewModelScope.async { run(id, m) }
        current = turn
        return turn
    }

    private suspend fun run(id: Int, message: String): String {
        try {
            val a = agent ?: newAgent(gate, onPlan = { plan -> update(id) { it.copy(plan = plan) } }).also { agent = it }
            a.run(message).collect { step ->
                update(id) {
                    when (step) {
                        is Step.Answer, is Step.Stopped -> it.copy(end = step)
                        else -> it.copy(steps = it.steps + step)
                    }
                }
                if (step is Step.Stopped) agent = null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            agent = null
            // Never hidden: whatever broke ends the turn with what was already done.
            update(id) { it.copy(end = Step.Stopped("Something went wrong: ${e.message ?: e::class.simpleName}", changesOf(it))) }
        }
        runningId = null
        return exchange(id)?.end?.spoken().orEmpty().ifBlank { NO_ANSWER }
    }

    /** Cancels the turn. What was already done stays, and the end says so. */
    fun stop() = cancel(STOPPED_BY_YOU)

    /** The app went to the background: the turn ends, so nothing listens or acts unseen. */
    fun end() = cancel(ENDED_IN_BACKGROUND)

    private fun cancel(why: String) {
        val id = runningId ?: return
        current?.cancel()
        current = null
        runningId = null
        agent = null
        update(id) { it.copy(end = Step.Stopped(why, changesOf(it))) }
    }

    /** Starts over: a new chat, and an empty screen. Not while a turn is running. */
    fun newConversation() {
        if (runningId != null || liveId != null) return
        agent = null
        lastMessageAt = null
        items = emptyList()
    }

    /** A live session starts: it's written into the conversation as it goes. Not while a turn is running. */
    fun liveStarted(): Boolean {
        if (runningId != null || liveId != null) return false
        liveId = add { Item.Live(it, active = true) }
        return true
    }

    /** The transcript so far. An empty one is ignored: Agora clears its own when the session ends. */
    fun liveHeard(lines: List<LiveLine>) {
        if (lines.isNotEmpty()) updateLive { it.copy(lines = lines) }
    }

    /** Every tool the live session ran on this phone so far. */
    fun liveRan(happened: List<Happened>) = updateLive { it.copy(happened = happened) }

    /**
     * The live session is over. It stays in the conversation if anything was said or done; [error] says why
     * it couldn't start or stopped.
     */
    fun liveEnded(error: String? = null) {
        val id = liveId ?: return
        liveId = null
        val live = items.firstOrNull { it.id == id } as? Item.Live
        items = if (live == null || (live.lines.isEmpty() && live.happened.isEmpty())) {
            items.filterNot { it.id == id }
        } else {
            items.map { if (it.id == id) live.copy(lines = live.lines.map { l -> l.copy(final = true) }, active = false) else it }
        }
        error?.let { e -> add { Item.Notice(it, liveFailed(e)) } }
    }

    /** The microphone permission got a no, so the live session can't start. */
    fun micDenied() {
        add { Item.Notice(it, MIC_DENIED) }
    }

    /** The answer to the card above the message bar. Nothing waiting: nothing happens. */
    fun answer(allow: Boolean) {
        gate.pending.value?.answer?.complete(allow)
    }

    /** Day 26: a thumbs up is sent at once. A thumbs down waits for its reason, then is sent. Once per answer. */
    fun thumbsUp(id: Int) = feedback(id, helpful = true, why = null)

    fun thumbsDown(id: Int) = update(id) { if (it.feedback == FeedbackStage.NONE) it.copy(feedback = FeedbackStage.WHY) else it }

    fun why(id: Int, reason: FeedbackReason) = feedback(id, helpful = false, why = reason)

    private fun feedback(id: Int, helpful: Boolean, why: FeedbackReason?) {
        val e = exchange(id) ?: return
        if (e.feedback == FeedbackStage.SENT || e.end !is Step.Answer) return
        sendFeedback(Feedback(Feature.AGENT, helpful, why)) // labels only: never the question or the answer
        update(id) { it.copy(feedback = FeedbackStage.SENT) }
    }

    fun notificationsOff() {
        add { Item.Notice(it, NOTIFICATIONS_OFF) }
    }

    /** The live voice server didn't answer: this spoken message goes through Google speech instead. */
    fun liveUnavailable() {
        add { Item.Notice(it, LIVE_SERVER_DOWN) }
    }

    fun noRecognizer() {
        add { Item.Notice(it, NO_RECOGNIZER) }
    }

    private fun add(make: (Int) -> Item): Int {
        val id = nextId++
        items = items + make(id)
        return id
    }

    private fun exchange(id: Int) = items.firstOrNull { it.id == id } as? Item.Exchange

    private fun update(id: Int, change: (Item.Exchange) -> Item.Exchange) {
        items = items.map { if (it.id == id && it is Item.Exchange) change(it) else it }
    }

    private fun updateLive(change: (Item.Live) -> Item.Live) {
        val id = liveId ?: return
        items = items.map { if (it.id == id && it is Item.Live) change(it) else it }
    }

    private fun changesOf(e: Item.Exchange) = e.steps.mapNotNull { (it as? Step.Result)?.change }

    companion object {
        /** After a break this long, the next message starts a new chat. */
        val BREAK: Duration = Duration.ofMinutes(30)
    }
}

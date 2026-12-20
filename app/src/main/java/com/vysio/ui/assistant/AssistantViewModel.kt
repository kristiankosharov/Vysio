package com.vysio.ui.assistant

import androidx.appstate.transform.transform
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vysio.data.model.AnswerError
import com.vysio.data.repository.AssistantChat
import com.vysio.di.DefaultDispatcher
import com.vysio.domain.model.AssistantReply
import com.vysio.domain.model.ToolRun
import com.vysio.domain.tools.ApprovalGate
import com.vysio.domain.tools.SetReminderTool
import com.vysio.domain.tools.ToolRunner
import com.vysio.domain.tools.VysioTool
import com.vysio.domain.usecase.AskAssistantUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

/** What the chat shows, oldest first. */
sealed interface ChatItem {
    val id: Int
    data class User(override val id: Int, val text: String) : ChatItem
    data class Ran(override val id: Int, val run: ToolRun) : ChatItem // a small grey line
    /** [sources]: the notes searched for this reply. [sent]: pieces of notes that went to Gemini. */
    data class Reply(override val id: Int, val text: String, val sources: List<NoteSource> = emptyList(), val sent: Int = 0) : ChatItem
    data class Notice(override val id: Int, val text: String) : ChatItem
}

/** The message being handled, and the tools that ran for it so far. */
data class Working(val message: String, val ran: List<ToolRun> = emptyList())

/** A message with no reply. Tools may still have run: [ran] says which. */
data class FailedSend(val message: String, val ran: List<ToolRun>, val error: AnswerError)

/** A tool waiting for Allow or Don't allow. [isReminder]: Allow may need the notification permission. */
data class Approval(val text: String, val isReminder: Boolean)

@Immutable
data class AssistantState(
    val items: List<ChatItem> = emptyList(),
    val working: Working? = null,
    val failed: FailedSend? = null,
    val approval: Approval? = null,
)

@HiltViewModel
class AssistantViewModel internal constructor(
    private val askAssistant: AskAssistantUseCase,
    tools: List<VysioTool>,
    stateDispatcher: CoroutineDispatcher,
    scope: CoroutineScope,
) : ViewModel(scope) {

    @Inject constructor(
        askAssistant: AskAssistantUseCase,
        tools: List<@JvmSuppressWildcards VysioTool>,
        @DefaultDispatcher stateDispatcher: CoroutineDispatcher,
    ) : this(askAssistant, tools, stateDispatcher, CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate))

    private val gate = ApprovalGate()
    private val runner = ToolRunner(tools) { tool, text -> gate.ask(text, tool) }

    // Only written here, on the main thread.
    private var items by mutableStateOf(emptyList<ChatItem>())
    private var working by mutableStateOf<Working?>(null)
    private var failed by mutableStateOf<FailedSend?>(null)
    private var nextId = 0
    // One conversation for the screen; dropped after a failure, so a half-finished turn isn't continued.
    private var chat: AssistantChat? = null

    val state: State<AssistantState> = transform(
        initialValue = AssistantState(),
        scope = viewModelScope,
        dispatcher = stateDispatcher,
    ) {
        val request by gate.pending.collectAsState()
        AssistantState(items, working, failed, request?.let { Approval(it.text, it.tool == SetReminderTool.NAME) })
    }

    /** One message at a time: Send while working is ignored. */
    fun send(message: String) {
        val m = message.trim()
        if (m.isEmpty() || working != null) return
        failed = null
        working = Working(m)
        viewModelScope.launch {
            val conversation = chat ?: askAssistant.openChat(runner).also { chat = it }
            val reply = askAssistant(m, runner, conversation) { run -> working = working?.let { it.copy(ran = it.ran + run) } }
            val ran = working?.ran.orEmpty()
            when (reply) {
                is AssistantReply.Said ->
                    items = items + ChatItem.User(nextId++, m) + ran.map { ChatItem.Ran(nextId++, it) } +
                        ChatItem.Reply(nextId++, reply.text, sourcesOf(ran), piecesSent(ran))
                is AssistantReply.Failed -> {
                    failed = FailedSend(m, ran, reply.error)
                    chat = null
                }
            }
            working = null
        }
    }

    fun retry() {
        failed?.let { send(it.message) }
    }

    /** The answer to the card above the text field. Nothing waiting: nothing happens. */
    fun answer(allow: Boolean) {
        gate.pending.value?.answer?.complete(allow)
    }

    /** The reminder is set, but Android won't show it. */
    fun notificationsOff() {
        items = items + ChatItem.Notice(nextId++, NOTIFICATIONS_OFF)
    }
}

package com.vysio.ui.talk

import androidx.appstate.transform.transform
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.androidengineers.agent_quickstart_android.config.QuickstartConfig
import com.androidengineers.agent_quickstart_android.model.TranscriptSpeaker
import com.androidengineers.agent_quickstart_android.model.TranscriptTurn
import com.androidengineers.agent_quickstart_android.model.TranscriptTurnStatus
import com.vysio.data.model.ToolCall
import com.vysio.data.repository.LiveVoiceRepository
import com.vysio.data.repository.VoiceConsentRepository
import com.vysio.di.DefaultDispatcher
import com.vysio.domain.agent.Step
import com.vysio.domain.tools.ApprovalGate
import com.vysio.domain.tools.CreateTaskTool
import com.vysio.domain.tools.ListTasksTool
import com.vysio.domain.tools.SearchNotesTool
import com.vysio.domain.tools.SetReminderTool
import com.vysio.domain.tools.Suspicion
import com.vysio.domain.tools.ToolRunner
import com.vysio.domain.tools.warningApprove
import com.vysio.domain.tools.watchedBy
import com.vysio.ui.components.Approval
import com.vysio.ui.conversation.Happened
import com.vysio.ui.conversation.LiveLine
import com.vysio.ui.conversation.happened
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject

/** [consent]: the answer to the Agora notice, null until chosen. [happened]: every tool the cloud agent ran here. */
@Immutable
data class VoiceState(
    val consent: Boolean? = null,
    val approval: Approval? = null,
    val happened: List<Happened> = emptyList(),
)

/** What the microphone does on a tap. */
enum class MicChoice {
    /** Agora's live session. */
    LIVE,
    /** The live session, behind the notice in the chat: it hasn't been answered yet. */
    ASK_FIRST,
    /** Google speech to text: no server address in this build, or the notice got a Cancel. */
    GOOGLE,
    /** Google speech to text, because the voice server doesn't answer right now. Said in the conversation. */
    GOOGLE_SERVER_DOWN,
}

/** The phone's side of an Agora session: the Day 19 tools behind the same approval rules, and a record of what ran. */
@HiltViewModel
class VoiceViewModel internal constructor(
    search: SearchNotesTool,
    listTasks: ListTasksTool,
    createTask: CreateTaskTool,
    setReminder: SetReminderTool,
    private val consents: VoiceConsentRepository,
    private val liveVoice: LiveVoiceRepository,
    stateDispatcher: CoroutineDispatcher,
    scope: CoroutineScope,
    bridge: ((VoiceViewModel) -> (suspend (channel: String) -> Unit))? = null, // tests pass a fake
) : ViewModel(scope) {

    @Inject constructor(
        search: SearchNotesTool,
        listTasks: ListTasksTool,
        createTask: CreateTaskTool,
        setReminder: SetReminderTool,
        consents: VoiceConsentRepository,
        liveVoice: LiveVoiceRepository,
        @DefaultDispatcher stateDispatcher: CoroutineDispatcher,
    ) : this(search, listTasks, createTask, setReminder, consents, liveVoice, stateDispatcher, CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate))

    private val gate = ApprovalGate()

    /** What PhoneBridge runs the agent's calls through: nothing that changes things runs without Allow. */
    val runner = Suspicion().let { s -> ToolRunner(listOf(search.watchedBy(s), listTasks, createTask, setReminder), warningApprove(gate, s)) }

    private val serveChannel by lazy { bridge?.invoke(this) ?: PhoneBridge(QuickstartConfig.backendBaseUrl, runner, ::ran)::serve }
    private var serving: Job? = null
    private var servedChannel: String? = null

    /**
     * Runs the cloud agent's tool calls on this phone while the session has a [channel]. Here and not in the screen:
     * a rotation would cancel a call waiting for Allow, and the agent would never hear back.
     */
    fun serve(channel: String?) {
        if (channel == servedChannel) return
        servedChannel = channel
        serving?.cancel()
        serving = channel?.let { viewModelScope.launch { serveChannel(it) } }
    }

    // Only written here, on the main thread.
    private var voice by mutableStateOf(VoiceState(consent = consents.answer()))

    val state: State<VoiceState> = transform(
        initialValue = voice,
        scope = viewModelScope,
        dispatcher = stateDispatcher,
    ) {
        val request by gate.pending.collectAsState()
        voice.copy(approval = request?.let { Approval(it.text, it.tool == SetReminderTool.NAME) })
    }

    /**
     * Agora first, Google speech as the fallback. The server is asked only when Agora could be used: no address
     * or a Cancel on the notice goes straight to Google, and nothing is sent to Agora.
     */
    suspend fun choose(): MicChoice = when {
        !liveVoice.configured || voice.consent == false -> MicChoice.GOOGLE
        !liveVoice.reachable() -> MicChoice.GOOGLE_SERVER_DOWN
        voice.consent == null -> MicChoice.ASK_FIRST
        else -> MicChoice.LIVE
    }

    /** Continue (true) or Cancel (false) on the notice. Remembered. */
    fun consent(yes: Boolean) {
        consents.save(yes)
        voice = voice.copy(consent = yes)
    }

    /** Show the notice again, after a Cancel. */
    fun askAgain() {
        consents.save(null)
        voice = voice.copy(consent = null)
    }

    /** A call the bridge ran, with the result it sent back. The bridge runs on the main thread. */
    fun ran(call: ToolCall, result: JsonObject) {
        val line = happened(Step.Calling(call.name, call.args), Step.Result(call.name, "error" !in result, result))
        voice = voice.copy(happened = voice.happened + line)
    }

    /** The session is over: the chat has what it did, so the next one starts clean. */
    fun sessionEnded() {
        serve(null)
        voice = voice.copy(happened = emptyList())
    }

    fun answer(allow: Boolean) {
        gate.pending.value?.answer?.complete(allow)
    }
}

/** Agora's transcript as chat lines, oldest first, with the line still being said ([live]) at the end. */
fun liveLines(history: List<TranscriptTurn>, live: TranscriptTurn?): List<LiveLine> =
    (history + listOfNotNull(live?.takeIf { l -> history.none { it.key == l.key } }))
        .filter { it.text.isNotBlank() }
        .map { LiveLine(fromUser = it.speaker == TranscriptSpeaker.USER, text = it.text.trim(), final = it.status != TranscriptTurnStatus.IN_PROGRESS) }

package com.vysio.ui.conversation

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.androidengineers.agent_quickstart_android.config.QuickstartConfig
import com.androidengineers.agent_quickstart_android.ui.ConversationViewModel as AgoraSession
import com.vysio.domain.agent.Step
import com.vysio.ui.components.ApprovalCard
import com.vysio.ui.components.GlassCard
import com.vysio.ui.components.FeedbackRow
import com.vysio.data.model.FeedbackReason
import com.vysio.ui.components.ModelMissingBanner
import com.vysio.ui.components.VysioIcons
import com.vysio.ui.components.enterAnimation
import com.vysio.ui.components.pretty
import com.vysio.ui.components.rememberAllow
import com.vysio.ui.talk.MicChoice
import com.vysio.ui.talk.PhoneBridge
import com.vysio.ui.talk.VoiceViewModel
import com.vysio.ui.talk.liveLines
import com.vysio.ui.theme.VysioColors
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * The middle tab: one conversation to ask, give a job, or talk. The microphone runs Agora's live session right
 * here, written into the conversation as it's said, and falls back to Google speech to text for one spoken
 * message when it can't. The microphone permission is asked for only when a live session is about to start.
 */
@Composable
fun ConversationRoute(
    onOpenNote: (id: Long, quote: String) -> Unit,
    onOpenTasks: () -> Unit,
    vm: ConversationViewModel = hiltViewModel(),
    voice: VoiceViewModel = hiltViewModel(),
    session: AgoraSession = viewModel(),
) {
    val state by vm.state
    val tools by voice.state
    val agora by session.uiState.collectAsStateWithLifecycle()
    val listen = rememberGoogleSpeech(vm::reply, vm::noRecognizer)
    var checking by remember { mutableStateOf(false) }
    var asking by rememberSaveable { mutableStateOf(false) } // the Agora notice, before the first live session
    // Set once this session's start is seen, so a message left from the last one can't end it.
    var started by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun endLive(error: String? = null) {
        started = false
        vm.liveEnded(error)
        voice.sessionEnded()
    }

    val askMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        session.updateMicrophonePermission(granted)
        when {
            !granted -> vm.micDenied()
            vm.liveStarted() -> {
                session.clearTransientMessages()
                session.startConversation()
            }
        }
    }
    val goLive = { askMic.launch(Manifest.permission.RECORD_AUDIO) }
    val onMic: () -> Unit = {
        if (!checking) scope.launch {
            checking = true
            val choice = voice.choose()
            checking = false
            when (choice) {
                MicChoice.LIVE -> goLive()
                MicChoice.ASK_FIRST -> asking = true
                MicChoice.GOOGLE -> listen()
                MicChoice.GOOGLE_SERVER_DOWN -> { vm.liveUnavailable(); listen() }
            }
        }
    }
    val endButton = { session.endSoon(); endLive() }

    // The bridge runs the cloud agent's tool calls on this phone, for exactly as long as the session has a channel.
    val bridge = remember { PhoneBridge(QuickstartConfig.backendBaseUrl, voice.runner, voice::ran) }
    LaunchedEffect(agora.channelName) { agora.channelName?.let { bridge.serve(it) } }
    LaunchedEffect(agora.transcriptHistory, agora.liveTranscript) { vm.liveHeard(liveLines(agora.transcriptHistory, agora.liveTranscript)) }
    LaunchedEffect(tools.happened) { vm.liveRan(tools.happened) }
    // Agora ended it, or it couldn't start: the conversation says why.
    LaunchedEffect(agora.isStarting, agora.inConversation) {
        if (agora.isStarting || agora.inConversation) started = true
        else if (started) endLive(agora.errorMessage)
    }

    // Everything ends when the app goes to the background or you leave the tab; turning the phone doesn't count.
    val activity = LocalActivity.current
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        if (activity?.isChangingConfigurations != true) { vm.end(); if (state.live) endButton() }
    }
    DisposableEffect(Unit) { onDispose { if (activity?.isChangingConfigurations != true && vm.state.value.live) endButton() } }
    BackHandler(enabled = state.live && tools.approval == null) { endButton() }

    // The agent's card and the live session's card share the place above the bar; only one asks at a time.
    val allowChat = rememberAllow(state.approval, vm::answer, vm::notificationsOff)
    val allowLive = rememberAllow(tools.approval, voice::answer, vm::notificationsOff)
    val chatAsks = state.approval != null
    ConversationScreen(
        state.copy(approval = state.approval ?: tools.approval),
        checkingVoice = checking,
        onSend = vm::send,
        onMic = onMic,
        // After a Cancel the notice never shows again; a long press brings it back.
        onMicLong = { voice.askAgain(); onMic() },
        onStop = vm::stop,
        onNew = vm::newConversation,
        onAllow = if (chatAsks) allowChat else allowLive,
        onDeny = { if (chatAsks) vm.answer(false) else voice.answer(false) },
        onOpenNote = onOpenNote,
        onOpenTasks = onOpenTasks,
        feedback = FeedbackActions(vm::thumbsUp, vm::thumbsDown, vm::why),
        top = { ModelMissingBanner(Modifier.padding(horizontal = 16.dp)) },
        liveBar = if (state.live) LiveBarState(if (agora.isStarting) "Connecting…" else agora.agentStateLabel, agora.isStarting, agora.micRequestedEnabled) else null,
        onToggleMic = session::toggleMicrophone,
        onEndLive = endButton,
        askingConsent = asking,
        onConsent = { yes ->
            asking = false
            voice.consent(yes)
            if (yes) goLive() else listen()
        },
    )
}

/** Ends Agora's session, also one still connecting: Agora ignores an end while it starts. */
private fun AgoraSession.endSoon() {
    viewModelScope.launch {
        uiState.first { !it.isStarting }
        endConversation()
    }
}

/** Day 26: the thumbs under each answer, by the exchange's id. */
class FeedbackActions(
    val onUp: (Int) -> Unit = {},
    val onDown: (Int) -> Unit = {},
    val onWhy: (Int, FeedbackReason) -> Unit = { _, _ -> },
)

/** The message bar during a live session. [label]: what the agent is doing. */
@Immutable
data class LiveBarState(val label: String, val connecting: Boolean, val micOn: Boolean)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConversationScreen(
    state: ConversationState,
    checkingVoice: Boolean,
    onSend: (String) -> Unit,
    onMic: () -> Unit,
    onMicLong: () -> Unit,
    onStop: () -> Unit,
    onNew: () -> Unit,
    onAllow: () -> Unit,
    onDeny: () -> Unit,
    onOpenNote: (id: Long, quote: String) -> Unit,
    onOpenTasks: () -> Unit,
    feedback: FeedbackActions = FeedbackActions(),
    top: @Composable () -> Unit = {}, // the meaning model's card, while it's missing
    liveBar: LiveBarState? = null,
    onToggleMic: () -> Unit = {},
    onEndLive: () -> Unit = {},
    askingConsent: Boolean = false,
    onConsent: (Boolean) -> Unit = {},
) {
    var text by rememberSaveable { mutableStateOf("") }
    val send = { if (text.isNotBlank() && !state.running) { onSend(text); text = "" } }
    BackHandler(enabled = state.approval != null) {} // the card waits for a choice

    val list = rememberLazyListState()
    val last = state.items.lastOrNull()
    val progress = when (last) {
        is Item.Exchange -> last.steps.size + last.plan.size + (if (last.end != null) 1 else 0)
        is Item.Live -> last.lines.size + last.happened.size + (last.lines.lastOrNull()?.text?.length ?: 0) // grows as words come in
        else -> 0
    }
    LaunchedEffect(state.items.size, progress) { if (state.items.isNotEmpty()) list.animateScrollToItem(state.items.size - 1) }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text("Vysio", fontWeight = FontWeight.Bold) },
                actions = {
                    if (state.items.isNotEmpty()) {
                        IconButton(onClick = onNew, enabled = !state.running && !state.live) {
                            Icon(VysioIcons.Add, contentDescription = "New conversation")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).imePadding()) {
            top()
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (state.items.isEmpty()) {
                    Empty(onSend, Modifier.align(Alignment.Center).padding(24.dp))
                } else {
                    LazyColumn(
                        Modifier.fillMaxSize(),
                        state = list,
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(state.items, key = { it.id }) { item ->
                            Box(Modifier.animateItem().enterAnimation()) {
                                when (item) {
                                    is Item.Exchange -> ExchangeView(item, onOpenNote, onOpenTasks, feedback)
                                    is Item.Live -> LiveView(item)
                                    is Item.Notice -> Notice(item.text)
                                }
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(visible = state.approval != null, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                state.approval?.let { ApprovalCard(it.text, onAllow, onDeny) }
            }
            AnimatedVisibility(visible = askingConsent, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                ConsentCard(onContinue = { onConsent(true) }, onCancel = { onConsent(false) })
            }
            if (liveBar != null) {
                LiveControls(liveBar, onToggleMic, onEndLive)
                return@Column
            }

            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Ask, or tell me what to do") },
                    shape = RoundedCornerShape(28.dp),
                    maxLines = 4,
                    enabled = !state.running,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { send() }),
                )
                MicButton(enabled = !state.running, checking = checkingVoice, onClick = onMic, onLongClick = onMicLong)
                if (state.running) {
                    // The way out of a run is never hidden.
                    FilledIconButton(
                        onClick = onStop,
                        modifier = Modifier.size(52.dp),
                        colors = IconButtonDefaults.filledIconButtonColors(containerColor = VysioColors.Orange),
                    ) { Icon(VysioIcons.Stop, contentDescription = "Stop") }
                } else {
                    FilledIconButton(onClick = send, enabled = text.isNotBlank(), modifier = Modifier.size(52.dp)) {
                        Icon(VysioIcons.Send, contentDescription = "Send")
                    }
                }
            }
        }
    }
}

/**
 * Google speech to text for one spoken message: Android listens, the agent works, Android reads the end out
 * loud. A new tap stops the old answer. Nothing is spoken from the background. Returns "start listening".
 */
@Composable
private fun rememberGoogleSpeech(reply: suspend (String) -> String, onNoRecognizer: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val voice = remember { TextToSpeech(context.applicationContext) {} }
    DisposableEffect(Unit) { onDispose { voice.shutdown() } }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { voice.stop() }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val heard = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (result.resultCode == Activity.RESULT_OK && heard != null) {
            scope.launch {
                val words = reply(heard)
                if (words.isNotBlank()) voice.speak(words, TextToSpeech.QUEUE_FLUSH, null, "vysio")
            }
        }
    }
    return {
        voice.stop()
        try {
            launcher.launch(
                Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(RecognizerIntent.EXTRA_PROMPT, "Ask Vysio"),
            )
        } catch (e: ActivityNotFoundException) {
            onNoRecognizer()
        }
    }
}

/** Tap: talk (live if it can, else Google). Long press: show the live notice again. Spins while the server is asked. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MicButton(enabled: Boolean, checking: Boolean, onClick: () -> Unit, onLongClick: () -> Unit) {
    val on = enabled && !checking
    Surface(
        shape = CircleShape,
        color = if (on) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
        modifier = Modifier.size(52.dp).clip(CircleShape)
            .combinedClickable(enabled = on, onClickLabel = "Speak", onLongClickLabel = "Ask about live voice again", onClick = onClick, onLongClick = onLongClick),
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (checking) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
            else Icon(VysioIcons.Mic, contentDescription = "Speak", tint = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = if (on) 1f else 0.38f))
        }
    }
}

@Composable
private fun Empty(onSend: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(VysioIcons.Assistant, contentDescription = null, tint = VysioColors.Violet, modifier = Modifier.size(40.dp))
        Text("Ask me anything, or give me a job.", style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(
            "Type, or tap the microphone and speak. I answer from your notes and show which ones I read. " +
                "I ask before I add a task, set a reminder or remember something, and you'll see what really changed.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
            examples.forEach { m -> SuggestionChip(onClick = { onSend(m) }, label = { Text(m) }) }
        }
    }
}

/** A message, the plan, the steps (folded to one line), and the end: an answer with its notes, or a stop. */
@Composable
private fun ExchangeView(e: Item.Exchange, onOpenNote: (Long, String) -> Unit, onOpenTasks: () -> Unit, feedback: FeedbackActions) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        UserBubble(e.said, e.spoken)
        if (e.plan.isNotEmpty()) PlanCard(e.plan)
        Steps(e.steps)
        if (e.end == null) LinearProgressIndicator(Modifier.fillMaxWidth().clip(CircleShape))
        when (val end = e.end) {
            is Step.Answer -> {
                ReplyBubble(end.text.ifBlank { NO_ANSWER })
                val sources = sourcesOf(e.steps)
                if (sources.isNotEmpty()) {
                    Text("Notes I read:", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    sources.forEach { SourceRow(it) { onOpenNote(it.noteId, it.text) } }
                }
                sentLine(piecesSent(e.steps))?.let { Small(it) }
                if (end.changes.isNotEmpty()) Changes(end.changes, onOpenTasks)
                if (end.steps > 1) Small(usageLine(end.steps, end.tokens))
                FeedbackRow(e.feedback, { feedback.onUp(e.id) }, { feedback.onDown(e.id) }, { feedback.onWhy(e.id, it) })
            }
            is Step.Stopped -> {
                Amber("Stopped", end.why)
                Changes(end.changes, onOpenTasks)
            }
            else -> Unit
        }
    }
}

/** Folded: the latest row and any failures. Tap to see every step. */
@Composable
private fun Steps(steps: List<Step>) {
    if (steps.isEmpty()) return
    var open by rememberSaveable { mutableStateOf(false) }
    val rows = if (open) steps.mapNotNull(::stepLine) else foldedSteps(steps)
    val hidden = steps.mapNotNull(::stepLine).size - rows.size
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { open = !open }.animateContentSize().padding(4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        rows.forEach { StepRow(it) }
        if (hidden > 0) Small(moreSteps(hidden))
    }
}

@Composable
private fun StepRow(row: StepLine) {
    if (row.failed) return Amber(row.text, row.reason, row.icon.vector())
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(row.icon.vector(), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        Text(row.text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun StepIcon.vector(): ImageVector = when (this) {
    StepIcon.SEARCH -> VysioIcons.Search
    StepIcon.TASKS -> VysioIcons.Tasks
    StepIcon.REMINDER -> VysioIcons.Event
    StepIcon.PLAN -> VysioIcons.Lightbulb
    StepIcon.MEMORY -> VysioIcons.Memory
    StepIcon.OTHER -> VysioIcons.Sparkle
}

/** The model's plan. Nothing ticks itself off: the steps below say what really ran. */
@Composable
private fun PlanCard(plan: List<String>) {
    GlassCard(Modifier.fillMaxWidth()) {
        Text("Plan", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        plan.forEach { step ->
            Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(VysioIcons.Circle, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                Text(step, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/** From the code's record, not the model's words. */
@Composable
private fun Changes(changes: List<String>, onOpenTasks: () -> Unit) {
    GlassCard(Modifier.fillMaxWidth()) {
        Text("What really changed", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        changeLines(changes).forEach { line ->
            Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                if (changes.isNotEmpty()) Icon(VysioIcons.Check, contentDescription = null, tint = VysioColors.Teal, modifier = Modifier.size(18.dp))
                Text(line, style = MaterialTheme.typography.bodyMedium)
            }
        }
        if (changes.isNotEmpty()) TextButton(onClick = onOpenTasks, modifier = Modifier.align(Alignment.End)) { Text("Open Tasks") }
    }
}

/** A live session, written like the chat as it's said: you on the right, Vysio on the left, then what it did here. */
@Composable
private fun LiveView(live: Item.Live) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(if (live.active) VysioColors.Pink else MaterialTheme.colorScheme.outline))
            Text(if (live.active) "Live" else "Live session", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
        if (live.active && live.lines.isEmpty()) Small("Say something…")
        live.lines.forEach { line ->
            Box(Modifier.alpha(if (line.final) 1f else 0.6f)) { // still being said
                if (line.fromUser) UserBubble(line.text, spoken = true) else ReplyBubble(line.text)
            }
        }
        if (live.happened.isNotEmpty()) {
            GlassCard(Modifier.fillMaxWidth()) {
                Text("What happened", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                live.happened.forEach { line ->
                    Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (line.failed) VysioIcons.Warning else VysioIcons.Check,
                            contentDescription = null,
                            tint = if (line.failed) VysioColors.Orange else VysioColors.Teal,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(line.text, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

/** In place of the message bar while live: what the agent is doing, mute, and End. */
@Composable
private fun LiveControls(bar: LiveBarState, onToggleMic: () -> Unit, onEnd: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.weight(1f).height(52.dp)) {
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                if (bar.connecting) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                else Box(Modifier.size(10.dp).clip(CircleShape).background(VysioColors.Pink))
                Text(if (bar.micOn || bar.connecting) bar.label else "Muted", style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        FilledIconButton(
            onClick = onToggleMic,
            enabled = !bar.connecting,
            modifier = Modifier.size(52.dp),
            colors = IconButtonDefaults.filledIconButtonColors(containerColor = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer),
        ) {
            Icon(if (bar.micOn) VysioIcons.Mic else VysioIcons.MicOff, contentDescription = if (bar.micOn) "Mute" else "Unmute")
        }
        // The way out of a live session is never hidden, also while it connects.
        FilledIconButton(
            onClick = onEnd,
            modifier = Modifier.size(52.dp),
            colors = IconButtonDefaults.filledIconButtonColors(containerColor = VysioColors.Orange),
        ) { Icon(VysioIcons.Stop, contentDescription = "End live session") }
    }
}

/** Before the first live session, above the bar: where the voice goes. Cancel uses Google speech instead. */
@Composable
private fun ConsentCard(onContinue: () -> Unit, onCancel: () -> Unit) {
    GlassCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(VysioIcons.Mic, contentDescription = null, tint = VysioColors.Violet, modifier = Modifier.size(24.dp))
            Text(AGORA_NOTICE, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        }
        Row(Modifier.align(Alignment.End).padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onCancel) { Text("Cancel") }
            Button(onClick = onContinue) { Text("Continue") }
        }
    }
}

@Composable
private fun UserBubble(text: String, spoken: Boolean) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
        Surface(
            shape = RoundedCornerShape(20.dp, 20.dp, 4.dp, 20.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.widthIn(max = 300.dp),
        ) {
            Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (spoken) Icon(VysioIcons.Mic, contentDescription = "Spoken", modifier = Modifier.size(16.dp))
                Text(text, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

@Composable
private fun ReplyBubble(text: String) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
        Surface(
            shape = RoundedCornerShape(20.dp, 20.dp, 20.dp, 4.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.92f),
            modifier = Modifier.widthIn(max = 320.dp),
        ) {
            Text(text, Modifier.padding(horizontal = 14.dp, vertical = 10.dp), style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun SourceRow(source: NoteSource, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.9f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(source.title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                source.date?.let { Text(it.pretty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            Text("“${source.text}”", style = MaterialTheme.typography.bodyMedium, fontStyle = FontStyle.Italic, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun Small(text: String) {
    Text(text, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** A failed step or a stop: amber, with the reason. Never hidden. */
@Composable
private fun Amber(text: String, reason: String?, icon: ImageVector = VysioIcons.Warning) {
    Surface(shape = RoundedCornerShape(16.dp), color = VysioColors.Gold.copy(alpha = 0.28f), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = VysioColors.Orange, modifier = Modifier.size(20.dp))
            Column {
                Text(text, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                reason?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
    }
}

@Composable
private fun Notice(text: String) {
    Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(VysioIcons.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

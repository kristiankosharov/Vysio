package com.vysio.ui.assistant

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.vysio.domain.model.ToolRun
import com.vysio.ui.components.GlassCard
import com.vysio.ui.components.VysioIcons
import com.vysio.ui.components.enterAnimation
import com.vysio.ui.components.pretty
import com.vysio.ui.theme.VysioColors

/** Owns the notification permission: asked on Android 13+ the first time a reminder is allowed. */
@Composable
fun AssistantRoute(
    onBack: () -> Unit,
    onOpenTasks: () -> Unit,
    onOpenNote: (id: Long, quote: String) -> Unit,
    vm: AssistantViewModel = hiltViewModel(),
) {
    val state by vm.state
    val context = LocalContext.current
    var askedForNotifications by rememberSaveable { mutableStateOf(false) }
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) vm.notificationsOff()
    }
    val allow = {
        val reminder = state.approval?.isReminder == true
        vm.answer(true)
        if (reminder && !NotificationManagerCompat.from(context).areNotificationsEnabled()) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !askedForNotifications) {
                askedForNotifications = true
                askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                vm.notificationsOff()
            }
        }
    }
    AssistantScreen(
        state,
        onBack = onBack,
        onOpenTasks = onOpenTasks,
        onOpenNote = onOpenNote,
        onSend = vm::send,
        onRetry = vm::retry,
        onAllow = allow,
        onDeny = { vm.answer(false) },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssistantScreen(
    state: AssistantState,
    onBack: () -> Unit,
    onOpenTasks: () -> Unit,
    onOpenNote: (id: Long, quote: String) -> Unit,
    onSend: (String) -> Unit,
    onRetry: () -> Unit,
    onAllow: () -> Unit,
    onDeny: () -> Unit,
) {
    var text by rememberSaveable { mutableStateOf("") }
    // A message that got no reply goes back in the field, so it isn't typed twice.
    LaunchedEffect(state.failed) { state.failed?.let { if (text.isBlank()) text = it.message } }
    val busy = state.working != null
    val send = { if (text.isNotBlank() && !busy) { onSend(text); text = "" } }
    // The card waits for a choice: Back doesn't dismiss it.
    BackHandler(enabled = state.approval != null) {}

    val list = rememberLazyListState()
    val count = state.items.size + (if (busy) 1 else 0) + (if (state.failed != null) 1 else 0)
    val ranSoFar = state.working?.ran?.size ?: 0
    LaunchedEffect(count, ranSoFar) { if (count > 0) list.animateScrollToItem(count - 1) }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text("Ask", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(VysioIcons.Back, contentDescription = "Back") } },
                actions = { IconButton(onClick = onOpenTasks) { Icon(VysioIcons.Tasks, contentDescription = "Tasks") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).imePadding()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (count == 0) {
                    EmptyChat(onSend, Modifier.align(Alignment.Center).padding(24.dp))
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
                                    is ChatItem.User -> UserBubble(item.text)
                                    is ChatItem.Ran -> RanLine(item.run)
                                    is ChatItem.Reply -> Reply(item, onOpenNote)
                                    is ChatItem.Notice -> NoticeCard(item.text)
                                }
                            }
                        }
                        state.working?.let { working ->
                            item(key = "working") {
                                Column(Modifier.animateItem(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    UserBubble(working.message)
                                    working.ran.forEach { RanLine(it) }
                                    LinearProgressIndicator(Modifier.fillMaxWidth().clip(CircleShape))
                                }
                            }
                        }
                        state.failed?.let { failed ->
                            item(key = "failed") {
                                Column(Modifier.animateItem().enterAnimation(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    UserBubble(failed.message)
                                    failed.ran.forEach { RanLine(it) }
                                    GlassCard {
                                        Text(failureLine(failed.error), style = MaterialTheme.typography.bodyMedium)
                                        TextButton(onClick = { text = ""; onRetry() }, modifier = Modifier.align(Alignment.End)) {
                                            Text("Try again")
                                        }
                                    }
                                    SentLine(piecesSent(failed.ran))
                                }
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = state.approval != null,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                state.approval?.let { ApprovalCard(it.text, onAllow, onDeny) }
            }

            Row(
                Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Ask your notes, or ask me to do something") },
                    shape = RoundedCornerShape(28.dp),
                    maxLines = 4,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { send() }),
                )
                FilledIconButton(onClick = send, enabled = text.isNotBlank() && !busy, modifier = Modifier.size(52.dp)) {
                    Icon(VysioIcons.Send, contentDescription = "Send")
                }
            }
        }
    }
}

/** Above the text field until the user chooses: nothing changes without a tap on Allow. */
@Composable
private fun ApprovalCard(text: String, onAllow: () -> Unit, onDeny: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        shadowElevation = 6.dp,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Row(Modifier.align(Alignment.End), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onDeny) { Text("Don't allow") }
                Button(onClick = onAllow) { Text("Allow") }
            }
        }
    }
}

@Composable
private fun EmptyChat(onSend: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(VysioIcons.Assistant, contentDescription = null, tint = VysioColors.Violet, modifier = Modifier.size(40.dp))
        Text("Ask anything your notes know.", style = MaterialTheme.typography.titleMedium)
        Text(
            "I answer from your notes and show which ones I read. I can also add tasks and set reminders, " +
                "and I ask before I change anything.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
            exampleMessages.forEach { m -> SuggestionChip(onClick = { onSend(m) }, label = { Text(m) }) }
        }
    }
}

@Composable
private fun UserBubble(text: String) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
        Surface(
            shape = RoundedCornerShape(20.dp, 20.dp, 4.dp, 20.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.widthIn(max = 300.dp),
        ) {
            Text(text, Modifier.padding(horizontal = 14.dp, vertical = 10.dp), style = MaterialTheme.typography.bodyLarge)
        }
    }
}

/** The reply, the notes it came from (tap one to open it), and how much was sent to Gemini. */
@Composable
private fun Reply(reply: ChatItem.Reply, onOpenNote: (Long, String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ReplyBubble(reply.text)
        if (reply.sources.isNotEmpty()) {
            Text("Notes I read:", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            reply.sources.forEach { SourceRow(it) { onOpenNote(it.noteId, it.text) } }
        }
        SentLine(reply.sent)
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
            Text(
                "“${source.text}”",
                style = MaterialTheme.typography.bodyMedium,
                fontStyle = FontStyle.Italic,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SentLine(sent: Int) {
    sentLine(sent)?.let {
        Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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

/** Small and grey: what ran between the message and the reply. */
@Composable
private fun RanLine(run: ToolRun) {
    Text(
        ranLine(run),
        Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun NoticeCard(text: String) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(VysioIcons.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

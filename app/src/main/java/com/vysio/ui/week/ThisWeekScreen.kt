package com.vysio.ui.week

import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.Surface
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxWidth as fill
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.vysio.BuildConfig
import com.vysio.data.model.Note
import com.vysio.domain.model.ActionKind
import com.vysio.domain.model.Block
import com.vysio.domain.model.Screen
import com.vysio.ui.components.ApprovalCard
import com.vysio.ui.components.FeedbackRow
import com.vysio.ui.components.GlassCard
import com.vysio.ui.components.VysioIcons
import com.vysio.ui.components.rememberAllow
import com.vysio.ui.theme.VysioColors

@Composable
fun ThisWeekRoute(onBack: () -> Unit, onOpenNote: (Long) -> Unit, vm: ThisWeekViewModel = hiltViewModel()) {
    val state by vm.state
    val allow = rememberAllow(state.approval, vm::answer, vm::notificationsOff)
    ThisWeekScreen(
        state,
        onBack = onBack,
        onAsk = vm::ask,
        onOpenNote = onOpenNote,
        onAction = vm::onAction,
        onAllow = allow,
        onDeny = { vm.answer(false) },
        onUp = vm::thumbsUp,
        onDown = vm::thumbsDown,
        onWhy = vm::why,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThisWeekScreen(
    state: WeekState,
    onBack: () -> Unit,
    onAsk: (String) -> Unit,
    onOpenNote: (Long) -> Unit,
    onAction: (Block.Action) -> Unit,
    onAllow: () -> Unit,
    onDeny: () -> Unit,
    onUp: () -> Unit,
    onDown: () -> Unit,
    onWhy: (com.vysio.data.model.FeedbackReason) -> Unit,
) {
    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("This week", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Vysio designs the screen. Every amount and date is from your notes.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = { IconButton(onClick = onBack) { Icon(VysioIcons.Back, contentDescription = "Back") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
        // The Allow card, then what the button did, both where the thumb is.
        bottomBar = {
            val approval = state.approval
            when {
                approval != null -> ApprovalCard(approval.text, onAllow, onDeny)
                state.message != null -> Surface(color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        state.message,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.navigationBarsPadding().padding(horizontal = 20.dp, vertical = 14.dp),
                    )
                }
            }
        },
    ) { padding ->
        // The field's text stays here, so typing never waits for the ViewModel. A chip's request fills it in.
        var text by rememberSaveable { mutableStateOf(state.request) }
        LaunchedEffect(state.request) { if (state.request.isNotEmpty()) text = state.request }
        Column(
            Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text("What do you need?") },
                leadingIcon = { Icon(VysioIcons.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(28.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onAsk(text) }),
                modifier = Modifier.fillMaxWidth(),
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                weekSuggestions.forEach { (label, request) -> SuggestionChip(onClick = { onAsk(request) }, label = { Text(label) }) }
            }
            AnimatedContent(
                targetState = state.phase,
                contentKey = { it::class },
                transitionSpec = { fadeIn(tween(400)) togetherWith fadeOut(tween(150)) },
                label = "week",
            ) { phase ->
                when (phase) {
                    WeekPhase.Idle -> Text(
                        "Ask for a screen, or tap a suggestion.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    WeekPhase.Loading -> Skeleton()
                    is WeekPhase.Shown -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        GeneratedScreen(phase.designed.screen, onOpenNote, onAction)
                        FeedbackRow(state.feedback, onUp, onDown, onWhy)
                        if (BuildConfig.DEBUG) droppedLine(phase.designed.screen.dropped)?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    is WeekPhase.Fallback -> PlainNotes(phase.why, state.notes, onOpenNote)
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** A when over the blocks, one small composable each. Change a card here and every designed screen gets it. */
@Composable
fun GeneratedScreen(screen: Screen, onOpenNote: (Long) -> Unit, onAction: (Block.Action) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        for (block in screen.blocks) {
            when (block) {
                is Block.Heading -> Text(block.text, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                is Block.Line -> Text(block.text, style = MaterialTheme.typography.bodyLarge)
                is Block.Bill -> BillCard(block, onOpenNote)
                is Block.Checklist -> ChecklistCard(block)
                is Block.NoteLink -> AssistChip(onClick = { onOpenNote(block.noteId) }, label = { Text(block.label) }, leadingIcon = { Icon(VysioIcons.Notes, null, Modifier.size(18.dp)) })
                is Block.Countdown -> CountdownCard(block, onOpenNote)
                // Same approval as Day 19: a tap asks first, then Vysio's own tool does the work.
                is Block.Action -> FilledTonalButton(onClick = { onAction(block) }) {
                    Icon(if (block.kind == ActionKind.REMIND_DAY_BEFORE) VysioIcons.Bell else VysioIcons.Tasks, null, Modifier.size(18.dp))
                    Text(block.label, Modifier.padding(start = 8.dp))
                }
            }
        }
    }
}

@Composable
private fun BillCard(bill: Block.Bill, onOpenNote: (Long) -> Unit) {
    GlassCard(Modifier.fillMaxWidth(), onClick = { onOpenNote(bill.noteId) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(bill.label, style = MaterialTheme.typography.titleMedium)
                Text(dueLine(bill.due), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(money(bill.amount), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun CountdownCard(c: Block.Countdown, onOpenNote: (Long) -> Unit) {
    GlassCard(Modifier.fillMaxWidth(), onClick = { onOpenNote(c.noteId) }) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(
                Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)).background(VysioColors.Violet.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(if (c.days <= 1) "!" else "${c.days}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = VysioColors.Violet)
            }
            Column {
                Text(c.label, style = MaterialTheme.typography.titleMedium)
                Text("${daysLeft(c.days)} · ${countdownDate(c.date)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun ChecklistCard(list: Block.Checklist) {
    val done = remember(list) { mutableStateMapOf<Int, Boolean>() }
    GlassCard(Modifier.fillMaxWidth()) {
        Text(list.title, style = MaterialTheme.typography.titleMedium)
        list.items.forEachIndexed { i, item ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = done[i] == true, onCheckedChange = { done[i] = it })
                Text(item)
            }
        }
    }
}

/** Heading-shaped and two card-shaped blocks, pulsing while the model designs. */
@Composable
private fun Skeleton() {
    val pulse by rememberInfiniteTransition(label = "skeleton").animateFloat(0.35f, 0.8f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "alpha")
    val shade = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    Column(Modifier.alpha(pulse), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.fill(0.6f).height(28.dp).clip(RoundedCornerShape(8.dp)).background(shade))
        repeat(2) { Box(Modifier.fillMaxWidth().height(76.dp).clip(RoundedCornerShape(24.dp)).background(shade)) }
    }
}

/** The fixed fallback: the model was offline, slow, over budget or garbled. */
@Composable
private fun PlainNotes(why: String, notes: List<Note>, onOpenNote: (Long) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Showing your notes instead. $why", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        notes.take(20).forEach { n ->
            GlassCard(Modifier.fillMaxWidth(), onClick = { onOpenNote(n.id) }) {
                Text(n.title, style = MaterialTheme.typography.titleMedium)
                val detail = listOfNotNull(n.date?.let(::countdownDate), n.amount?.let(::money)).joinToString(" · ")
                if (detail.isNotEmpty()) Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

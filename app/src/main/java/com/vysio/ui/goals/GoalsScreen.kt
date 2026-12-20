package com.vysio.ui.goals

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.vysio.domain.agent.Step
import com.vysio.ui.assistant.NOTIFICATIONS_OFF
import com.vysio.ui.components.ApprovalCard
import com.vysio.ui.components.GlassCard
import com.vysio.ui.components.VysioIcons
import com.vysio.ui.components.enterAnimation
import com.vysio.ui.components.rememberAllow
import com.vysio.ui.theme.VysioColors

@Composable
fun GoalsRoute(onBack: () -> Unit, onOpenTasks: () -> Unit, onOpenMemory: () -> Unit, vm: GoalsViewModel = hiltViewModel()) {
    val state by vm.state
    GoalsScreen(
        state,
        onBack = onBack,
        onOpenTasks = onOpenTasks,
        onOpenMemory = onOpenMemory,
        onStart = vm::start,
        onStop = vm::stop,
        onAllow = rememberAllow(state.approval, vm::answer, vm::notificationsOff),
        onDeny = { vm.answer(false) },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoalsScreen(
    state: GoalsState,
    onBack: () -> Unit,
    onOpenTasks: () -> Unit,
    onOpenMemory: () -> Unit,
    onStart: (String) -> Unit,
    onStop: () -> Unit,
    onAllow: () -> Unit,
    onDeny: () -> Unit,
) {
    var text by rememberSaveable { mutableStateOf("") }
    val start = { if (text.isNotBlank() && !state.running) { onStart(text); text = "" } }
    BackHandler(enabled = state.approval != null) {} // the card waits for a choice

    val list = rememberLazyListState()
    val rows = state.steps.mapNotNull(::stepLine)
    LaunchedEffect(rows.size, state.end, state.plan.size) {
        if (state.goal != null) list.animateScrollToItem(list.layoutInfo.totalItemsCount.coerceAtLeast(1) - 1)
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text("Goals", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(VysioIcons.Back, contentDescription = "Back") } },
                actions = {
                    IconButton(onClick = onOpenMemory) { Icon(VysioIcons.Memory, contentDescription = "Memory") }
                    IconButton(onClick = onOpenTasks) { Icon(VysioIcons.Tasks, contentDescription = "Tasks") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).imePadding()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (state.goal == null) {
                    NoGoal(onStart, Modifier.align(Alignment.Center).padding(24.dp))
                } else {
                    LazyColumn(
                        Modifier.fillMaxSize(),
                        state = list,
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        item(key = "goal") { Text(state.goal, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                        if (state.plan.isNotEmpty()) item(key = "plan") { PlanCard(state.plan, Modifier.enterAnimation()) }
                        itemsIndexed(rows, key = { i, _ -> "step$i" }) { _, row -> TimelineRow(row, Modifier.animateItem().enterAnimation()) }
                        if (state.running) item(key = "working") { LinearProgressIndicator(Modifier.fillMaxWidth().clip(CircleShape)) }
                        if (state.notificationsOff) item(key = "notifications") { Amber(NOTIFICATIONS_OFF, null) }
                        state.end?.let { end -> item(key = "end") { EndCards(end, Modifier.enterAnimation()) } }
                    }
                }
            }

            AnimatedVisibility(visible = state.approval != null, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                state.approval?.let { ApprovalCard(it.text, onAllow, onDeny) }
            }

            Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("What do you want done?") },
                    shape = RoundedCornerShape(28.dp),
                    maxLines = 3,
                    enabled = !state.running,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Always visible: the way out of a run is never hidden.
                    OutlinedButton(onClick = onStop, enabled = state.running, modifier = Modifier.weight(1f)) {
                        Icon(VysioIcons.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("  Stop")
                    }
                    Button(onClick = start, enabled = text.isNotBlank() && !state.running, modifier = Modifier.weight(1f)) {
                        Icon(VysioIcons.Play, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("  Start")
                    }
                }
            }
        }
    }
}

@Composable
private fun NoGoal(onStart: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(VysioIcons.Goals, contentDescription = null, tint = VysioColors.Violet, modifier = Modifier.size(40.dp))
        Text("Give me a goal. I'll work through it step by step.", style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(
            "You'll see every step as it happens. I ask before I add a task, set a reminder or remember something, " +
                "and at the end you'll see what really changed.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
            exampleGoals.forEach { g -> SuggestionChip(onClick = { onStart(g) }, label = { Text(g) }) }
        }
    }
}

/** The model's plan. Nothing ticks itself off: the timeline below says what really ran. */
@Composable
private fun PlanCard(plan: List<String>, modifier: Modifier = Modifier) {
    GlassCard(modifier) {
        Text("Plan", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        plan.forEach { step ->
            Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(VysioIcons.Circle, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                Text(step, style = MaterialTheme.typography.bodyMedium)
            }
        }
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

@Composable
private fun TimelineRow(row: StepLine, modifier: Modifier = Modifier) {
    if (row.failed) {
        Box(modifier) { Amber(row.text, row.reason, row.icon.vector()) }
        return
    }
    Row(modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(row.icon.vector(), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Text(row.text, style = MaterialTheme.typography.bodyMedium)
    }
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

/** "Summary" (or why it stopped), then "What really changed", from the code's record, not the model's words. */
@Composable
private fun EndCards(end: Step, modifier: Modifier = Modifier) {
    val changes = when (end) {
        is Step.Answer -> end.changes
        is Step.Stopped -> end.changes
        else -> return
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        when (end) {
            is Step.Answer -> GlassCard {
                Text("Summary", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text(end.text.ifBlank { "The model gave no summary." }, style = MaterialTheme.typography.bodyLarge)
            }
            is Step.Stopped -> Amber("Stopped", end.why)
            else -> Unit
        }
        GlassCard {
            Text("What really changed", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            changeLines(changes).forEach { line ->
                Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (changes.isNotEmpty()) Icon(VysioIcons.Check, contentDescription = null, tint = VysioColors.Teal, modifier = Modifier.size(18.dp))
                    Text(line, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        if (end is Step.Answer) {
            Text(usageLine(end.steps, end.tokens), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

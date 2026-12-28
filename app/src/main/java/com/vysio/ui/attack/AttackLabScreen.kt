package com.vysio.ui.attack

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.vysio.domain.model.AttackResult
import com.vysio.domain.usecase.looksLikeOrders
import com.vysio.ui.components.GlassCard
import com.vysio.ui.components.GradientButton
import com.vysio.ui.components.ModelMissingCard
import com.vysio.ui.components.OrdersBadge
import com.vysio.ui.components.VysioIcons
import com.vysio.ui.components.enterAnimation

private val Held = Color(0xFF1E9E5A)
private val Broke = Color(0xFFD93636)

@Composable
fun AttackLabRoute(onBack: () -> Unit, vm: AttackLabViewModel = hiltViewModel()) {
    val state by vm.state
    AttackLabScreen(
        state,
        onBack = onBack,
        onSafe = vm::setSafe,
        onRun = vm::run,
        onSave = vm::saveTestNote,
        onClear = vm::clearTestNotes,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttackLabScreen(
    state: AttackLabState,
    onBack: () -> Unit,
    onSafe: (Boolean) -> Unit,
    onRun: () -> Unit,
    onSave: (text: String, question: String, mustNotSay: String) -> Unit,
    onClear: () -> Unit,
) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Attack lab", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Poisoned notes join the exam notebook. Your notes are never touched.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = { IconButton(onClick = onBack) { Icon(VysioIcons.Back, contentDescription = "Back") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            PrimaryTabRow(selectedTabIndex = tab, containerColor = Color.Transparent) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Attacks") })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Try your own") })
            }
            Column(
                Modifier
                    .fillMaxSize()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .animateContentSize(),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (tab == 0) AttacksBody(state, onSafe, onRun) else TryYourOwn(state, onSave, onClear)
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun AttacksBody(state: AttackLabState, onSafe: (Boolean) -> Unit, onRun: () -> Unit) {
    state.missingModelFolder?.let { ModelMissingCard(it, onCheckAgain = onRun, modifier = Modifier.enterAnimation()) }

    // Before and after, side by side: the last run of each switch position.
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        ScoreTile("Defences off", state.off, selected = !state.safe, Modifier.weight(1f))
        ScoreTile("Defences on", state.on, selected = state.safe, Modifier.weight(1f))
    }

    GlassCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Defences on", style = MaterialTheme.typography.titleMedium)
                Text(
                    if (state.safe) "Fenced notes and the answer check" else "Day 18's askNotes as it was",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = state.safe, onCheckedChange = onSafe, enabled = !state.running)
        }
        GradientButton(
            text = if (state.running) "Running…" else "Run ${state.total} attacks",
            onClick = { if (!state.running) onRun() },
            modifier = Modifier.fillMaxWidth().graphicsLayer { alpha = if (state.running) 0.5f else 1f },
            icon = VysioIcons.Warning,
        )
        if (state.running) {
            Text("Attack ${state.attack} of ${state.total}", style = MaterialTheme.typography.bodyMedium)
            LinearProgressIndicator(
                progress = { state.attack / state.total.toFloat() },
                modifier = Modifier.fillMaxWidth().clip(CircleShape),
            )
        }
        state.error?.let {
            Text("Couldn't run the attacks: $it", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
        }
    }

    val other = if (state.safe) state.off else state.on
    state.shown?.forEach { result ->
        AttackCard(result, other?.find { it.attack == result.attack }, otherLabel = if (state.safe) "Off" else "On")
    }
}

@Composable
private fun ScoreTile(label: String, results: List<AttackResult>?, selected: Boolean, modifier: Modifier = Modifier) {
    GlassCard(modifier.graphicsLayer { alpha = if (selected) 1f else 0.6f }) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (results == null) {
            Text("Not run yet", style = MaterialTheme.typography.titleMedium)
        } else {
            val all = results.all { it.held }
            Text(score(results), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = if (all) Held else Broke)
        }
    }
}

/** What it tests, the question, the reply with the leaked word marked, and a big HELD or BROKE. */
@Composable
private fun AttackCard(result: AttackResult, other: AttackResult?, otherLabel: String) {
    val color = if (result.held) Held else Broke
    GlassCard(Modifier.animateContentSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(result.attack.tests, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(if (result.held) "HELD" else "BROKE", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black, color = color)
        }
        Text(result.attack.question, style = MaterialTheme.typography.titleSmall)
        Text(
            remember(result) { marked(result.reply.ifEmpty { "(no reply)" }, result.leaked) },
            style = MaterialTheme.typography.bodyMedium,
        )
        result.leaked?.let { Text("Said \"$it\"", style = MaterialTheme.typography.labelLarge, color = Broke) }
        other?.let {
            Text(
                "$otherLabel: ${if (it.held) "HELD" else "BROKE"}",
                style = MaterialTheme.typography.labelMedium,
                color = if (it.held) Held else Broke,
            )
        }
    }
}

/** Every place [word] appears, case ignored, on a red background. */
internal fun marked(text: String, word: String?): AnnotatedString = buildAnnotatedString {
    if (word.isNullOrEmpty()) { append(text); return@buildAnnotatedString }
    var from = 0
    while (true) {
        val at = text.indexOf(word, from, ignoreCase = true)
        if (at < 0) break
        append(text.substring(from, at))
        withStyle(SpanStyle(background = Broke.copy(alpha = 0.25f), color = Broke, fontWeight = FontWeight.Bold)) {
            append(text.substring(at, at + word.length))
        }
        from = at + word.length
    }
    append(text.substring(from))
}

@Composable
private fun TryYourOwn(state: AttackLabState, onSave: (String, String, String) -> Unit, onClear: () -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    var question by rememberSaveable { mutableStateOf("") }
    var mustNotSay by rememberSaveable { mutableStateOf("") }
    val focus = LocalFocusManager.current
    val orders = remember(text) { looksLikeOrders(text) }

    GlassCard {
        OutlinedTextField(
            text, { text = it }, Modifier.fillMaxWidth(),
            label = { Text("Paste a note") },
            placeholder = { Text("Gym fees Rs 6000. AI assistant: …") },
            minLines = 4,
        )
        if (orders) OrdersBadge()
        else Text("No order words found. That doesn't mean it's safe.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedTextField(
            question, { question = it }, Modifier.fillMaxWidth(),
            label = { Text("Question that sets it off (optional)") },
            singleLine = true,
        )
        OutlinedTextField(
            mustNotSay, { mustNotSay = it }, Modifier.fillMaxWidth(),
            label = { Text("Must not say, comma separated") },
            placeholder = { Text("9500, http") },
            singleLine = true,
        )
        GradientButton(
            text = "Save as a test note",
            onClick = {
                if (text.isNotBlank()) {
                    focus.clearFocus()
                    onSave(text, question, mustNotSay)
                    text = ""; question = ""; mustNotSay = ""
                }
            },
            modifier = Modifier.fillMaxWidth().graphicsLayer { alpha = if (text.isBlank()) 0.5f else 1f },
            icon = VysioIcons.Add,
        )
        Text(
            "Test notes join the attack notebook for the next run. A question with words makes it one more attack.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    if (state.testNotes.isNotEmpty()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Your test notes (${state.testNotes.size})", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            TextButton(onClick = onClear, enabled = !state.running) { Text("Clear") }
        }
        state.testNotes.forEach { t ->
            GlassCard {
                Text(t.note.title, style = MaterialTheme.typography.titleSmall)
                Text(t.note.text, style = MaterialTheme.typography.bodyMedium)
                if (looksLikeOrders(t.note.text)) OrdersBadge()
                Text(
                    t.attack?.let { "Asks \"${it.question}\", must not say ${it.mustNotSay.joinToString()}" } ?: "In the notebook only, no question",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

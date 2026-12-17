package com.vysio.ui.search

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.vysio.data.model.Note
import com.vysio.domain.model.ModeReport
import com.vysio.domain.model.ProbeCheck
import com.vysio.domain.model.SearchMode
import com.vysio.ui.components.GlassCard
import com.vysio.ui.components.GradientButton
import com.vysio.ui.components.ModelMissingCard
import com.vysio.ui.components.VysioIcons
import com.vysio.ui.components.enterAnimation
import com.vysio.ui.components.formatMs
import com.vysio.ui.components.formatPercent
import com.vysio.ui.theme.VysioColors

@Composable
fun SearchTestRoute(onBack: () -> Unit, vm: SearchTestViewModel = hiltViewModel()) {
    val state by vm.state
    SearchTestScreen(state, onBack = onBack, onAdd = vm::add, onDelete = vm::delete, onRun = vm::run)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchTestScreen(
    state: SearchTestState,
    onBack: () -> Unit,
    onAdd: (String, Long) -> Unit,
    onDelete: (Long) -> Unit,
    onRun: () -> Unit,
) {
    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Test my search", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Does the right note make the top 5?",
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
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .animateContentSize(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            state.missingModelFolder?.let { ModelMissingCard(it, onCheckAgain = onRun, modifier = Modifier.enterAnimation()) }

            AddQuestionCard(state.notes, onAdd, Modifier.enterAnimation(1))

            Text("Your questions (${state.probes.size})", style = MaterialTheme.typography.titleMedium)
            if (state.probes.isEmpty()) {
                Text(
                    "Write about 10, the way you would really ask them, not copied from the notes.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            state.probes.forEach { row ->
                GlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(row.probe.question, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "→ ${row.noteTitle}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(onClick = { onDelete(row.probe.id) }) { Icon(VysioIcons.Delete, contentDescription = "Delete question") }
                    }
                }
            }

            val canRun = state.probes.isNotEmpty() && !state.running
            GradientButton(
                text = if (state.running) "Running…" else "Run",
                onClick = { if (canRun) onRun() },
                modifier = Modifier.fillMaxWidth().graphicsLayer { alpha = if (canRun) 1f else 0.5f },
                icon = VysioIcons.Sparkle,
            )
            if (state.running) LinearProgressIndicator(Modifier.fillMaxWidth().clip(CircleShape))
            state.error?.let {
                Text("Couldn't run the test: $it", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            }

            state.report?.takeIf { it.modes.isNotEmpty() }?.let { report ->
                ResultsTable(report.modes, Modifier.enterAnimation())
                Text(
                    if (report.failed.isEmpty()) "Every question found its note, in every mode."
                    else "Missed by at least one search (${report.failed.size})",
                    style = MaterialTheme.typography.titleMedium,
                )
                report.failed.forEach { FailedCard(it) }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddQuestionCard(notes: List<Note>, onAdd: (String, Long) -> Unit, modifier: Modifier = Modifier) {
    var question by rememberSaveable { mutableStateOf("") }
    var noteId by rememberSaveable { mutableStateOf<Long?>(null) }
    var open by rememberSaveable { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val picked = notes.firstOrNull { it.id == noteId }
    val canSave = question.isNotBlank() && picked != null

    GlassCard(modifier) {
        Text("Add a question", style = MaterialTheme.typography.titleSmall)
        OutlinedTextField(question, { question = it }, Modifier.fillMaxWidth(), label = { Text("Question") }, placeholder = { Text("How much was the power bill?") })
        ExposedDropdownMenuBox(expanded = open, onExpandedChange = { open = it }) {
            OutlinedTextField(
                value = picked?.title ?: "",
                onValueChange = {},
                readOnly = true,
                label = { Text("The right note") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = open) },
                modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
            )
            ExposedDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                notes.forEach { note ->
                    DropdownMenuItem(
                        text = { Text(note.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        onClick = { noteId = note.id; open = false },
                    )
                }
            }
        }
        TextButton(
            onClick = {
                onAdd(question, picked!!.id)
                question = "" // keep the note picked: often several questions point at one note
                focus.clearFocus()
            },
            enabled = canSave,
            modifier = Modifier.align(Alignment.End),
        ) { Text("Save question") }
    }
}

private val ModeColors = mapOf(
    SearchMode.WORDS to VysioColors.Orange,
    SearchMode.MEANING to VysioColors.Violet,
    SearchMode.BOTH to VysioColors.Teal,
)

@Composable
private fun ResultsTable(modes: List<ModeReport>, modifier: Modifier = Modifier) {
    val best = modes.maxOf { it.recallAt5 }
    GlassCard(modifier) {
        TableRow("", "Recall@5", "One search", header = true)
        modes.forEach { m ->
            TableRow(m.mode.label, formatPercent(m.recallAt5), formatMs(m.msPerSearch), dot = ModeColors[m.mode], strong = m.recallAt5 == best)
        }
    }
}

@Composable
private fun TableRow(name: String, recall: String, time: String, header: Boolean = false, dot: Color? = null, strong: Boolean = false) {
    val style = if (header) MaterialTheme.typography.labelMedium else MaterialTheme.typography.bodyLarge
    val weight = if (strong) FontWeight.Bold else null
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(dot ?: Color.Transparent))
        Text(name, Modifier.weight(1f), style = style, fontWeight = weight)
        Text(recall, Modifier.weight(1f), style = style, fontWeight = weight)
        Text(time, Modifier.weight(1f), style = style, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Which searches missed, and what each one put in its top 5 instead. */
@Composable
private fun FailedCard(check: ProbeCheck) {
    GlassCard {
        Text(check.probe.question, style = MaterialTheme.typography.bodyLarge)
        Text(
            "Should find: ${check.expectedTitle ?: "a deleted note"}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SearchMode.entries.forEach { mode ->
            val ok = check.found[mode] == true
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                Text(if (ok) "✓" else "✗", color = if (ok) VysioColors.Teal else MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                Text(mode.label, Modifier.padding(end = 4.dp), style = MaterialTheme.typography.labelLarge)
                if (!ok) {
                    Text(
                        check.top[mode].orEmpty().ifEmpty { listOf("nothing") }.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

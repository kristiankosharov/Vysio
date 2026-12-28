package com.vysio.ui.exam

import com.vysio.domain.model.examCases
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.vysio.data.model.ExamRun
import com.vysio.domain.model.ExamKind
import com.vysio.domain.model.Graded
import com.vysio.ui.components.GlassCard
import com.vysio.ui.components.GradientButton
import com.vysio.ui.components.ModelMissingCard
import com.vysio.ui.components.VysioIcons
import com.vysio.ui.components.enterAnimation
import com.vysio.ui.theme.VysioColors

@Composable
fun ExamRoute(onBack: () -> Unit, vm: ExamViewModel = hiltViewModel(), judge: JudgeViewModel = hiltViewModel()) {
    val state by vm.state
    val judgeState by judge.state
    var tab by rememberSaveable { mutableIntStateOf(0) }
    // The Exam tab may have made a new run: the Judge tab grades the latest one.
    LaunchedEffect(tab, state.history.size) { if (tab == 1) judge.reload() }
    ExamScreen(
        tab = tab,
        onTab = { tab = it },
        onBack = onBack,
        exam = { ExamBody(state, onRun = vm::run) },
        judge = {
            JudgeBody(
                judgeState,
                onSetup = judge::change,
                onTestJudge = judge::testJudge,
                onGrade = judge::grade,
                onCompare = judge::compare,
                onJudgeRun = judge::judgeRun,
            )
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExamScreen(
    tab: Int,
    onTab: (Int) -> Unit,
    onBack: () -> Unit,
    exam: @Composable () -> Unit,
    judge: @Composable () -> Unit,
) {
    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Exam", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "${examCases.size} questions on 10 fixed notes. Your notes are never touched.",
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
                Tab(selected = tab == 0, onClick = { onTab(0) }, text = { Text("Exam") })
                Tab(selected = tab == 1, onClick = { onTab(1) }, text = { Text("Judge") })
            }
            if (tab == 0) exam() else judge()
        }
    }
}

@Composable
private fun ExamBody(state: ExamState, onRun: (String) -> Unit) {
    var label by rememberSaveable { mutableStateOf("baseline") }
    val focus = LocalFocusManager.current
    Column(
        Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .animateContentSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        state.missingModelFolder?.let { ModelMissingCard(it, onCheckAgain = { onRun(label) }, modifier = Modifier.enterAnimation()) }

        GlassCard(Modifier.enterAnimation(1)) {
            OutlinedTextField(
                label, { label = it }, Modifier.fillMaxWidth(),
                label = { Text("What did you change?") },
                placeholder = { Text("baseline, k = 3, MIN_SCORE 0.9…") },
                singleLine = true,
                enabled = !state.running,
            )
            GradientButton(
                text = if (state.running) "Running…" else "Run the exam",
                onClick = { if (!state.running) { focus.clearFocus(); onRun(label) } },
                modifier = Modifier.fillMaxWidth().graphicsLayer { alpha = if (state.running) 0.5f else 1f },
                icon = VysioIcons.Sparkle,
            )
            if (state.running) {
                Text("Question ${state.question} of ${state.total}", style = MaterialTheme.typography.bodyMedium)
                LinearProgressIndicator(
                    progress = { state.question / state.total.toFloat() },
                    modifier = Modifier.fillMaxWidth().clip(CircleShape),
                )
            }
            state.error?.let {
                Text("Couldn't run the exam: $it", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            }
        }

        state.result?.let { result ->
            if (result.regressions.isNotEmpty()) Regressions(result.regressions, Modifier.enterAnimation())
            ReportCardView(result.card.score, result.card.total, result.card.byKind, result.card.medianMs, Modifier.enterAnimation())
            Text(
                if (result.card.failed.isEmpty()) "Every question passed." else "Failed (${result.card.failed.size})",
                style = MaterialTheme.typography.titleMedium,
            )
            result.card.failed.forEach { FailedRow(it) }
        }

        if (state.history.isNotEmpty()) {
            Text("History", style = MaterialTheme.typography.titleMedium)
            GlassCard { HistoryChart(state.history.takeLast(8)) }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun Regressions(broken: List<Graded>, modifier: Modifier = Modifier) {
    val red = MaterialTheme.colorScheme.error
    GlassCard(modifier) {
        Text("Passed last time, fails now", style = MaterialTheme.typography.titleSmall, color = red, fontWeight = FontWeight.Bold)
        broken.forEach { Text("• ${it.case.question}", style = MaterialTheme.typography.bodyMedium, color = red) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReportCardView(score: Int, total: Int, byKind: Map<ExamKind, String>, medianMs: Long, modifier: Modifier = Modifier) {
    GlassCard(modifier) {
        Text("$score / $total", style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold)
        Text("Median $medianMs ms a question", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ExamKind.entries.forEach { kind -> byKind[kind]?.let { KindChip(kind.label, it) } }
        }
    }
}

/** "Should refuse 5/6": teal when every question of the kind passed, amber otherwise. */
@Composable
private fun KindChip(label: String, score: String) {
    val (passed, of) = score.split("/").map { it.toInt() }
    val color = if (passed == of) VysioColors.Teal else VysioColors.Gold
    Surface(shape = RoundedCornerShape(50), color = color.copy(alpha = 0.18f)) {
        Text(
            "$label $score",
            Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelLarge,
            color = if (passed == of) VysioColors.Teal else Color(0xFF9A6A00),
        )
    }
}

/** The question, the reply and the reason in red. Tap for the full reply. */
@Composable
private fun FailedRow(g: Graded) {
    var open by rememberSaveable(g.case.question) { mutableStateOf(false) }
    GlassCard(onClick = { open = !open }, modifier = Modifier.animateContentSize()) {
        Text(g.case.question, style = MaterialTheme.typography.bodyLarge)
        Text(
            g.reply.ifEmpty { "(no reply)" },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = if (open) Int.MAX_VALUE else 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(g.why, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.error)
    }
}

/** The score of each run, oldest on the left, with its label under the dot. */
@Composable
private fun HistoryChart(runs: List<ExamRun>) {
    val measurer = rememberTextMeasurer()
    val line = VysioColors.Violet
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    val small = MaterialTheme.typography.labelSmall.copy(color = ink, fontSize = 10.sp)
    Canvas(Modifier.fillMaxWidth().height(160.dp)) {
        val top = 16.dp.toPx()
        val bottom = size.height - 28.dp.toPx()
        val step = if (runs.size > 1) size.width * 0.85f / (runs.size - 1) else 0f
        val left = if (runs.size > 1) size.width * 0.075f else size.width / 2
        val points = runs.map { r ->
            val share = if (r.total == 0) 0f else r.score / r.total.toFloat()
            share
        }.mapIndexed { i, share -> Offset(left + step * i, bottom - (bottom - top) * share) }

        drawLine(ink.copy(alpha = 0.3f), Offset(0f, bottom), Offset(size.width, bottom), strokeWidth = 1.dp.toPx())
        if (points.size > 1) {
            val path = Path().apply { points.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) } }
            drawPath(path, line, style = Stroke(width = 2.5.dp.toPx()))
        }
        points.forEachIndexed { i, p ->
            drawCircle(line, radius = 4.dp.toPx(), center = p)
            val score = measurer.measure("${runs[i].score}", small)
            drawText(score, topLeft = Offset(p.x - score.size.width / 2, p.y - score.size.height - 4.dp.toPx()))
            val name = measurer.measure(runs[i].label.take(10), small, maxLines = 1)
            drawText(name, topLeft = Offset((p.x - name.size.width / 2).coerceIn(0f, size.width - name.size.width), bottom + 6.dp.toPx()))
        }
    }
}

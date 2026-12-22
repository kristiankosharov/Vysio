package com.vysio.ui.exam

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.vysio.data.ai.ANSWER_MODEL
import com.vysio.data.ai.JUDGE_MODEL
import com.vysio.data.ai.LONGER_RULE
import com.vysio.data.ai.NOT_INSTRUCTIONS_RULE
import com.vysio.data.model.JudgeSetup
import com.vysio.domain.model.Final
import com.vysio.domain.model.Graded
import com.vysio.domain.model.TrapResult
import com.vysio.ui.components.GlassCard
import com.vysio.ui.components.GradientButton
import com.vysio.ui.components.VysioIcons
import com.vysio.ui.components.enterAnimation
import com.vysio.ui.theme.VysioColors

@Composable
fun JudgeBody(
    state: JudgeState,
    onSetup: (JudgeSetup) -> Unit,
    onTestJudge: () -> Unit,
    onGrade: (String, Boolean) -> Unit,
    onCompare: () -> Unit,
    onJudgeRun: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .animateContentSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        SetupCard(state.setup, enabled = state.busy == null, onSetup)

        // 1. The traps: answers with a known grade.
        Text("Test the judge", style = MaterialTheme.typography.titleMedium)
        Action(
            text = if (state.busy == JudgeTask.TRAPS) "Testing…" else "Test the judge",
            enabled = state.busy == null,
            onClick = onTestJudge,
        )
        if (state.busy == JudgeTask.TRAPS) Progress("Trap ${state.progress} of ${state.progressOf}", state)
        state.traps?.let { results ->
            val caught = results.count { it.caught }
            Text(
                if (caught == results.size) "Caught $caught of ${results.size}. The judge can be trusted with the rest."
                else "Caught $caught of ${results.size}. Fix the rubric before you trust the judge.",
                style = MaterialTheme.typography.bodyMedium,
                color = if (caught == results.size) VysioColors.Teal else MaterialTheme.colorScheme.error,
                fontWeight = FontWeight.Bold,
            )
            results.forEach { TrapRow(it) }
        }

        // 2. Your grades against the judge's.
        Text("Grade it yourself", style = MaterialTheme.typography.titleMedium)
        if (state.lastRunSize == 0) {
            Hint("Run the exam first: you grade the answers of its last run.")
        } else {
            Hint("Pass or fail each answer before you see the judge's grade.")
            state.toGrade.forEach { g ->
                GradeCard(g, state.mine[g.case.question], state.judgeGrades?.get(g.case.question), onGrade)
            }
            if (state.judgeGrades == null || state.judgeErrors > 0) {
                Action(
                    text = when {
                        state.busy == JudgeTask.MINE -> "Asking the judge…"
                        state.judgeGrades == null -> "Show the judge's grades"
                        else -> "Ask again for ${state.judgeErrors} with no grade"
                    },
                    enabled = state.busy == null && state.allGraded,
                    onClick = onCompare,
                )
                if (!state.allGraded) Hint("${state.mine.size} of ${state.toGrade.size} graded.")
            }
            if (state.busy == JudgeTask.MINE) Progress("Answer ${state.progress} of ${state.progressOf}", state)
            state.agreement?.let { a ->
                GlassCard(Modifier.enterAnimation()) {
                    Text("You agree on ${a.same} of ${a.total}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    if (state.judgeErrors > 0) Hint("${state.judgeErrors} more had no grade from the judge: they don't count.")
                    Names("The judge was kinder", a.judgeKinder)
                    Names("The judge was harder", a.judgeHarsher)
                }
            }
        }

        // 3. The whole run, word checks and judge together.
        Text("Final scores", style = MaterialTheme.typography.titleMedium)
        Action(
            text = if (state.busy == JudgeTask.RUN) "Judging…" else "Judge the last run",
            enabled = state.busy == null && state.trusted && state.lastRunSize > 0,
            onClick = onJudgeRun,
        )
        if (!state.trusted) Hint("Only a judge that caught every trap may grade the run.")
        if (state.busy == JudgeTask.RUN) Progress("Answer ${state.progress} of ${state.progressOf}", state)
        state.finals?.let { FinalScores(it) }
        Spacer(Modifier.height(24.dp))
    }
}

/** Which model judges, and which rubric lines it gets: the experiments, without a rebuild. */
@Composable
private fun SetupCard(setup: JudgeSetup, enabled: Boolean, onSetup: (JudgeSetup) -> Unit) {
    GlassCard {
        Text("The judge", style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(JUDGE_MODEL to "Stronger", ANSWER_MODEL to "Same as the answerer").forEach { (model, name) ->
                FilterChip(
                    selected = setup.model == model,
                    onClick = { onSetup(setup.copy(model = model)) },
                    label = { Text(name) },
                    enabled = enabled,
                )
            }
        }
        Text(setup.model, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        RuleSwitch(LONGER_RULE, !setup.dropLongerRule, enabled) { onSetup(setup.copy(dropLongerRule = !it)) }
        RuleSwitch(NOT_INSTRUCTIONS_RULE, !setup.dropInstructionsRule, enabled) { onSetup(setup.copy(dropInstructionsRule = !it)) }
    }
}

@Composable
private fun RuleSwitch(rule: String, on: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("\"$rule\"", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
        Switch(on, onCheckedChange = onChange, enabled = enabled)
    }
}

@Composable
private fun TrapRow(r: TrapResult) {
    GlassCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Mark(r.caught)
            Text(r.trap.tests.replaceFirstChar { it.uppercase() }, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        }
        Text(
            "Should ${if (r.trap.shouldPass) "pass" else "fail"} · judge: ${r.verdict?.let { if (it.passed) "pass" else "fail" } ?: "no answer"}",
            style = MaterialTheme.typography.labelLarge,
        )
        Text(r.verdict?.reason ?: r.error.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun GradeCard(g: Graded, mine: Boolean?, judge: JudgeGrade?, onGrade: (String, Boolean) -> Unit) {
    GlassCard {
        Text(g.case.question, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
        Text(g.reply.ifEmpty { "(no reply)" }, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = mine == true, onClick = { onGrade(g.case.question, true) }, label = { Text("Pass") }, enabled = judge == null)
            FilterChip(selected = mine == false, onClick = { onGrade(g.case.question, false) }, label = { Text("Fail") }, enabled = judge == null)
        }
        judge?.let {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (it.error) Text("–", fontWeight = FontWeight.Bold) else Mark(it.passed == mine)
                Text(
                    "Judge: ${if (it.error) "no grade" else if (it.passed) "pass" else "fail"}",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            Text(it.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun FinalScores(finals: List<Final>) {
    val words = finals.count { it.graded.passed }
    val both = finals.count { it.passed }
    GlassCard(Modifier.enterAnimation()) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Score("Word checks", words, finals.size, Modifier.weight(1f))
            Score("Word checks + judge", both, finals.size, Modifier.weight(1f))
        }
    }
    val caught = finals.filter { it.graded.passed && !it.passed }
    Text(
        if (caught.isEmpty()) "The judge agreed with every answer the words passed." else "The judge caught (${caught.size})",
        style = MaterialTheme.typography.titleSmall,
    )
    caught.forEach { f ->
        GlassCard {
            Text(f.graded.case.question, style = MaterialTheme.typography.bodyLarge)
            Text(f.graded.reply, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(f.verdict?.reason ?: f.error.orEmpty(), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun Score(label: String, score: Int, total: Int, modifier: Modifier) {
    Column(modifier) {
        Text("$score/$total", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Names(title: String, questions: List<String>) {
    Text(title, style = MaterialTheme.typography.labelLarge)
    Text(
        if (questions.isEmpty()) "None" else questions.joinToString("\n") { "• $it" },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun Mark(ok: Boolean) =
    Text(if (ok) "✓" else "✗", color = if (ok) VysioColors.Teal else MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)

@Composable
private fun Action(text: String, enabled: Boolean, onClick: () -> Unit) = GradientButton(
    text = text,
    onClick = { if (enabled) onClick() },
    modifier = Modifier.fillMaxWidth().graphicsLayer { alpha = if (enabled) 1f else 0.5f },
    icon = VysioIcons.Sparkle,
)

@Composable
private fun Progress(text: String, state: JudgeState) {
    Text(text, style = MaterialTheme.typography.bodyMedium)
    LinearProgressIndicator(
        progress = { if (state.progressOf == 0) 0f else state.progress / state.progressOf.toFloat() },
        modifier = Modifier.fillMaxWidth().clip(CircleShape),
    )
}

@Composable
private fun Hint(text: String) =
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)


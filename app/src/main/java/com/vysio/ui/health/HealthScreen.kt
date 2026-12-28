package com.vysio.ui.health

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.vysio.data.model.AiCall
import com.vysio.data.model.Feature
import com.vysio.data.model.Outcome
import com.vysio.domain.usecase.FeedbackSummary
import com.vysio.domain.usecase.Health
import com.vysio.ui.components.GlassCard
import com.vysio.ui.components.VysioIcons
import com.vysio.ui.costs.euros
import com.vysio.ui.costs.tokensLine
import com.vysio.ui.theme.VysioColors

private val Amber = Color(0xFFE09A00)
private val Bad = Color(0xFFD93636)

@Composable
fun HealthRoute(onBack: () -> Unit, vm: HealthViewModel = hiltViewModel()) {
    val state by vm.state
    HealthScreen(state, onBack, vm::filter)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HealthScreen(state: HealthState, onBack: () -> Unit, onFilter: (Feature?) -> Unit) {
    val r = state.report
    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("AI health", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "The last 100 AI calls: numbers only, never your words.",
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
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp).animateContentSize(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = state.filter == null, onClick = { onFilter(null) }, label = { Text("All") })
                r.features.forEach { f -> FilterChip(selected = state.filter == f, onClick = { onFilter(f) }, label = { Text(f.label) }) }
            }
            val h = r.shownHealth
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Stat("Calls", "${h.calls}", null, Modifier.weight(1f))
                Stat("Not OK", rate(h.failRate), h.failRate > Health.MAX_FAIL_RATE, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Stat("p50 / p90", p50p90(h), h.p90Ms > Health.MAX_P90_MS, Modifier.weight(1f))
                Stat("Cost", euros(h.eur), null, Modifier.weight(1f))
            }
            Text(failLine(h), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (r.shown.isNotEmpty()) TimesCard(r.shown.asReversed())
            if (r.byFeature.isNotEmpty()) FeatureTable(r.byFeature)
            FeedbackCard(r.feedback)
            CallsCard(r.shown)
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** Amber when [warn]: more than 1 in 20 calls failed, or p90 is over 3 seconds. */
@Composable
private fun Stat(label: String, value: String, warn: Boolean?, modifier: Modifier) {
    val amber = warn == true
    Box(
        modifier.clip(RoundedCornerShape(20.dp))
            .background(if (amber) Amber.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.85f))
            .padding(14.dp),
    ) {
        Column {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1, color = if (amber) Amber else MaterialTheme.colorScheme.onSurface)
        }
    }
}

/** One bar per call, oldest on the left, with a line at 3 seconds: the slow tail stands out. */
@Composable
private fun TimesCard(calls: List<AiCall>) {
    val last = calls.takeLast(40)
    val top = maxOf(last.maxOf { it.ms }, Health.MAX_P90_MS + 500).toFloat()
    val violet = VysioColors.Violet
    val line = MaterialTheme.colorScheme.outline
    GlassCard {
        Text("Call times", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Canvas(Modifier.fillMaxWidth().height(120.dp).padding(top = 8.dp)) {
            val slot = size.width / last.size
            last.forEachIndexed { i, c ->
                val h = size.height * (c.ms / top)
                val color = when {
                    c.outcome != Outcome.OK -> Bad
                    c.ms > Health.MAX_P90_MS -> Amber
                    else -> violet
                }
                drawRect(color, Offset(i * slot + slot * 0.15f, size.height - h), Size(slot * 0.7f, h))
            }
            val y = size.height * (1 - Health.MAX_P90_MS / top)
            drawLine(line, Offset(0f, y), Offset(size.width, y), strokeWidth = 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f)))
        }
        Text("Dashed line: 3 s. Red: not OK.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun FeatureTable(rows: List<Pair<Feature, Health>>) {
    GlassCard {
        Text("By feature", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
            listOf("Feature" to 2f, "Calls" to 1f, "p50" to 1.2f, "p90" to 1.2f, "Not OK" to 1.2f, "Cost" to 1.4f).forEach { (t, w) ->
                Text(t, Modifier.weight(w), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        rows.forEach { (f, h) ->
            Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                val cell = MaterialTheme.typography.bodySmall
                Text(f.label, Modifier.weight(2f), style = cell, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${h.calls}", Modifier.weight(1f), style = cell)
                Text(duration(h.p50Ms), Modifier.weight(1.2f), style = cell)
                Text(duration(h.p90Ms), Modifier.weight(1.2f), style = cell, color = if (h.p90Ms > Health.MAX_P90_MS) Amber else MaterialTheme.colorScheme.onSurface)
                Text(rate(h.failRate), Modifier.weight(1.2f), style = cell, color = if (h.failRate > Health.MAX_FAIL_RATE) Amber else MaterialTheme.colorScheme.onSurface)
                Text(euros(h.eur), Modifier.weight(1.4f), style = cell, maxLines = 1)
            }
        }
    }
}

@Composable
private fun FeedbackCard(f: FeedbackSummary) {
    GlassCard {
        Text("Answer feedback", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(feedbackLine(f), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 4.dp))
        Text("Every thumbs down is a question for the exam.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Newest first. Tap a call to see every field. */
@Composable
private fun CallsCard(calls: List<AiCall>) {
    var open by rememberSaveable { mutableStateOf<Long?>(null) }
    GlassCard {
        Text("Calls, newest first", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (calls.isEmpty()) Text("No AI calls yet. Use Vysio, then come back.", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp))
        calls.forEach { c ->
            val key = c.at * 31 + c.feature.ordinal
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { open = if (open == key) null else key }.padding(vertical = 6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Badge(c.outcome)
                    Text(c.feature.label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(duration(c.ms), style = MaterialTheme.typography.bodyMedium, color = if (c.ms > Health.MAX_P90_MS) Amber else MaterialTheme.colorScheme.onSurface)
                    Text(euros(c.eur), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(tokensLine(c.inputTokens, c.cachedTokens, c.outputTokens), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (open == key) {
                    listOf(
                        "Model" to c.model, "Outcome" to c.outcome.name, "Time" to "${c.ms} ms",
                        "Input" to "${c.inputTokens}", "Cached" to "${c.cachedTokens}", "Output" to "${c.outputTokens}",
                        "Cost" to euros(c.eur), "Error" to (c.error ?: "none"),
                    ).forEach { (k, v) -> Text("$k: $v", style = MaterialTheme.typography.bodySmall) }
                }
            }
        }
    }
}

@Composable
private fun Badge(o: Outcome) {
    val color = when (o) {
        Outcome.OK -> VysioColors.Teal
        Outcome.EMPTY, Outcome.OVER_BUDGET -> Amber
        Outcome.BLOCKED -> VysioColors.Pink
        Outcome.ERROR -> Bad
    }
    Text(
        outcomeLabel(o),
        Modifier.clip(RoundedCornerShape(8.dp)).background(color.copy(alpha = 0.18f)).padding(horizontal = 8.dp, vertical = 2.dp),
        style = MaterialTheme.typography.labelSmall,
        color = color,
        fontWeight = FontWeight.Bold,
    )
}

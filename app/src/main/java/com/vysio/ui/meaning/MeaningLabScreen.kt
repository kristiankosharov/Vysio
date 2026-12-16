package com.vysio.ui.meaning

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.vysio.domain.model.SIMILAR_LIMIT
import com.vysio.domain.model.ScoredPair
import com.vysio.domain.model.Separation
import com.vysio.domain.model.testPairs
import com.vysio.ui.components.GradientButton
import com.vysio.ui.components.ModelMissingCard
import com.vysio.ui.components.ScoreBar
import com.vysio.ui.components.VysioIcons
import com.vysio.ui.components.enterAnimation
import com.vysio.ui.components.formatScore
import com.vysio.ui.theme.VysioColors

private val SameColors = listOf(VysioColors.Teal, VysioColors.Sky)
private val DifferentColors = listOf(VysioColors.Pink, VysioColors.Orange)

@Composable
fun MeaningLabRoute(onBack: () -> Unit, vm: MeaningLabViewModel = hiltViewModel()) {
    val state by vm.state
    MeaningLabScreen(
        state = state,
        onBack = onBack,
        onCompare = vm::compare,
        onScoreTestPairs = vm::scoreTestPairs,
        onSetSame = vm::setSame,
        onClear = vm::clearHistory,
        onCheckModel = vm::recheckModel,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MeaningLabScreen(
    state: MeaningLabState,
    onBack: () -> Unit,
    onCompare: (String, String) -> Unit,
    onScoreTestPairs: () -> Unit,
    onSetSame: (Int, Boolean) -> Unit,
    onClear: () -> Unit,
    onCheckModel: () -> Unit,
) {
    // The fields live here, not in the ViewModel: typing must never wait for a state round trip.
    var first by rememberSaveable { mutableStateOf("") }
    var second by rememberSaveable { mutableStateOf("") }
    val focus = LocalFocusManager.current
    val busy = state.work != null

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Meaning lab", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "How close are two sentences?",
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
            state.missingModelFolder?.let { ModelMissingCard(it, onCheckAgain = onCheckModel, modifier = Modifier.enterAnimation(0)) }

            LabCard(Modifier.enterAnimation(1)) {
                OutlinedTextField(first, { first = it }, Modifier.fillMaxWidth(), label = { Text("First text") })
                OutlinedTextField(second, { second = it }, Modifier.fillMaxWidth(), label = { Text("Second text") })
                GradientButton(
                    text = if (state.work == LabWork.COMPARING) "Comparing…" else "Compare",
                    onClick = {
                        if (!busy && first.isNotBlank() && second.isNotBlank()) {
                            focus.clearFocus()
                            onCompare(first, second)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer { alpha = if (busy || first.isBlank() || second.isBlank()) 0.5f else 1f },
                    icon = VysioIcons.Sparkle,
                )
                if (busy) {
                    LinearProgressIndicator(Modifier.fillMaxWidth().clip(CircleShape))
                    if (state.loadingModel) {
                        Text(
                            "Loading the model… the first time takes a few seconds",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                state.error?.let {
                    Text("Couldn't compare: $it", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                }
            }

            state.score?.let { ScoreCard(it, Modifier.enterAnimation(0)) }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("History", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = onScoreTestPairs, enabled = !busy) { Text("Score the ${testPairs.size} test pairs") }
                if (state.history.isNotEmpty()) TextButton(onClick = onClear, enabled = !busy) { Text("Clear") }
            }
            if (state.history.isEmpty()) {
                Text(
                    "Compare two texts, or score the test pairs. Then mark which pairs really mean the same.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                state.history.forEachIndexed { i, pair -> HistoryRow(pair, onSameChange = { onSetSame(i, it) }) }
            }

            AnimatedVisibility(state.history.isNotEmpty(), enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                SeparationCard(state.separation)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ScoreCard(score: Float, modifier: Modifier = Modifier) {
    LabCard(modifier) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(formatScore(score), style = MaterialTheme.typography.displayMedium)
            Text(
                if (score >= SIMILAR_LIMIT) "close in meaning" else "not that close",
                Modifier.padding(bottom = 10.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        ScoreBar(score, height = 12.dp, colors = listOf(VysioColors.Violet, VysioColors.Lilac, VysioColors.Pink))
        Row {
            Text("0", Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("1", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun HistoryRow(pair: ScoredPair, onSameChange: (Boolean) -> Unit) {
    val colors = if (pair.same) SameColors else DifferentColors
    LabCard {
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(pair.a, style = MaterialTheme.typography.bodyMedium)
                Text(pair.b, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(formatScore(pair.score), style = MaterialTheme.typography.titleMedium, color = colors.last())
        }
        ScoreBar(pair.score, colors = colors, height = 6.dp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Same meaning", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
            Switch(pair.same, onCheckedChange = onSameChange)
        }
    }
}

/** The lowest "same" and the highest "different" score: a clear gap means a good limit fits between. */
@Composable
private fun SeparationCard(separation: Separation) {
    LabCard {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Stat("Lowest same", separation.lowestSame, SameColors, Modifier.weight(1f))
            Stat("Highest different", separation.highestDifferent, DifferentColors, Modifier.weight(1f))
        }
        val gap = separation.gap
        Text(
            when {
                gap == null -> "Mark at least one pair as same and one as different to see the gap."
                separation.suggestedLimit != null ->
                    "A clear gap of ${formatScore(gap)}. Put the limit in the middle: ${formatScore(separation.suggestedLimit)} " +
                        "(now ${formatScore(SIMILAR_LIMIT)})."
                else -> "No gap: a different pair scores ${formatScore(-gap)} above a same one. No limit splits them cleanly."
            },
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun Stat(label: String, value: Float?, colors: List<Color>, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(Brush.linearGradient(colors)))
            Text(label, style = MaterialTheme.typography.labelMedium)
        }
        Text(value?.let(::formatScore) ?: "–", style = MaterialTheme.typography.headlineSmall)
    }
}

@Composable
private fun LabCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.92f),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

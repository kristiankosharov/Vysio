package com.vysio.ui.experiment

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.vysio.data.model.SizeResult
import com.vysio.ui.components.GradientButton
import com.vysio.ui.components.VysioIcons
import com.vysio.ui.components.VysioMark
import com.vysio.ui.components.enterAnimation
import com.vysio.ui.snap.message
import com.vysio.ui.theme.VysioColors
import java.util.Locale

/** Owns the photo picker; the screen below only draws the state. */
@Composable
fun ExperimentRoute(onBack: () -> Unit, vm: ExperimentViewModel = hiltViewModel()) {
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { vm.onPhoto(it.toString()) }
    }
    ExperimentScreen(
        state = vm.state,
        onBack = onBack,
        onChoosePhoto = { pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        onRetry = vm::retry,
    )
}

// One colour pair per size, so a run is easy to follow across the bars.
private val SizeColors = listOf(
    listOf(VysioColors.Teal, VysioColors.Sky),
    listOf(VysioColors.Violet, VysioColors.Lilac),
    listOf(VysioColors.Pink, VysioColors.Orange),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExperimentScreen(state: ExperimentState, onBack: () -> Unit, onChoosePhoto: () -> Unit, onRetry: () -> Unit) {
    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Photo size lab", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Does a bigger photo cost more?",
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .animateContentSize(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            IntroCard(Modifier.enterAnimation(0))
            GradientButton(
                text = if (state.photoUri == null) "Choose a photo" else "Try another photo",
                onClick = onChoosePhoto,
                modifier = Modifier.fillMaxWidth().enterAnimation(1),
                icon = VysioIcons.Gallery,
            )
            when {
                state.running -> Running()
                state.error != null -> ErrorCard(state.error.message(), onRetry)
                state.results.isNotEmpty() -> {
                    Summary(state.results, Modifier.enterAnimation(0))
                    state.results.forEachIndexed { i, result ->
                        ResultCard(result, state.results, SizeColors[i % SizeColors.size], i, Modifier.enterAnimation(i + 1))
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun IntroCard(modifier: Modifier = Modifier) {
    LabCard(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                Modifier.size(40.dp).clip(CircleShape).background(Brush.linearGradient(listOf(VysioColors.Teal, VysioColors.Sky))),
                contentAlignment = Alignment.Center,
            ) { Icon(VysioIcons.Science, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp)) }
            Text("One photo, three sizes", style = MaterialTheme.typography.titleMedium)
        }
        Text(
            "The photo is shrunk to 384, 1024 and 2048 px and read by Gemini each time. " +
                "Compare the image tokens, file size, time and what Gemini read.",
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            "Makes 3 Gemini calls. Nothing is saved to your notes.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Running() {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        VysioMark(Modifier.size(140.dp), scanning = true)
        Text("Reading at 384, 1024 and 2048 px…", style = MaterialTheme.typography.titleMedium)
        Text(
            "Three calls, one after another",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ErrorCard(message: String, onRetry: () -> Unit) {
    LabCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                Modifier.size(40.dp).clip(CircleShape).background(Brush.linearGradient(listOf(VysioColors.Coral, VysioColors.Pink))),
                contentAlignment = Alignment.Center,
            ) { Icon(VysioIcons.Warning, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp)) }
            Text(message, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        }
        TextButton(onClick = onRetry, modifier = Modifier.align(Alignment.End)) { Text("Try again") }
    }
}

/** The headline numbers: how much the tokens and the file grew from the smallest to the largest photo. */
@Composable
private fun Summary(results: List<SizeResult>, modifier: Modifier = Modifier) {
    val first = results.first()
    val last = results.last()
    LabCard(modifier) {
        Text("Smallest → largest", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Stat("Image tokens", "${first.imageTokens ?: "?"} → ${last.imageTokens ?: "?"}", Modifier.weight(1f))
            Stat("File size", "${first.kb} → ${last.kb} KB", Modifier.weight(1f))
        }
        Text(
            "Image tokens barely change with size; what Gemini can read does. Compare the answers below.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.primaryContainer)
            .padding(12.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
        Text(value, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
    }
}

@Composable
private fun ResultCard(
    result: SizeResult,
    all: List<SizeResult>,
    colors: List<Color>,
    index: Int,
    modifier: Modifier = Modifier,
) {
    var showJson by rememberSaveable(result.maxSide) { mutableStateOf(false) }
    val maxTokens = all.maxOf { it.imageTokens ?: 0 }.coerceAtLeast(1)
    val maxKb = all.maxOf { it.kb }.coerceAtLeast(1)
    val maxMs = all.maxOf { it.ms }.coerceAtLeast(1)
    LabCard(modifier) {
        Text(
            "${result.maxSide} px",
            Modifier
                .clip(CircleShape)
                .background(Brush.horizontalGradient(colors))
                .padding(horizontal = 14.dp, vertical = 6.dp),
            color = Color.White,
            style = MaterialTheme.typography.titleSmall,
        )
        Metric("Image tokens", result.imageTokens?.toString() ?: "not reported", (result.imageTokens ?: 0) / maxTokens.toFloat(), colors, index)
        Metric("File size", "${result.kb} KB", result.kb / maxKb.toFloat(), colors, index)
        Metric("Time", String.format(Locale.US, "%.1f s", result.ms / 1000f), result.ms / maxMs.toFloat(), colors, index)
        TextButton(onClick = { showJson = !showJson }) { Text(if (showJson) "Hide what Gemini read" else "Show what Gemini read") }
        AnimatedVisibility(showJson, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Text(
                result.json.ifBlank { "(empty answer)" },
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(12.dp),
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            )
        }
    }
}

/** A label, its value, and a bar that grows to [fraction] of the largest of the three runs. */
@Composable
private fun Metric(label: String, value: String, fraction: Float, colors: List<Color>, index: Int) {
    val grow = remember { Animatable(0f) }
    LaunchedEffect(fraction) {
        grow.animateTo(fraction.coerceIn(0.02f, 1f), tween(800, delayMillis = 150 + index * 120, easing = FastOutSlowInEasing))
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.labelLarge)
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        ) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth()
                    .graphicsLayer {
                        scaleX = grow.value
                        transformOrigin = TransformOrigin(0f, 0.5f)
                    }
                    .clip(CircleShape)
                    .background(Brush.horizontalGradient(colors)),
            )
        }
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

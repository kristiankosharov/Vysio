package com.vysio.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.vysio.ui.theme.VysioColors
import kotlinx.coroutines.delay

const val GEMINI_NOTICE = "Photos are sent to Gemini to be read."

@Composable
fun GeminiNotice(modifier: Modifier = Modifier) {
    Text(
        GEMINI_NOTICE, modifier,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

private val ReadingHints = listOf("Finding dates", "Spotting amounts", "Collecting to-dos", "Deciphering handwriting")

@Composable
fun ReadingScreen() = Centered {
    VysioMark(Modifier.size(200.dp), scanning = true)
    Text("Reading your photo…", style = MaterialTheme.typography.headlineSmall)
    var hint by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1600)
            hint = (hint + 1) % ReadingHints.size
        }
    }
    AnimatedContent(
        hint,
        transitionSpec = { (slideInVertically { it } + fadeIn()) togetherWith (slideOutVertically { -it } + fadeOut()) },
        label = "hint",
    ) { i ->
        Text("${ReadingHints[i]}…", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
    }
    GeminiNotice()
}

@Composable
fun UnreadableScreen(onRetake: () -> Unit, onCancel: () -> Unit) = ProblemScreen(
    icon = VysioIcons.Lightbulb,
    colors = listOf(VysioColors.Gold, VysioColors.Orange),
    iconTint = VysioColors.OnGold,
    title = "I can't read this photo",
    body = "Try again with more light.",
    action = "Retake",
    actionIcon = VysioIcons.Camera,
    onAction = onRetake,
    onCancel = onCancel,
)

@Composable
fun ErrorScreen(reason: String, onRetry: () -> Unit, onCancel: () -> Unit) = ProblemScreen(
    icon = VysioIcons.Warning,
    colors = listOf(VysioColors.Coral, VysioColors.Pink),
    iconTint = Color.White,
    title = reason,
    body = null,
    action = "Try again",
    actionIcon = VysioIcons.Refresh,
    onAction = onRetry,
    onCancel = onCancel,
)

/** A big round badge that pops in and gently rocks, a message, and one clear action. */
@Composable
private fun ProblemScreen(
    icon: ImageVector,
    colors: List<Color>,
    iconTint: Color,
    title: String,
    body: String?,
    action: String,
    actionIcon: ImageVector,
    onAction: () -> Unit,
    onCancel: () -> Unit,
) = Centered {
    val pop = remember { Animatable(0f) }
    LaunchedEffect(Unit) { pop.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessLow)) }
    val rock by rememberInfiniteTransition(label = "rock").animateFloat(
        -6f, 6f, infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "angle",
    )
    Box(
        Modifier
            .size(112.dp)
            .graphicsLayer { scaleX = pop.value; scaleY = pop.value; rotationZ = rock }
            .shadow(20.dp, CircleShape, ambientColor = colors.last(), spotColor = colors.first())
            .clip(CircleShape)
            .background(Brush.linearGradient(colors)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(52.dp))
    }
    Text(title, Modifier.enterAnimation(1), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
    if (body != null) {
        Text(
            body, Modifier.enterAnimation(2),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
    GradientButton(action, onAction, Modifier.enterAnimation(3), icon = actionIcon, colors = colors, contentColor = iconTint)
    TextButton(onClick = onCancel, modifier = Modifier.enterAnimation(4)) { Text("Cancel") }
}

@Composable
private fun Centered(content: @Composable ColumnScope.() -> Unit) {
    Scaffold(containerColor = Color.Transparent) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).padding(32.dp), contentAlignment = Alignment.Center) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
                content = content,
            )
        }
    }
}

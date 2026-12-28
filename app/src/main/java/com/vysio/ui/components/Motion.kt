package com.vysio.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.vysio.ui.theme.VysioColors
import kotlinx.coroutines.delay

/**
 * Fades and springs content up into place once, when it first appears. [index] staggers a group.
 * With [enabled] false it starts already in place (e.g. a list item scrolled back into view).
 * The value is read in the graphics layer only, so the animation never recomposes.
 */
@Composable
fun Modifier.enterAnimation(index: Int = 0, enabled: Boolean = true): Modifier {
    val progress = remember { Animatable(if (enabled) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (progress.value < 1f) {
            delay(index.coerceAtMost(8) * 70L)
            progress.animateTo(1f, spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMediumLow))
        }
    }
    return graphicsLayer {
        val p = progress.value
        alpha = p.coerceIn(0f, 1f)
        translationY = (1f - p) * 32.dp.toPx()
        val s = 0.96f + 0.04f * p
        scaleX = s
        scaleY = s
    }
}

/**
 * The app's backdrop: soft colour blobs that drift into place once, then rest. It used to drift for ever, which
 * redrew the whole window every frame. The blobs have their own layer, so while they move the screen isn't redrawn.
 */
@Composable
fun AuroraBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val background = MaterialTheme.colorScheme.background
    val strength = if (background.luminance() < 0.5f) 0.34f else 0.22f
    val drift = remember { Animatable(0f) }
    LaunchedEffect(Unit) { drift.animateTo(1f, tween(DRIFT_MS, easing = LinearOutSlowInEasing)) }
    Box(modifier.fillMaxSize().background(background)) {
        Box(
            Modifier.fillMaxSize().graphicsLayer().drawBehind {
                val d = drift.value
                val w = size.width
                val h = size.height
                val m = maxOf(w, h)
                fun blob(color: Color, x: Float, y: Float, radius: Float, alpha: Float = strength) {
                    val center = Offset(x, y)
                    drawCircle(
                        Brush.radialGradient(listOf(color.copy(alpha = alpha), Color.Transparent), center, radius),
                        radius, center,
                    )
                }
                blob(VysioColors.Lilac, w * (0.1f + 0.25f * d), h * (0.05f + 0.08f * d), m * 0.6f)
                blob(VysioColors.Pink, w * (0.95f - 0.2f * d), h * (0.35f + 0.1f * d), m * 0.45f)
                blob(VysioColors.Teal, w * (0.15f + 0.18f * d), h * (0.85f - 0.08f * d), m * 0.5f)
                blob(VysioColors.Gold, w * (0.85f - 0.1f * d), h * (0.95f - 0.05f * d), m * 0.3f, strength * 0.8f)
            },
        )
        content()
    }
}

private const val DRIFT_MS = 4_000

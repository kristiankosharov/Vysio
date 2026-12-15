package com.vysio.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import com.vysio.ui.theme.VysioColors

// Same shapes as the launcher icon, in its 108-unit canvas. The mark sits in 28..80 of it.
private const val VIEW_MIN = 28f
private const val VIEW_SIZE = 52f
private val EyeCenter = Offset(54f, 54f)
private val SparkCenter = Offset(68f, 42f)

private class MarkPaths {
    val corners = parse("M32,41V35.5Q32,32 35.5,32H41 M67,32H72.5Q76,32 76,35.5V41 M76,67V72.5Q76,76 72.5,76H67 M41,76H35.5Q32,76 32,72.5V67")
    val eye = parse("M37,54Q54,37 71,54Q54,71 37,54Z")
    val pupilSpark = parse("M54,49Q54.7,53.3 59,54Q54.7,54.7 54,59Q53.3,54.7 49,54Q53.3,53.3 54,49Z")
    val spark = parse("M68,38.5Q68.6,41.4 71.5,42Q68.6,42.6 68,45.5Q67.4,42.6 64.5,42Q67.4,41.4 68,38.5Z")
    private fun parse(d: String) = PathParser().parsePathString(d).toPath()
}

/**
 * The app icon, alive: the eye blinks now and then, the pupil sparkle turns and the gold sparkle
 * twinkles. With [scanning] a scan line sweeps the viewfinder and the pupil spins faster.
 * [cutout] is the colour behind the mark, shown through the pupil sparkle.
 */
@Composable
fun VysioMark(
    modifier: Modifier = Modifier,
    scanning: Boolean = false,
    cutout: Color = MaterialTheme.colorScheme.background,
) {
    val paths = remember { MarkPaths() }
    val brush = remember {
        Brush.linearGradient(
            listOf(VysioColors.Violet, VysioColors.Lilac, VysioColors.Pink),
            start = Offset(32f, 32f), end = Offset(76f, 76f),
        )
    }
    val t = rememberInfiniteTransition(label = "mark")
    val twinkle = t.animateFloat(
        0.55f, 1.2f, infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "twinkle",
    )
    val spin = t.animateFloat(
        0f, 90f, infiniteRepeatable(tween(if (scanning) 700 else 2600, easing = LinearEasing)), label = "spin",
    )
    val blink = t.animateFloat(
        1f, 1f,
        infiniteRepeatable(
            keyframes {
                durationMillis = 4200
                1f at 3700
                0.08f at 3850
                1f at 4050
            },
        ),
        label = "blink",
    )
    val scan = t.animateFloat(
        0f, 1f, infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "scan",
    )

    Canvas(modifier) {
        val s = size.minDimension / VIEW_SIZE
        val dx = (size.width - VIEW_SIZE * s) / 2f - VIEW_MIN * s
        val dy = (size.height - VIEW_SIZE * s) / 2f - VIEW_MIN * s
        withTransform({
            translate(dx, dy)
            scale(s, s, pivot = Offset.Zero)
        }) {
            drawPath(paths.corners, brush, style = Stroke(3.5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            withTransform({ scale(1f, blink.value, pivot = EyeCenter) }) {
                drawPath(paths.eye, brush, style = Stroke(3.25f, join = StrokeJoin.Round))
                drawCircle(brush, radius = 7f, center = EyeCenter)
                rotate(spin.value, pivot = EyeCenter) { drawPath(paths.pupilSpark, cutout) }
            }
            scale(twinkle.value, pivot = SparkCenter) { drawPath(paths.spark, VysioColors.Gold) }
            if (scanning) {
                val y = 34f + 40f * scan.value
                drawRect(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, VysioColors.Pink.copy(alpha = 0.35f), Color.Transparent),
                        startY = y - 7f, endY = y + 7f,
                    ),
                    topLeft = Offset(34f, y - 7f), size = Size(40f, 14f),
                )
                drawLine(VysioColors.Pink, Offset(35f, y), Offset(73f, y), strokeWidth = 1.2f, cap = StrokeCap.Round)
            }
        }
    }
}

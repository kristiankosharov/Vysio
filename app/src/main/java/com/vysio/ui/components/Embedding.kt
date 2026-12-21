package com.vysio.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.vysio.data.model.ModelState
import com.vysio.ui.theme.VysioColors

/**
 * Shown while the meaning model isn't on the phone: a Download button, with the adb command as a fallback.
 * [onCheckAgain] runs by itself once the download is checked, so the screen picks the model up.
 */
@Composable
fun ModelMissingCard(
    folder: String,
    onCheckAgain: () -> Unit,
    modifier: Modifier = Modifier,
    download: ModelDownloadViewModel = hiltViewModel(),
) {
    val state by download.state
    val ready = state.model == ModelState.Ready
    LaunchedEffect(ready) { if (ready) onCheckAgain() }

    // Android 13+: without the permission the download still runs, just without a visible notification.
    val context = LocalContext.current
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { download.start() }
    val start = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            download.start()
        }
    }
    ModelMissingCardContent(state, folder, onDownload = start, onCancel = download::cancel, onCheckAgain = onCheckAgain, modifier = modifier)
}

/**
 * The model card for a screen that doesn't search by itself (the Vysio tab): shown only while no model is on
 * the phone, and gone by itself once one is, downloaded or pushed with adb.
 */
@Composable
fun ModelMissingBanner(modifier: Modifier = Modifier, download: ModelDownloadViewModel = hiltViewModel()) {
    val state by download.state
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { download.recheck() } // back from a terminal after adb push
    AnimatedVisibility(visible = state.missingFolder != null, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
        state.missingFolder?.let { folder -> ModelMissingCard(folder, onCheckAgain = download::recheck, modifier = modifier, download = download) }
    }
}

@Composable
fun ModelMissingCardContent(
    state: ModelDownloadState,
    folder: String,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    onCheckAgain: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.92f),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    Modifier.size(36.dp).clip(CircleShape).background(Brush.linearGradient(listOf(VysioColors.Orange, VysioColors.Gold))),
                    contentAlignment = Alignment.Center,
                ) { Icon(VysioIcons.Warning, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp)) }
                Text("The meaning model isn't on this phone yet", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            }
            DownloadSection(state, onDownload, onCancel)
            Text(
                "Or push any .litertlm embedding model from your computer:",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SelectionContainer {
                Text(
                    "adb push embeddinggemma.litertlm $folder/",
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .padding(12.dp),
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                )
            }
            Text(
                "It runs on the phone: no text leaves it.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(onClick = onCheckAgain, modifier = Modifier.align(Alignment.End)) { Text("Check again") }
        }
    }
}

@Composable
private fun DownloadSection(state: ModelDownloadState, onDownload: () -> Unit, onCancel: () -> Unit) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    when (val model = state.model) {
        null -> LinearProgressIndicator(Modifier.fillMaxWidth())
        ModelState.NotDownloaded -> {
            Text("Download ${state.name}: ${state.sizeMb} MB, once.", style = MaterialTheme.typography.bodyMedium, color = muted)
            Button(onClick = onDownload) { Text("Download") }
        }
        ModelState.Waiting -> {
            Text("Waiting for network…", style = MaterialTheme.typography.bodyMedium, color = muted)
            LinearProgressIndicator(Modifier.fillMaxWidth())
            OutlinedButton(onClick = onCancel) { Text("Cancel") }
        }
        is ModelState.Downloading -> {
            LinearProgressIndicator(
                progress = { if (model.totalMb > 0) model.doneMb.toFloat() / model.totalMb else 0f },
                modifier = Modifier.fillMaxWidth(),
            )
            Text("${model.doneMb} of ${model.totalMb} MB", style = MaterialTheme.typography.bodyMedium, color = muted)
            OutlinedButton(onClick = onCancel) { Text("Cancel") }
        }
        ModelState.Checking -> {
            Text("Checking the file…", style = MaterialTheme.typography.bodyMedium, color = muted)
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        ModelState.Ready -> Text("Downloaded. Loading it…", style = MaterialTheme.typography.bodyMedium, color = muted)
        is ModelState.Failed -> {
            Text(model.reason, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            Button(onClick = onDownload) { Text("Try again") }
        }
    }
}

/** Similarity from 0 to 1 as a bar that grows in. Negative scores show as empty. */
@Composable
fun ScoreBar(
    score: Float,
    modifier: Modifier = Modifier,
    colors: List<Color> = listOf(VysioColors.Teal, VysioColors.Sky),
    height: Dp = 8.dp,
) {
    val grow = remember { Animatable(0f) }
    LaunchedEffect(score) {
        grow.animateTo(score.coerceIn(0f, 1f), tween(700, easing = FastOutSlowInEasing))
    }
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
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

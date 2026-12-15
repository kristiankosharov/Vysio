package com.vysio.ui.components

import android.graphics.ImageDecoder
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.vysio.core.image.decodeScaled
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Decodes a saved photo off the main thread, already shrunk to [maxSide]. Null while loading or if missing. */
@Composable
fun rememberPhoto(path: String?, maxSide: Int): ImageBitmap? {
    val photo by produceState<ImageBitmap?>(null, path, maxSide) {
        value = path?.let {
            withContext(Dispatchers.IO) {
                runCatching { decodeScaled(ImageDecoder.createSource(File(it)), maxSide).asImageBitmap() }.getOrNull()
            }
        }
    }
    return photo
}

/** A photo tile with a ring in the note's colours. Shows a sparkle until the photo has loaded, then fades it in. */
@Composable
fun Thumbnail(path: String?, accent: List<Color>, modifier: Modifier = Modifier) {
    val photo = rememberPhoto(path, maxSide = 200)
    Box(
        modifier
            .size(64.dp)
            .border(2.dp, Brush.linearGradient(accent), RoundedCornerShape(18.dp))
            .padding(4.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.linearGradient(accent.map { it.copy(alpha = 0.25f) })),
    ) {
        Crossfade(photo, label = "thumbnail") { loaded ->
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (loaded != null) {
                    Image(loaded, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                } else {
                    Icon(VysioIcons.Sparkle, contentDescription = null, tint = accent.first(), modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

/** Full screen, pinch to zoom, drag to pan, tap to close. */
@Composable
fun ZoomDialog(path: String, onDismiss: () -> Unit) {
    val photo = rememberPhoto(path, maxSide = 3000)
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black)
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        scale = (scale * zoom).coerceIn(1f, 6f)
                        offset = if (scale == 1f) Offset.Zero else offset + pan
                    }
                }
                .pointerInput(Unit) { detectTapGestures(onTap = { onDismiss() }) },
        ) {
            if (photo != null) {
                Image(
                    photo,
                    contentDescription = "Photo, zoomed",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().graphicsLayer {
                        scaleX = scale; scaleY = scale
                        translationX = offset.x; translationY = offset.y
                    },
                )
            }
        }
    }
}

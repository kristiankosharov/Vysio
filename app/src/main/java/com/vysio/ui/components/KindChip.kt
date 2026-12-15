package com.vysio.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.vysio.data.model.NoteKind
import com.vysio.ui.theme.VysioColors

/** Each kind of note has its own gradient, used on chips, thumbnails and shadows. */
fun NoteKind.accent(): List<Color> = when (this) {
    NoteKind.BILL -> listOf(VysioColors.Coral, VysioColors.Orange)
    NoteKind.INVITE -> listOf(VysioColors.Pink, VysioColors.Lilac)
    NoteKind.WHITEBOARD -> listOf(VysioColors.Teal, VysioColors.Sky)
    NoteKind.HANDWRITTEN -> listOf(VysioColors.Gold, VysioColors.Orange)
    NoteKind.OTHER -> listOf(VysioColors.Violet, VysioColors.Lilac)
}

/** White text is too faint on gold, so that one gets dark text. */
fun NoteKind.onAccent(): Color = if (this == NoteKind.HANDWRITTEN) VysioColors.OnGold else Color.White

fun NoteKind.label(): String = wire.replaceFirstChar { it.uppercase() }

/** A label, not a button: nothing happens on tap. With [count], it reads "Bill · 3". */
@Composable
fun KindChip(kind: NoteKind, modifier: Modifier = Modifier, count: Int? = null) {
    Text(
        if (count == null) kind.label() else "${kind.label()} · $count",
        modifier
            .clip(CircleShape)
            .background(Brush.horizontalGradient(kind.accent()))
            .padding(horizontal = 12.dp, vertical = 5.dp),
        color = kind.onAccent(),
        style = MaterialTheme.typography.labelMedium,
    )
}

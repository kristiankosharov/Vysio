package com.vysio.ui.notes

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.vysio.ui.components.VysioIcons
import com.vysio.ui.theme.VysioColors

/** The bottom bar's slots, left to right. Ask is the main thing you do with notes, so it sits in the middle. */
enum class NotesBarItem(val label: String) {
    SEARCH("Search"),
    ASK("Ask"),
    ADD("Add note");

    companion object {
        val center: NotesBarItem get() = entries[entries.size / 2]

        /** What the + button says: it opens the photo actions, and closes them again as ×. */
        fun addLabel(open: Boolean): String = if (open) "Close" else ADD.label
    }
}

/** A floating glass bar: Search, a raised breathing Ask button, and + for a new photo. */
@Composable
fun NotesBottomBar(
    addOpen: Boolean,
    onSearch: () -> Unit,
    onAsk: () -> Unit,
    onToggleAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
        Surface(
            Modifier.fillMaxWidth().height(68.dp),
            shape = RoundedCornerShape(34.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.94f),
            shadowElevation = 12.dp,
        ) {
            Row(Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                NotesBarItem.entries.forEach { item ->
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        when (item) {
                            NotesBarItem.SEARCH -> SideAction(item.label, VysioIcons.Search, onSearch)
                            NotesBarItem.ASK -> Unit // drawn on top, raised out of the bar
                            NotesBarItem.ADD -> AddButton(addOpen, onToggleAdd)
                        }
                    }
                }
            }
        }
        AskButton(onAsk, Modifier.offset(y = (-6).dp)) // its label lines up with the other two
    }
}

@Composable
private fun SideAction(label: String, icon: ImageVector, onClick: () -> Unit) {
    Column(
        Modifier.clip(RoundedCornerShape(16.dp)).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 14.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) { // same size as the + circle
            Icon(icon, contentDescription = null, tint = VysioColors.Violet, modifier = Modifier.size(26.dp))
        }
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** The + that used to float bottom-right: turns into × and springs out "Take a photo" / "Choose a photo". */
@Composable
private fun AddButton(open: Boolean, onToggle: () -> Unit) {
    val rotation by animateFloatAsState(
        if (open) 135f else 0f,
        spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessLow),
        label = "rotation",
    )
    val label = NotesBarItem.addLabel(open)
    Column(
        Modifier.clip(RoundedCornerShape(16.dp)).clickable(role = Role.Button, onClickLabel = label, onClick = onToggle).padding(horizontal = 10.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(32.dp).clip(CircleShape).background(Brush.linearGradient(listOf(VysioColors.Teal, VysioColors.Sky))),
            contentAlignment = Alignment.Center,
        ) {
            Icon(VysioIcons.Add, contentDescription = label, tint = Color.White, modifier = Modifier.size(22.dp).graphicsLayer { rotationZ = rotation })
        }
        Text(NotesBarItem.ADD.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Big, raised and breathing: the first thing the eye finds. */
@Composable
private fun AskButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = listOf(VysioColors.Pink, VysioColors.Violet)
    val breath by rememberInfiniteTransition(label = "breath").animateFloat(
        0.9f, 1.2f, infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "halo",
    )
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(contentAlignment = Alignment.Center) {
            Box(
                Modifier.size(64.dp).graphicsLayer { scaleX = breath; scaleY = breath; alpha = 0.3f }
                    .clip(CircleShape).background(Brush.linearGradient(colors)),
            )
            Box(
                Modifier
                    .size(64.dp)
                    .shadow(16.dp, CircleShape, ambientColor = VysioColors.Pink, spotColor = VysioColors.Violet)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(colors))
                    .clickable(role = Role.Button, onClickLabel = "Ask your notes", onClick = onClick),
                contentAlignment = Alignment.Center,
            ) { Icon(VysioIcons.Ask, contentDescription = "Ask your notes", tint = Color.White, modifier = Modifier.size(28.dp)) }
        }
        Text(NotesBarItem.ASK.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

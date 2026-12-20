package com.vysio.ui.navigation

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
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.vysio.ui.components.VysioIcons
import com.vysio.ui.theme.VysioColors

/** A floating glass bar: Notes, Tasks, the raised breathing Vysio button, Search, and + for a new photo. */
@Composable
fun VysioBottomBar(
    selected: Tab,
    overdue: Int,
    addOpen: Boolean,
    onSelect: (Tab) -> Unit,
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
            Row(Modifier.padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                BarItem.entries.forEach { item ->
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        when (item) {
                            BarItem.NOTES -> TabButton(item, VysioIcons.Notes, selected == Tab.NOTES, null) { onSelect(Tab.NOTES) }
                            BarItem.TASKS -> TabButton(item, VysioIcons.Tasks, selected == Tab.TASKS, BarItem.badge(overdue)) { onSelect(Tab.TASKS) }
                            BarItem.VYSIO -> Unit // drawn on top, raised out of the bar
                            BarItem.SEARCH -> TabButton(item, VysioIcons.Search, selected == Tab.SEARCH, null) { onSelect(Tab.SEARCH) }
                            BarItem.ADD -> AddButton(addOpen, onToggleAdd)
                        }
                    }
                }
            }
        }
        VysioButton(selected == Tab.VYSIO, { onSelect(Tab.VYSIO) }, Modifier.offset(y = (-10).dp)) // its label lines up with the others
    }
}

@Composable
private fun TabButton(item: BarItem, icon: ImageVector, isSelected: Boolean, badge: String?, onClick: () -> Unit) {
    val tint = if (isSelected) VysioColors.Violet else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        Modifier
            .clip(RoundedCornerShape(16.dp))
            .semantics { selected = isSelected }
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) { // same size as the + circle
            Box(
                Modifier.size(width = 48.dp, height = 30.dp).clip(CircleShape)
                    .background(if (isSelected) VysioColors.Violet.copy(alpha = 0.12f) else Color.Transparent),
            )
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
            badge?.let {
                Box(
                    Modifier.align(Alignment.TopEnd).offset(x = 8.dp, y = (-2).dp).clip(CircleShape)
                        .background(MaterialTheme.colorScheme.error).padding(horizontal = 5.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onError) }
            }
        }
        Text(
            item.label,
            style = MaterialTheme.typography.labelMedium,
            color = tint,
            fontWeight = if (isSelected) FontWeight.Bold else null,
        )
    }
}

/** The + that springs out "Take a photo" / "Choose a photo", and turns into ×. */
@Composable
private fun AddButton(open: Boolean, onToggle: () -> Unit) {
    val rotation by animateFloatAsState(
        if (open) 135f else 0f,
        spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessLow),
        label = "rotation",
    )
    val label = BarItem.addLabel(open)
    Column(
        Modifier.clip(RoundedCornerShape(16.dp)).clickable(role = Role.Button, onClickLabel = label, onClick = onToggle).padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(32.dp).clip(CircleShape).background(Brush.linearGradient(listOf(VysioColors.Teal, VysioColors.Sky))),
            contentAlignment = Alignment.Center,
        ) {
            Icon(VysioIcons.Add, contentDescription = label, tint = Color.White, modifier = Modifier.size(22.dp).graphicsLayer { rotationZ = rotation })
        }
        Text("Add", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Big, raised and breathing: the first thing the eye finds. Ask your notes, or give Vysio a goal. */
@Composable
private fun VysioButton(isSelected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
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
                    .semantics { selected = isSelected }
                    .clickable(role = Role.Tab, onClickLabel = "Ask Vysio or give it a goal", onClick = onClick),
                contentAlignment = Alignment.Center,
            ) { Icon(VysioIcons.Assistant, contentDescription = BarItem.VYSIO.label, tint = Color.White, modifier = Modifier.size(28.dp)) }
        }
        Text(
            BarItem.VYSIO.label,
            style = MaterialTheme.typography.labelMedium,
            color = if (isSelected) VysioColors.Violet else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (isSelected) FontWeight.Bold else null,
        )
    }
}

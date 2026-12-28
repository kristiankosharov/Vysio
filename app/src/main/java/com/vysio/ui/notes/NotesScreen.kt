package com.vysio.ui.notes

import com.vysio.BuildConfig

import android.content.Intent
import android.provider.Settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vysio.data.model.Note
import com.vysio.data.model.NoteKind
import com.vysio.ui.components.KindChip
import com.vysio.ui.components.OrdersBadge
import com.vysio.domain.usecase.looksLikeOrders
import com.vysio.ui.components.Thumbnail
import com.vysio.ui.components.VysioIcons
import com.vysio.ui.components.VysioMark
import com.vysio.ui.components.accent
import com.vysio.ui.components.enterAnimation
import com.vysio.ui.components.formatAmount
import com.vysio.ui.components.pretty
import com.vysio.ui.theme.BrandBrush
import com.vysio.ui.theme.BrandTextBrush
import com.vysio.ui.theme.VysioColors

@Composable
fun NotesScreen(
    notes: List<Note>,
    onTakePhoto: () -> Unit,
    onChoosePhoto: () -> Unit,
    onOpenNote: (Long) -> Unit,
    menuOpen: Boolean,
    onMenuOpenChange: (Boolean) -> Unit,
    onOpenMemory: () -> Unit,
    onOpenPhotoLab: () -> Unit,
    onOpenMeaningLab: () -> Unit,
    onOpenSearchTest: () -> Unit,
    onOpenExam: () -> Unit,
    onOpenAttackLab: () -> Unit,
    onOpenCosts: () -> Unit,
    onOpenHealth: () -> Unit = {},
    onOpenThisWeek: () -> Unit = {},
    onOpenProduction: () -> Unit = {},
) {
    val more = MoreActions(
        onOpenMemory, onOpenPhotoLab, onOpenMeaningLab, onOpenSearchTest, onOpenExam, onOpenAttackLab, onOpenCosts,
        onOpenHealth, onOpenThisWeek, onOpenProduction,
    )
    // Cards stagger in the first time they're shown, not every time they scroll back into view.
    val seen = remember { mutableSetOf<Long>() }

    Box(Modifier.fillMaxSize()) {
        if (notes.isEmpty()) {
            EmptyNotes(Modifier.fillMaxSize().safeDrawingPadding())
            MoreMenu(more, Modifier.align(Alignment.TopEnd).safeDrawingPadding().padding(16.dp))
        } else {
            val bars = WindowInsets.systemBars.asPaddingValues()
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 20.dp, end = 20.dp,
                    top = bars.calculateTopPadding() + 16.dp,
                    bottom = bars.calculateBottomPadding() + 120.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "header") { Header(notes, more, Modifier.padding(bottom = 8.dp).enterAnimation()) }
                itemsIndexed(notes, key = { _, note -> note.id }) { index, note ->
                    val firstTime = remember { seen.add(note.id) }
                    NoteCard(note, { onOpenNote(note.id) }, Modifier.animateItem().enterAnimation(index + 1, enabled = firstTime))
                }
            }
        }

        // Dim the list while the snap menu is open; a tap anywhere closes it.
        val scrim by animateFloatAsState(if (menuOpen) 1f else 0f, tween(250), label = "scrim")
        if (scrim > 0f) {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = scrim }
                    .background(Color.Black.copy(alpha = 0.4f))
                    .pointerInput(Unit) { detectTapGestures { onMenuOpenChange(false) } },
            )
        }

        PhotoActions(
            open = menuOpen,
            onTakePhoto = { onMenuOpenChange(false); onTakePhoto() },
            onChoosePhoto = { onMenuOpenChange(false); onChoosePhoto() },
            modifier = Modifier.align(Alignment.BottomEnd).safeDrawingPadding().padding(end = 16.dp, bottom = 100.dp),
        )
    }
}

@Composable
private fun Header(
    notes: List<Note>,
    more: MoreActions,
    modifier: Modifier = Modifier) {
    val counts = notes.groupingBy { it.kind }.eachCount()
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            VysioMark(Modifier.size(44.dp))
            Text("Vysio", Modifier.weight(1f), style = MaterialTheme.typography.displaySmall.copy(brush = BrandTextBrush))
            MoreMenu(more)
        }
        Text(
            "${if (notes.size == 1) "1 note" else "${notes.size} notes"} · snap it, I'll read it",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(top = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            NoteKind.entries.forEach { kind -> counts[kind]?.let { KindChip(kind, count = it) } }
        }
    }
}

@Composable
private fun NoteCard(note: Note, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val accent = note.kind.accent()
    val shape = RoundedCornerShape(24.dp)
    val facts = listOfNotNull(
        note.date?.pretty(),
        note.amount?.let(::formatAmount),
        note.todos.size.takeIf { it > 0 }?.let { if (it == 1) "1 to-do" else "$it to-dos" },
    )
    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .shadow(10.dp, shape, ambientColor = accent.first(), spotColor = accent.last()),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        Row(
            Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Thumbnail(note.photoPath, accent)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(note.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (facts.isNotEmpty()) {
                    Text(
                        facts.joinToString("  ·  "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                if (remember(note.text) { looksLikeOrders(note.text) }) OrdersBadge()
            }
            KindChip(note.kind)
        }
    }
}

@Composable
private fun EmptyNotes(modifier: Modifier = Modifier) {
    Column(
        modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        VysioMark(Modifier.size(170.dp).enterAnimation(0))
        Text(
            "Point. Snap. Done.",
            Modifier.enterAnimation(1),
            style = MaterialTheme.typography.headlineMedium.copy(brush = BrandTextBrush),
        )
        Text(
            "Snap a bill, an invite or a whiteboard.\nI'll turn it into a tidy note.",
            Modifier.enterAnimation(2),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Row(Modifier.enterAnimation(3), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(NoteKind.BILL, NoteKind.INVITE, NoteKind.WHITEBOARD).forEach { KindChip(it) }
        }
    }
}

/** What the ⋮ menu opens: things you need now and then, kept out of the main path. */
private class MoreActions(
    val onOpenMemory: () -> Unit,
    val onOpenPhotoLab: () -> Unit,
    val onOpenMeaningLab: () -> Unit,
    val onOpenSearchTest: () -> Unit,
    val onOpenExam: () -> Unit,
    val onOpenAttackLab: () -> Unit,
    val onOpenCosts: () -> Unit,
    val onOpenHealth: () -> Unit,
    val onOpenThisWeek: () -> Unit,
    val onOpenProduction: () -> Unit,
)

/** Top right: Memory, notification settings, and the labs. */
@Composable
private fun MoreMenu(actions: MoreActions, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        Surface(
            onClick = { open = true },
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.85f),
            shadowElevation = 2.dp,
            modifier = Modifier.size(40.dp),
        ) {
            Box(contentAlignment = Alignment.Center) { Icon(VysioIcons.More, contentDescription = "More") }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, shape = RoundedCornerShape(20.dp)) {
            val close = { open = false }
            MenuItem("This week", VysioIcons.Dashboard, listOf(VysioColors.Violet, VysioColors.Sky), close, actions.onOpenThisWeek)
            MenuItem("Memory", VysioIcons.Memory, listOf(VysioColors.Lilac, VysioColors.Violet), close, actions.onOpenMemory)
            MenuItem("Notifications", VysioIcons.Bell, listOf(VysioColors.Orange, VysioColors.Gold), close) {
                context.startActivity(
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                )
            }
            HorizontalDivider(Modifier.padding(vertical = 4.dp))
            Text(
                "Labs",
                Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            MenuItem("Photo size lab", VysioIcons.Science, listOf(VysioColors.Teal, VysioColors.Sky), close, actions.onOpenPhotoLab)
            MenuItem("Meaning lab", VysioIcons.Sparkle, listOf(VysioColors.Violet, VysioColors.Pink), close, actions.onOpenMeaningLab)
            MenuItem("Search test", VysioIcons.Search, listOf(VysioColors.Sky, VysioColors.Violet), close, actions.onOpenSearchTest)
            // The exam calls Gemini once a question: a debug build only.
            if (BuildConfig.DEBUG) MenuItem("Exam", VysioIcons.Science, listOf(VysioColors.Gold, VysioColors.Coral), close, actions.onOpenExam)
            if (BuildConfig.DEBUG) MenuItem("Attack lab", VysioIcons.Warning, listOf(VysioColors.Coral, VysioColors.Pink), close, actions.onOpenAttackLab)
            if (BuildConfig.DEBUG) MenuItem("Costs", VysioIcons.Euro, listOf(VysioColors.Teal, VysioColors.Gold), close, actions.onOpenCosts)
            if (BuildConfig.DEBUG) MenuItem("AI health", VysioIcons.Pulse, listOf(VysioColors.Teal, VysioColors.Violet), close, actions.onOpenHealth)
            if (BuildConfig.DEBUG) MenuItem("Production", VysioIcons.Rocket, listOf(VysioColors.Pink, VysioColors.Orange), close, actions.onOpenProduction)
        }
    }
}

@Composable
private fun MenuItem(text: String, icon: ImageVector, colors: List<Color>, close: () -> Unit, onClick: () -> Unit) {
    DropdownMenuItem(text = { Text(text) }, leadingIcon = { LabIcon(icon, colors) }, onClick = { close(); onClick() })
}

/** A round gradient search button: search by words and by meaning. */
@Composable
private fun LabIcon(icon: ImageVector, colors: List<Color>) {
    Box(
        Modifier.size(28.dp).clip(CircleShape).background(Brush.linearGradient(colors)),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp)) }
}

/** The two photo actions, springing up above the bar's + button. */
@Composable
private fun PhotoActions(
    open: Boolean,
    onTakePhoto: () -> Unit,
    onChoosePhoto: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier, horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        MiniAction(open, 1, "Choose a photo", VysioIcons.Gallery, listOf(VysioColors.Teal, VysioColors.Sky), onChoosePhoto)
        MiniAction(open, 0, "Take a photo", VysioIcons.Camera, listOf(VysioColors.Pink, VysioColors.Coral), onTakePhoto)
    }
}

@Composable
private fun MiniAction(
    visible: Boolean,
    index: Int,
    label: String,
    icon: ImageVector,
    colors: List<Color>,
    onClick: () -> Unit,
) {
    val corner = TransformOrigin(1f, 1f)
    AnimatedVisibility(
        visible,
        enter = fadeIn(tween(180, delayMillis = index * 60)) +
            slideInVertically(spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow)) { it / 2 } +
            scaleIn(spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow), initialScale = 0.6f, transformOrigin = corner),
        exit = fadeOut(tween(120)) + scaleOut(tween(120), targetScale = 0.6f, transformOrigin = corner),
    ) {
        Surface(
            onClick = onClick,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            shadowElevation = 8.dp,
        ) {
            Row(
                Modifier.padding(start = 20.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(label, style = MaterialTheme.typography.titleSmall)
                Box(
                    Modifier.size(44.dp).clip(CircleShape).background(Brush.linearGradient(colors)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                }
            }
        }
    }
}

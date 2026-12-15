package com.vysio.ui.review

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.vysio.data.model.Note
import com.vysio.domain.model.NoteDraft
import com.vysio.ui.components.GeminiNotice
import com.vysio.ui.components.GradientButton
import com.vysio.ui.components.KindChip
import com.vysio.ui.components.UnsureCard
import com.vysio.ui.components.VysioIcons
import com.vysio.ui.components.VysioMark
import com.vysio.ui.components.ZoomDialog
import com.vysio.ui.components.accent
import com.vysio.ui.components.enterAnimation
import com.vysio.ui.components.formatAmount
import com.vysio.ui.components.pretty
import com.vysio.ui.components.rememberPhoto
import com.vysio.ui.components.toUtcMillis
import com.vysio.ui.components.utcMillisToLocalDate
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewScreen(note: Note, unsure: List<String>, onSave: (NoteDraft) -> Unit, onDiscard: () -> Unit) {
    // rememberSaveable: the user's edits survive rotation. Keyed on the photo, so a new snap starts fresh.
    val key = note.photoPath
    var title by rememberSaveable(key) { mutableStateOf(note.title) }
    var date by rememberSaveable(key) { mutableStateOf(note.date?.toString()) } // ISO text: always saveable
    var amount by rememberSaveable(key) { mutableStateOf(note.amount?.let(::formatAmount).orEmpty()) }
    var todos by rememberSaveable(key) { mutableStateOf(note.todos.joinToString("\n")) }
    var text by rememberSaveable(key) { mutableStateOf(note.text) }
    var zoomed by rememberSaveable(key) { mutableStateOf(false) }
    var pickingDate by rememberSaveable(key) { mutableStateOf(false) }
    val pickedDate = date?.let(LocalDate::parse)

    val accent = note.kind.accent()

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Check what I read", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Fix anything I got wrong",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = { IconButton(onClick = onDiscard) { Icon(VysioIcons.Close, contentDescription = "Discard") } },
                actions = { KindChip(note.kind, Modifier.padding(end = 16.dp)) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
        bottomBar = {
            ReviewActions(
                onDiscard = onDiscard,
                onSave = { onSave(NoteDraft(title, pickedDate, amount, todos, text)) },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ReviewPhoto(note.photoPath, accent, onClick = { zoomed = true }, modifier = Modifier.enterAnimation(0))
            if (unsure.isNotEmpty()) UnsureCard(unsure, Modifier.enterAnimation(1))

            FieldCard(Modifier.enterAnimation(2)) {
                OutlinedTextField(
                    title, { title = it }, Modifier.fillMaxWidth(),
                    label = { Text("Title") }, singleLine = true, shape = FieldShape,
                )
                DateField(pickedDate, onPick = { pickingDate = true }, onClear = { date = null })
                OutlinedTextField(
                    amount, { amount = it }, Modifier.fillMaxWidth(),
                    label = { Text("Amount") },
                    singleLine = true,
                    shape = FieldShape,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
            }
            FieldCard(Modifier.enterAnimation(3)) {
                OutlinedTextField(
                    todos, { todos = it }, Modifier.fillMaxWidth(),
                    label = { Text("To-dos, one per line") }, minLines = 2, shape = FieldShape,
                )
                OutlinedTextField(
                    text, { text = it }, Modifier.fillMaxWidth(),
                    label = { Text("Text") }, minLines = 4, shape = FieldShape,
                )
            }

            GeminiNotice(Modifier.padding(horizontal = 4.dp).enterAnimation(4))
            Spacer(Modifier.height(8.dp))
        }
    }

    if (zoomed && note.photoPath != null) ZoomDialog(note.photoPath) { zoomed = false }

    if (pickingDate) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = pickedDate?.toUtcMillis())
        DatePickerDialog(
            onDismissRequest = { pickingDate = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { date = utcMillisToLocalDate(it).toString() }
                    pickingDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickingDate = false }) { Text("Cancel") } },
        ) { DatePicker(pickerState) }
    }
}

private val FieldShape = RoundedCornerShape(16.dp)

@Composable
private fun FieldCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.9f),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

/** The photo as a hero card with a ring in the note's colours. Fades in once decoded; tap to zoom. */
@Composable
private fun ReviewPhoto(path: String?, accent: List<Color>, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val photo = rememberPhoto(path, maxSide = 1024)
    val shape = RoundedCornerShape(28.dp)
    Box(
        modifier
            .fillMaxWidth()
            .height(260.dp)
            .shadow(18.dp, shape, ambientColor = accent.last(), spotColor = accent.first())
            .clip(shape)
            .background(Brush.linearGradient(accent.map { it.copy(alpha = 0.25f) }))
            .border(2.dp, Brush.linearGradient(accent), shape)
            .clickable(enabled = photo != null, onClickLabel = "Zoom", onClick = onClick),
    ) {
        Crossfade(photo, label = "photo") { loaded ->
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (loaded != null) {
                    Image(
                        loaded,
                        contentDescription = "The photo. Tap to zoom",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    VysioMark(Modifier.size(72.dp))
                }
            }
        }
        if (photo != null) {
            Surface(
                Modifier.align(Alignment.BottomEnd).padding(12.dp),
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.45f),
                contentColor = Color.White,
            ) {
                Text("Tap to zoom", Modifier.padding(horizontal = 12.dp, vertical = 6.dp), style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun DateField(date: LocalDate?, onPick: () -> Unit, onClear: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            onClick = onPick,
            modifier = Modifier.weight(1f).heightIn(min = 56.dp),
            shape = FieldShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ) {
            Row(
                Modifier.padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(VysioIcons.Event, contentDescription = null)
                Text(date?.pretty() ?: "Add a date", style = MaterialTheme.typography.titleSmall)
            }
        }
        AnimatedVisibility(date != null, enter = scaleIn() + fadeIn(), exit = scaleOut() + fadeOut()) {
            IconButton(onClick = onClear) { Icon(VysioIcons.Close, contentDescription = "Clear date") }
        }
    }
}

@Composable
private fun ReviewActions(onDiscard: () -> Unit, onSave: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shadowElevation = 12.dp,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedButton(onClick = onDiscard, modifier = Modifier.weight(1f).heightIn(min = 52.dp), shape = CircleShape) {
                Text("Discard")
            }
            GradientButton("Save", onSave, Modifier.weight(1f), icon = VysioIcons.Check)
        }
    }
}

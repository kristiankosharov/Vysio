package com.vysio.ui.detail

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.vysio.data.model.Note
import com.vysio.domain.model.SIMILAR_LIMIT
import com.vysio.domain.model.SimilarNote
import com.vysio.domain.usecase.findQuote
import com.vysio.ui.components.KindChip
import com.vysio.ui.components.OrdersBadge
import com.vysio.domain.usecase.looksLikeOrders
import com.vysio.ui.components.ModelMissingCard
import com.vysio.ui.components.ScoreBar
import com.vysio.ui.components.VysioIcons
import com.vysio.ui.components.ZoomDialog
import com.vysio.ui.components.accent
import com.vysio.ui.components.enterAnimation
import com.vysio.ui.components.formatAmount
import com.vysio.ui.components.formatScore
import com.vysio.ui.components.pretty
import com.vysio.ui.components.rememberPhoto
import com.vysio.ui.theme.VysioColors

/** One ViewModel per note (keyed by id), so going from note to similar note and back keeps each. */
@Composable
fun NoteDetailRoute(
    noteId: Long,
    onBack: () -> Unit,
    onOpenNote: (Long) -> Unit,
    highlight: String? = null,
    vm: NoteDetailViewModel = hiltViewModel(key = "note-$noteId"),
) {
    LaunchedEffect(noteId) { vm.show(noteId) }
    val state by vm.state
    NoteDetailScreen(state, onBack = onBack, onOpenNote = onOpenNote, onRetrySimilar = vm::refreshSimilar, highlight = highlight)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteDetailScreen(
    state: NoteDetailState,
    onBack: () -> Unit,
    onOpenNote: (Long) -> Unit,
    onRetrySimilar: () -> Unit,
    highlight: String? = null,
) {
    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = { IconButton(onClick = onBack) { Icon(VysioIcons.Back, contentDescription = "Back") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
    ) { padding ->
        val note = state.note
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .animateContentSize(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when {
                note != null -> {
                    NoteBody(note, highlight, Modifier.enterAnimation(0))
                    SimilarSection(state.similar, onOpenNote, onRetrySimilar, Modifier.enterAnimation(1))
                }
                !state.loading -> Text(
                    "This note is gone.",
                    Modifier.padding(24.dp),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun NoteBody(note: Note, highlight: String?, modifier: Modifier = Modifier) {
    val marker = MaterialTheme.colorScheme.tertiaryContainer
    // The quote an answer cited, marked where it really is: in the title or in the text.
    val titleMark = remember(note.title, highlight) { highlight?.let { findQuote(note.title, it) } }
    val textMark = remember(note.text, highlight) { highlight?.let { findQuote(note.text, it) } }
    var zoom by rememberSaveable { mutableStateOf(false) }
    val photo = rememberPhoto(note.photoPath, maxSide = 1200)
    val facts = listOfNotNull(
        note.date?.pretty(),
        note.amount?.let(::formatAmount),
    )
    DetailCard(modifier) {
        if (photo != null) {
            Image(
                photo,
                contentDescription = "Photo of the note",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 220.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { zoom = true },
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KindChip(note.kind)
            if (facts.isNotEmpty()) {
                Text(
                    facts.joinToString("  ·  "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Text(note.title.marked(titleMark, marker), style = MaterialTheme.typography.headlineSmall)
        if (remember(note.text) { looksLikeOrders(note.text) }) OrdersBadge()
        if (note.text.isNotBlank()) {
            // Long notes fold to a few lines, so "Similar notes" stays close.
            var expanded by rememberSaveable { mutableStateOf(textMark != null) } // the quote may be past line 6
            var overflows by remember { mutableStateOf(false) }
            Text(
                note.text.marked(textMark, marker),
                style = MaterialTheme.typography.bodyLarge,
                maxLines = if (expanded) Int.MAX_VALUE else 6,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { if (!expanded) overflows = it.hasVisualOverflow },
            )
            if (overflows || expanded) {
                TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "Show less" else "Show all") }
            }
        }
        if (note.todos.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                note.todos.forEach { todo ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(Brush.linearGradient(note.kind.accent())))
                        Text(todo, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
    if (zoom && note.photoPath != null) ZoomDialog(note.photoPath) { zoom = false }
}

private fun String.marked(range: IntRange?, color: Color): AnnotatedString = buildAnnotatedString {
    append(this@marked)
    if (range != null) addStyle(SpanStyle(background = color, fontWeight = FontWeight.SemiBold), range.first, range.last + 1)
}

@Composable
private fun SimilarSection(
    similar: SimilarState,
    onOpenNote: (Long) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(VysioIcons.Sparkle, contentDescription = null, tint = VysioColors.Lilac, modifier = Modifier.size(18.dp))
            Text("Similar notes", style = MaterialTheme.typography.titleMedium)
        }
        AnimatedContent(
            targetState = similar,
            contentKey = { it::class },
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "similar",
        ) { state ->
            when (state) {
                is SimilarState.Loading -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LinearProgressIndicator(Modifier.fillMaxWidth().clip(CircleShape))
                    Text(
                        if (state.firstLoad) "Loading the meaning model… the first time takes a few seconds"
                        else "Finding notes that mean the same…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                is SimilarState.ModelMissing -> ModelMissingCard(state.folder, onCheckAgain = onRetry)
                is SimilarState.Failed -> DetailCard {
                    Text("Couldn't compare notes: ${state.message}", style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = onRetry, modifier = Modifier.align(Alignment.End)) { Text("Try again") }
                }
                is SimilarState.Found -> if (state.notes.isEmpty()) {
                    Text(
                        "Nothing close enough yet (scores below ${formatScore(SIMILAR_LIMIT)} are hidden).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        state.notes.forEachIndexed { i, similar ->
                            SimilarCard(similar, { onOpenNote(similar.note.id) }, Modifier.enterAnimation(i))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SimilarCard(similar: SimilarNote, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val accent = similar.note.kind.accent()
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.92f),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    similar.note.title,
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(formatScore(similar.score), style = MaterialTheme.typography.titleMedium, color = accent.last())
            }
            ScoreBar(similar.score, colors = accent, height = 6.dp)
        }
    }
}

@Composable
private fun DetailCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.92f),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

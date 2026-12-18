package com.vysio.ui.ask

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.vysio.domain.model.Citation
import com.vysio.domain.model.NotesAnswer
import com.vysio.ui.components.GlassCard
import com.vysio.ui.components.VysioIcons
import com.vysio.ui.components.enterAnimation
import com.vysio.ui.components.pretty
import com.vysio.ui.theme.VysioColors
import java.time.Instant
import java.time.ZoneId

@Composable
fun AskRoute(
    onBack: () -> Unit,
    onOpenNote: (id: Long, quote: String) -> Unit,
    onSearch: (String) -> Unit,
    vm: AskViewModel = hiltViewModel(),
) {
    val state by vm.state
    AskScreen(state, onBack = onBack, onAsk = vm::ask, onRetry = vm::retry, onOpenNote = onOpenNote, onSearch = onSearch)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AskScreen(
    state: AskState,
    onBack: () -> Unit,
    onAsk: (String) -> Unit,
    onRetry: () -> Unit,
    onOpenNote: (id: Long, quote: String) -> Unit,
    onSearch: (String) -> Unit,
) {
    var text by rememberSaveable { mutableStateOf("") }
    // A question that got no answer goes back in the field, so it isn't typed twice.
    LaunchedEffect(state.failed) { state.failed?.let { if (text.isBlank()) text = it.question } }
    val send = { if (text.isNotBlank() && state.working == null) { onAsk(text); text = "" } }

    // Follow the newest answer down.
    val list = rememberLazyListState()
    val count = state.exchanges.size + (if (state.working != null) 1 else 0) + (if (state.failed != null) 1 else 0)
    LaunchedEffect(count) { if (count > 0) list.animateScrollToItem(count - 1) }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text("Ask your notes", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(VysioIcons.Back, contentDescription = "Back") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).imePadding()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (count == 0) {
                    EmptyAsk(onAsk, Modifier.align(Alignment.Center).padding(24.dp))
                } else {
                    LazyColumn(
                        Modifier.fillMaxSize(),
                        state = list,
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        items(state.exchanges, key = { it.id }) { exchange ->
                            Column(Modifier.animateItem().enterAnimation(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                QuestionBubble(exchange.question)
                                when (val answer = exchange.answer) {
                                    is NotesAnswer.Grounded -> AnswerCard(answer, onOpenNote)
                                    is NotesAnswer.NotInNotes -> NotFoundCard(answer.why) { onSearch(exchange.question) }
                                    is NotesAnswer.Failed -> Unit // never stored: shown below as [FailedAsk]
                                }
                                SentLine(exchange.sent)
                            }
                        }
                        state.working?.let { working ->
                            item(key = "working") {
                                Column(Modifier.animateItem(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    QuestionBubble(working.question)
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        LinearProgressIndicator(Modifier.fillMaxWidth().clip(CircleShape))
                                        Text(
                                            stageLine(working.stage),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                        state.failed?.let { failed ->
                            item(key = "failed") {
                                Column(Modifier.animateItem().enterAnimation(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    QuestionBubble(failed.question)
                                    GlassCard {
                                        Text(failureLine(failed.reason), style = MaterialTheme.typography.bodyMedium)
                                        TextButton(
                                            onClick = { text = ""; onRetry() },
                                            modifier = Modifier.align(Alignment.End),
                                        ) { Text("Try again") }
                                    }
                                    SentLine(failed.sent)
                                }
                            }
                        }
                    }
                }
            }

            Row(
                Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Ask about your notes") },
                    shape = RoundedCornerShape(28.dp),
                    maxLines = 4,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { send() }),
                )
                FilledIconButton(
                    onClick = send,
                    enabled = text.isNotBlank() && state.working == null,
                    modifier = Modifier.size(52.dp),
                ) { Icon(VysioIcons.Send, contentDescription = "Send") }
            }
        }
    }
}

@Composable
private fun EmptyAsk(onAsk: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(VysioIcons.Ask, contentDescription = null, tint = VysioColors.Violet, modifier = Modifier.size(40.dp))
        Text("Ask anything your notes know.", style = MaterialTheme.typography.titleMedium)
        Text(
            "Answers come only from your notes, with the words they came from.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
            exampleQuestions.forEach { q -> SuggestionChip(onClick = { onAsk(q) }, label = { Text(q) }) }
        }
    }
}

@Composable
private fun QuestionBubble(question: String) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
        Surface(
            shape = RoundedCornerShape(20.dp, 20.dp, 4.dp, 20.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.widthIn(max = 300.dp),
        ) {
            Text(question, Modifier.padding(horizontal = 14.dp, vertical = 10.dp), style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun AnswerCard(answer: NotesAnswer.Grounded, onOpenNote: (Long, String) -> Unit) {
    GlassCard {
        Text(answer.text, style = MaterialTheme.typography.bodyLarge)
        Text("From your notes:", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        answer.citations.forEach { CitationRow(it) { onOpenNote(it.source.note.id, it.quote) } }
    }
}

@Composable
private fun CitationRow(citation: Citation, onClick: () -> Unit) {
    val note = citation.source.note
    val date = note.date ?: Instant.ofEpochMilli(note.createdAt).atZone(ZoneId.systemDefault()).toLocalDate()
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "[${citation.source.number}] ${note.title}",
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(date.pretty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("“${citation.quote}”", style = MaterialTheme.typography.bodyMedium, fontStyle = FontStyle.Italic)
        }
    }
}

/** Calm and grey: not finding it is a fine answer. */
@Composable
private fun NotFoundCard(why: String, onSearch: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("I couldn't find that in your notes", style = MaterialTheme.typography.titleSmall)
            Text(why, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton(onClick = onSearch, modifier = Modifier.align(Alignment.End)) {
                Icon(VysioIcons.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("Search instead", Modifier.padding(start = 6.dp))
            }
        }
    }
}

@Composable
private fun SentLine(sent: Int) {
    sentLine(sent)?.let {
        Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

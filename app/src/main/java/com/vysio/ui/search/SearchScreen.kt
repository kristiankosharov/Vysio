package com.vysio.ui.search

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.vysio.domain.model.SearchMode
import com.vysio.domain.model.SearchResult
import com.vysio.ui.components.GlassCard
import com.vysio.ui.components.KindChip
import com.vysio.ui.components.ModelMissingCard
import com.vysio.ui.components.VysioIcons
import com.vysio.ui.components.enterAnimation
import com.vysio.ui.components.matchLine
import com.vysio.ui.components.pretty
import java.time.Instant
import java.time.ZoneId

@Composable
fun SearchRoute(
    onBack: () -> Unit,
    onOpenNote: (Long) -> Unit,
    onOpenTest: () -> Unit,
    initialQuery: String = "",
    vm: SearchViewModel = hiltViewModel(),
) {
    LaunchedEffect(initialQuery) { vm.prefill(initialQuery) }
    val state by vm.state
    SearchScreen(
        state = state,
        initialQuery = initialQuery,
        onBack = onBack,
        onQueryChange = vm::onQueryChange,
        onModeChange = vm::onModeChange,
        onOpenNote = onOpenNote,
        onOpenTest = onOpenTest,
        onCheckModel = vm::recheckModel,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    state: SearchState,
    initialQuery: String = "",
    onBack: () -> Unit,
    onQueryChange: (String) -> Unit,
    onModeChange: (SearchMode) -> Unit,
    onOpenNote: (Long) -> Unit,
    onOpenTest: () -> Unit,
    onCheckModel: () -> Unit,
) {
    // The field lives here so typing never waits on the ViewModel; the ViewModel waits 300 ms to search.
    var text by rememberSaveable { mutableStateOf(initialQuery.ifEmpty { state.query }) }
    val focus = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (text.isEmpty()) focusRequester.requestFocus() }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text("Search", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(VysioIcons.Back, contentDescription = "Back") } },
                actions = { TextButton(onClick = onOpenTest) { Text("Test my search") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).imePadding()) {
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it; onQueryChange(it) },
                    modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                    placeholder = { Text("When is the dentist?") },
                    leadingIcon = { Icon(VysioIcons.Search, contentDescription = null) },
                    trailingIcon = {
                        if (state.searching) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        else if (text.isNotEmpty()) IconButton(onClick = { text = ""; onQueryChange("") }) {
                            Icon(VysioIcons.Close, contentDescription = "Clear")
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(28.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SearchMode.entries.forEach { mode ->
                        FilterChip(
                            selected = state.mode == mode,
                            onClick = { onModeChange(mode) },
                            label = { Text(mode.label) },
                        )
                    }
                }
                AnimatedVisibility(state.indexing, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        LinearProgressIndicator(Modifier.fillMaxWidth().clip(CircleShape))
                        Text(
                            "Indexing your notes…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                state.missingModelFolder?.let { folder ->
                    item(key = "model") { ModelMissingCard(folder, onCheckAgain = onCheckModel, modifier = Modifier.enterAnimation()) }
                }
                state.error?.let { message ->
                    item(key = "error") {
                        Text("Couldn't search: $message", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                    }
                }
                if (state.searched && state.results.isEmpty() && state.missingModelFolder == null && state.error == null) {
                    item(key = "empty") {
                        Text(
                            "Nothing close to that. Try other words.",
                            Modifier.fillMaxWidth().padding(top = 32.dp).enterAnimation(),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                itemsIndexed(state.results, key = { _, r -> r.note.id }) { index, result ->
                    ResultCard(result, onClick = { onOpenNote(result.note.id) }, Modifier.animateItem().enterAnimation(index))
                }
            }
        }
    }
}

@Composable
private fun ResultCard(result: SearchResult, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val note = result.note
    val date = note.date ?: Instant.ofEpochMilli(note.createdAt).atZone(ZoneId.systemDefault()).toLocalDate()
    GlassCard(modifier, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)) {
                Text(note.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(date.pretty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            KindChip(note.kind)
        }
        Text(result.hit.text, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
        Text(
            matchLine(result.hit.cosine, result.hit.words),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

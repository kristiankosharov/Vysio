package com.vysio.ui.memory

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.vysio.ui.components.VysioIcons
import com.vysio.ui.components.enterAnimation
import com.vysio.ui.theme.VysioColors

@Composable
fun MemoryRoute(onBack: () -> Unit, vm: MemoryViewModel = hiltViewModel()) {
    val state by vm.state
    MemoryScreen(state, onBack = onBack, onForget = vm::forget, onForgetAll = vm::forgetAll)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemoryScreen(state: MemoryState, onBack: () -> Unit, onForget: (String) -> Unit, onForgetAll: () -> Unit) {
    var confirm by rememberSaveable { mutableStateOf(false) }
    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text("Memory", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(VysioIcons.Back, contentDescription = "Back") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
    ) { padding ->
        val facts = state.facts
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                facts == null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                facts.isEmpty() -> NothingRemembered(Modifier.align(Alignment.Center).padding(32.dp))
                else -> Column(Modifier.fillMaxSize()) {
                    Text(
                        "Goals use these facts. You approved each one.",
                        Modifier.padding(horizontal = 20.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LazyColumn(
                        Modifier.weight(1f),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(facts, key = { it }) { fact -> FactRow(fact, { onForget(fact) }, Modifier.animateItem().enterAnimation()) }
                    }
                    OutlinedButton(
                        onClick = { confirm = true },
                        modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp),
                    ) { Text("Forget everything") }
                }
            }
        }
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Forget everything?") },
            text = { Text("Vysio will forget every fact it remembered about you. This can't be undone.") },
            confirmButton = { TextButton(onClick = { confirm = false; onForgetAll() }) { Text("Forget") } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun FactRow(fact: String, onForget: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.9f),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(fact, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            IconButton(onClick = onForget) { Icon(VysioIcons.Delete, contentDescription = "Forget \"$fact\"") }
        }
    }
}

@Composable
private fun NothingRemembered(modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(VysioIcons.Memory, contentDescription = null, tint = VysioColors.Lilac, modifier = Modifier.size(40.dp))
        Text("Nothing remembered yet", style = MaterialTheme.typography.titleMedium)
        Text(
            "When a goal teaches Vysio something lasting, like \"prefers reminders at 8 am\", it asks you first and keeps it here.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

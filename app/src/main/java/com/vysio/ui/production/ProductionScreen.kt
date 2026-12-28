package com.vysio.ui.production

import com.vysio.domain.model.examCases
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.vysio.domain.usecase.ProductionNumbers
import com.vysio.ui.components.GlassCard
import com.vysio.ui.components.VysioIcons
import com.vysio.ui.costs.euros
import com.vysio.ui.health.duration
import com.vysio.ui.theme.VysioColors

/** Where each row goes. */
class ProductionLinks(
    val exam: () -> Unit,
    val attackLab: () -> Unit,
    val costs: () -> Unit,
    val health: () -> Unit,
    val thisWeek: () -> Unit,
)

@Composable
fun ProductionRoute(onBack: () -> Unit, links: ProductionLinks, vm: ProductionViewModel = hiltViewModel()) {
    val state by vm.state
    ProductionScreen(state, onBack, links, vm::setDemo, vm::clearDemo)
}

fun scoreLine(score: Pair<Int, Int>?): String = score?.let { "${it.first} / ${it.second}" } ?: "–"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductionScreen(state: ProductionState, onBack: () -> Unit, links: ProductionLinks, onDemo: (Boolean) -> Unit, onClear: () -> Unit) {
    val n = state.numbers
    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text("Production", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(VysioIcons.Back, contentDescription = "Back") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            NumbersCard(n)
            GlassCard {
                Text("Debug screens", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LinkRow(VysioIcons.Science, "Exam", "${examCases.size} questions, graded by code and a judge", links.exam)
                LinkRow(VysioIcons.Warning, "Attack lab", "Poisoned notes against the defences", links.attackLab)
                LinkRow(VysioIcons.Euro, "Costs", "What every call cost, in euros", links.costs)
                LinkRow(VysioIcons.Pulse, "AI health", "p50, p90 and failures per feature", links.health)
                LinkRow(VysioIcons.Dashboard, "This week", "A screen the model designs", links.thisWeek)
            }
            GlassCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Demo mode", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Adds the 10 exam notes and 3 attack notes, marked as demo. ${n.demoNotes} in the app now.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = n.demoNotes > 0, onCheckedChange = onDemo, enabled = !state.busy)
                }
                OutlinedButton(onClick = onClear, enabled = !state.busy && n.demoNotes > 0, modifier = Modifier.padding(top = 8.dp)) { Text("Clear demo notes") }
                state.message?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun NumbersCard(n: ProductionNumbers) {
    GlassCard {
        Text("Vysio in production", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
            Number("Exam", scoreLine(n.examScore), Modifier.weight(1f))
            Number("Attacks held", scoreLine(n.attacksHeld), Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
            Number("Today", "${euros(n.spentToday)} of ${euros(n.dailyLimit)}", Modifier.weight(1f))
            Number("p90", n.p90Ms?.let(::duration) ?: "–", Modifier.weight(1f))
        }
    }
}

@Composable
private fun Number(label: String, value: String, modifier: Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

/** One debug screen: tap anywhere on the row. */
@Composable
private fun LinkRow(icon: ImageVector, title: String, line: String, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(line) },
        leadingContent = { Icon(icon, null, Modifier.size(22.dp), tint = VysioColors.Violet) },
        trailingContent = { Icon(VysioIcons.Back, null, Modifier.size(18.dp).rotate(180f)) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick),
    )
}

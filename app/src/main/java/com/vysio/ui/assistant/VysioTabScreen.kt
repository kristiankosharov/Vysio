package com.vysio.ui.assistant

import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import com.vysio.ui.goals.GoalsRoute

/** The middle tab: one place to talk to Vysio. Ask for a question or one action, Goal for a multi-step job. */
@Composable
fun VysioTabScreen(onOpenNote: (id: Long, quote: String) -> Unit, onOpenTasks: () -> Unit) {
    var goal by rememberSaveable { mutableStateOf(false) }
    val header = @Composable {
        SingleChoiceSegmentedButtonRow(Modifier.padding(end = 16.dp)) {
            listOf("Ask", "Goal").forEachIndexed { i, label ->
                SegmentedButton(
                    selected = goal == (i == 1),
                    onClick = { goal = i == 1 },
                    shape = SegmentedButtonDefaults.itemShape(i, 2),
                ) { Text(label) }
            }
        }
    }
    // Both ViewModels live as long as the app: a chat or a running goal carries on when you switch.
    if (goal) GoalsRoute(header = header, onOpenTasks = onOpenTasks)
    else AssistantRoute(header = header, onOpenNote = onOpenNote)
}

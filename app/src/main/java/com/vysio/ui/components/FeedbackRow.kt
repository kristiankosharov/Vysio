package com.vysio.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.vysio.data.model.FeedbackReason

/** Where an answer's feedback is: not given, a thumbs down waiting for a reason, or sent (once). */
enum class FeedbackStage { NONE, WHY, SENT }

/** Day 26: thumbs up or down under an answer. After a thumbs down, a reason from a fixed list. */
@Composable
fun FeedbackRow(
    stage: FeedbackStage,
    onUp: () -> Unit,
    onDown: () -> Unit,
    onWhy: (FeedbackReason) -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedContent(stage, modifier, label = "feedback") { s ->
        when (s) {
            FeedbackStage.NONE -> Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Helpful?", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                IconButton(onClick = onUp) { Icon(VysioIcons.ThumbUp, contentDescription = "Helpful", Modifier.size(18.dp)) }
                IconButton(onClick = onDown) { Icon(VysioIcons.ThumbDown, contentDescription = "Not helpful", Modifier.size(18.dp)) }
            }
            FeedbackStage.WHY -> FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.Center) {
                Text(
                    "What was wrong?",
                    Modifier.align(Alignment.CenterVertically),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FeedbackReason.entries.forEach { r -> SuggestionChip(onClick = { onWhy(r) }, label = { Text(r.label) }) }
            }
            FeedbackStage.SENT -> Text("Thanks", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
    }
}

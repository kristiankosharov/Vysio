package com.vysio.ui.components

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat

/** A tool waiting for Allow or Don't allow. [isReminder]: Allow may need the notification permission. */
data class Approval(val text: String, val isReminder: Boolean)

/** Above the text field until the user chooses: nothing changes without a tap on Allow. */
@Composable
fun ApprovalCard(text: String, onAllow: () -> Unit, onDeny: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        shadowElevation = 6.dp,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Row(Modifier.align(Alignment.End), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onDeny) { Text("Don't allow") }
                Button(onClick = onAllow) { Text("Allow") }
            }
        }
    }
}

/**
 * The Allow action. For a reminder with notifications off it asks for the permission once on Android 13+;
 * after a no, or on older phones, [onNotificationsOff] lets the screen say so.
 */
@Composable
fun rememberAllow(approval: Approval?, onAnswer: (Boolean) -> Unit, onNotificationsOff: () -> Unit): () -> Unit {
    val context = LocalContext.current
    var asked by rememberSaveable { mutableStateOf(false) }
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) onNotificationsOff()
    }
    return {
        val reminder = approval?.isReminder == true
        onAnswer(true)
        if (reminder && !NotificationManagerCompat.from(context).areNotificationsEnabled()) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !asked) {
                asked = true
                askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                onNotificationsOff()
            }
        }
    }
}

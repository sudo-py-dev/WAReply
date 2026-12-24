// Debug builds only: Settings controls for the fake chat. Text here is English on purpose; it
// never ships in a release build.
package com.wareply.app.debug

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.wareply.app.BuildConfig
import com.wareply.app.service.ReplyPrefs
import com.wareply.app.ui.components.RowGroup
import com.wareply.app.ui.components.SectionHeader
import com.wareply.app.ui.components.SettingRow
import com.wareply.app.ui.components.SwitchRow
import com.wareply.app.ui.theme.Space

@Composable
fun DeveloperSection() {
    val context = LocalContext.current
    val prefs = remember { ReplyPrefs(context.applicationContext) }
    var fakeOnly by remember { mutableStateOf(prefs.fakeChatOnly) }
    var composing by rememberSaveable { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) composing = true
    }
    SectionHeader("Developer (debug build)")
    RowGroup(
        listOf(
            {
                SwitchRow(
                    Icons.Outlined.BugReport, "Fake chat only",
                    "Answer only the fake chat, never real WhatsApp messages.", fakeOnly, enabled = !BuildConfig.ISOLATED_FAKE_CHAT,
                ) {
                    fakeOnly = it
                    prefs.fakeChatOnly = it
                }
            },
            {
                SettingRow(
                    Icons.Outlined.Science, "Send a fake message",
                    "Posts a WhatsApp-style notification that WAReply can answer.",
                    onClick = {
                        val needs = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                            PackageManager.PERMISSION_GRANTED
                        if (needs) permission.launch(Manifest.permission.POST_NOTIFICATIONS) else composing = true
                    },
                )
            },
        ),
    )
    if (composing) FakeMessageDialog { composing = false }
}

@Composable
private fun FakeMessageDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    var sender by rememberSaveable { mutableStateOf("Dana Levi") }
    var text by rememberSaveable { mutableStateOf("Hi, are you open today?") }
    var group by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Fake message") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Space.s)) {
                OutlinedTextField(sender, { sender = it.take(128) }, Modifier.fillMaxWidth(), label = { Text("Sender") }, singleLine = true)
                OutlinedTextField(text, { text = it.take(2048) }, Modifier.fillMaxWidth(), label = { Text("Message") })
                OutlinedTextField(
                    group, { group = it.take(128) }, Modifier.fillMaxWidth(),
                    label = { Text("Group name (optional)") }, singleLine = true,
                )
            }
        },
        confirmButton = {
            TextButton(enabled = sender.isNotBlank() && text.isNotBlank(), onClick = {
                FakeChat.receive(context.applicationContext, sender.trim(), text, group.trim().ifEmpty { null })
                onDismiss()
            }) { Text("Send") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

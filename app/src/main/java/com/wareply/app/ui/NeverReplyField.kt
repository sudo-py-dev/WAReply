// The app-wide "never reply" list in Settings.
package com.wareply.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.wareply.app.AppPrefs
import com.wareply.app.R
import com.wareply.app.rules.NeverReply
import com.wareply.app.ui.theme.Space

@Composable
fun NeverReplyField() {
    val context = LocalContext.current
    val prefs = remember { AppPrefs(context.applicationContext) }
    var text by remember { mutableStateOf(prefs.neverReply) }
    Column(Modifier.padding(top = Space.s), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(Space.s)) {
        SectionHeader(stringResource(R.string.never_reply_title))
        Hint(stringResource(R.string.never_reply_info))
        OutlinedTextField(
            value = text,
            onValueChange = {
                if (it.length <= NeverReply.MAX_TEXT) {
                    text = it
                    prefs.neverReply = it
                }
            },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.never_reply_label)) },
            placeholder = { Text("Reacted*") },
            minLines = 2,
            maxLines = 6,
        )
    }
}

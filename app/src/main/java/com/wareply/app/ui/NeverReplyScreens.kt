// The app-wide "never reply" list and the contact opt-out words, each on its own screen.
package com.wareply.app.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PauseCircleOutline
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextDirection
import com.wareply.app.AppPrefs
import com.wareply.app.R
import com.wareply.app.rules.NeverReply
import com.wareply.app.rules.OptOuts
import com.wareply.app.ui.theme.Space

@Composable
fun NeverReplyScreen(vm: AppViewModel) {
    val context = LocalContext.current
    val prefs = remember { AppPrefs(context.applicationContext) }
    var text by remember { mutableStateOf(prefs.neverReply) }
    val entryCount = remember(text) { NeverReply.parse(text).size }
    SubPage(stringResource(R.string.never_reply_title), vm::back, spacing = Space.m) {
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
            textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Content),
            supportingText = { Text(stringResource(R.string.never_reply_row, entryCount)) },
            minLines = 3,
            maxLines = 6,
        )
        SectionCard(stringResource(R.string.never_reply_format_title)) {
            Hint(stringResource(R.string.never_reply_format))
            Text(
                "Reacted*\n*liked a message",
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    textDirection = TextDirection.Ltr,
                ),
            )
        }
    }
}

@Composable
fun OptOutScreen(vm: AppViewModel) {
    val context = LocalContext.current
    val prefs = remember { AppPrefs(context.applicationContext) }
    var stop by remember { mutableStateOf(prefs.optOutWord) }
    var resume by remember { mutableStateOf(prefs.optInWord) }
    SubPage(stringResource(R.string.opt_out_title), vm::back) {
        Hint(stringResource(R.string.opt_out_info))
        OutlinedTextField(
            value = stop,
            onValueChange = { if (it.length <= OptOuts.MAX_WORD) { stop = it; prefs.optOutWord = it } },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.opt_out_stop)) },
            leadingIcon = { Icon(Icons.Outlined.PauseCircleOutline, contentDescription = null) },
            singleLine = true,
        )
        OutlinedTextField(
            value = resume,
            onValueChange = { if (it.length <= OptOuts.MAX_WORD) { resume = it; prefs.optInWord = it } },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.opt_out_resume)) },
            leadingIcon = { Icon(Icons.Outlined.PlayCircleOutline, contentDescription = null) },
            singleLine = true,
        )
    }
}

// The chats that opted out with the stop word: see them, let one back in, or clear the list.
package com.wareply.app.ui.settings

import android.content.Context
import android.text.format.DateUtils
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDirection
import com.wareply.app.R
import com.wareply.app.service.ReplyPrefs
import com.wareply.app.ui.AppViewModel
import com.wareply.app.ui.components.CardSurface
import com.wareply.app.ui.components.ChatDialog
import com.wareply.app.ui.components.Hint
import com.wareply.app.ui.components.SubPage
import com.wareply.app.ui.theme.Space

private fun formatDay(context: Context, at: Long): String =
    DateUtils.formatDateTime(context, at, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH)

@Composable
fun OptedOutScreen(vm: AppViewModel) {
    val context = LocalContext.current
    val prefs = remember { ReplyPrefs(context.applicationContext) }
    var chats by remember { mutableStateOf(prefs.optedOut().entries()) }
    var confirmClear by rememberSaveable { mutableStateOf(false) }
    SubPage(stringResource(R.string.opted_out_title), vm::back, spacing = Space.m) {
        Hint(stringResource(R.string.opted_out_info))
        if (chats.isEmpty()) {
            Hint(stringResource(R.string.opted_out_empty))
        } else {
            CardSurface(Modifier.fillMaxWidth()) {
                Column {
                    chats.forEachIndexed { index, chat ->
                        if (index > 0) HorizontalDivider()
                        val name = chat.displayName.ifBlank { stringResource(R.string.opted_out_unknown) }
                        ListItem(
                            trailingContent = {
                                IconButton(onClick = {
                                    prefs.updateOptedOut { it.remove(chat.key) }
                                    chats = prefs.optedOut().entries()
                                }) {
                                    Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.remove_name, name))
                                }
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        ) {
                            Column {
                                Text(name, style = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Content))
                                if (chat.at > 0L) Hint(stringResource(R.string.opted_out_since, formatDay(context, chat.at)))
                            }
                        }
                    }
                }
            }
            TextButton(onClick = { confirmClear = true }, Modifier.padding(horizontal = Space.s)) {
                Icon(Icons.Outlined.DeleteSweep, contentDescription = null)
                Text(stringResource(R.string.opted_out_clear), Modifier.padding(start = Space.s))
            }
        }
    }
    if (confirmClear) {
        ChatDialog(
            onDismissRequest = { confirmClear = false },
            icon = { Icon(Icons.Outlined.DeleteSweep, contentDescription = null) },
            title = { Text(stringResource(R.string.opted_out_clear_title)) },
            text = { Text(stringResource(R.string.opted_out_clear_text)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    prefs.updateOptedOut { it.clear() }
                    chats = prefs.optedOut().entries()
                }) { Text(stringResource(R.string.opted_out_clear_confirm)) }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

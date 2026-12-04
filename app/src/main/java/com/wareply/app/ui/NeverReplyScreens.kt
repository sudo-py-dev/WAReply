// The app-wide "never reply" list and the contact opt-out words, each on its own screen.
package com.wareply.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.PauseCircleOutline
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDirection
import com.wareply.app.AppPrefs
import com.wareply.app.R
import com.wareply.app.rules.NeverReply
import com.wareply.app.rules.OptOuts
import com.wareply.app.ui.theme.Space
import kotlinx.coroutines.launch

@Composable
fun NeverReplyScreen(vm: AppViewModel) {
    val context = LocalContext.current
    val prefs = remember { AppPrefs(context.applicationContext) }
    var entries by remember { mutableStateOf(prefs.neverReply) }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val removedMessage = stringResource(R.string.never_reply_removed)
    val undo = stringResource(R.string.undo)
    val full = entries.size >= NeverReply.MAX_ENTRIES

    fun save(updated: List<String>) {
        prefs.neverReply = updated
        entries = updated
    }

    SubPage(stringResource(R.string.never_reply_title), vm::back, snackbar, spacing = Space.m) {
        Hint(stringResource(R.string.never_reply_info))
        AddButton(
            label = stringResource(R.string.never_reply_add),
            onClick = { editing = "" },
            enabled = !full,
            prominent = true,
        )
        if (full) Hint(stringResource(R.string.list_full))
        if (entries.isEmpty()) {
            EmptyNote(Icons.Outlined.Block, stringResource(R.string.never_reply_empty))
        } else {
            SectionHeader(stringResource(R.string.never_reply_label))
            RowGroup(entries.mapIndexed { index, entry ->
                {
                    ListItem(
                        modifier = Modifier.clickable(onClickLabel = stringResource(R.string.never_reply_edit)) {
                            editing = entry
                        },
                        trailingContent = {
                            IconButton(onClick = {
                                save(entries - entry)
                                scope.launch {
                                    snackbar.currentSnackbarData?.dismiss()
                                    if (snackbar.showSnackbar(removedMessage, undo) == SnackbarResult.ActionPerformed &&
                                        entries.size < NeverReply.MAX_ENTRIES &&
                                        entries.none { NeverReply.matchingKey(it) == NeverReply.matchingKey(entry) }
                                    ) {
                                        save(entries.toMutableList().apply { add(index.coerceAtMost(size), entry) })
                                    }
                                }
                            }) {
                                Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.remove_name, entry))
                            }
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    ) {
                        Text(entry, style = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Content))
                    }
                }
            }, Modifier.fillMaxWidth())
        }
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

    editing?.let { original ->
        NeverReplyEntryDialog(original, entries, onDismiss = { editing = null }) { phrase ->
            save(if (original.isEmpty()) entries + phrase else entries.map { if (it == original) phrase else it })
            editing = null
        }
    }
}

@Composable
private fun NeverReplyEntryDialog(original: String, entries: List<String>, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var draft by rememberSaveable(original) { mutableStateOf(original) }
    val phrase = draft.trim()
    val key = NeverReply.matchingKey(phrase)
    val duplicate = key.isNotEmpty() && entries.any { it != original && NeverReply.matchingKey(it) == key }
    val valid = key.isNotEmpty() && !duplicate
    val focus = remember { FocusRequester() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (original.isEmpty()) R.string.never_reply_add else R.string.never_reply_edit)) },
        text = {
            OutlinedTextField(
                value = draft,
                onValueChange = {
                    draft = it.replace('\n', ' ').replace('\r', ' ').take(NeverReply.MAX_ENTRY)
                },
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                label = { Text(stringResource(R.string.never_reply_phrase)) },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Content),
                isError = duplicate,
                supportingText = if (duplicate) {
                    { Text(stringResource(R.string.already_listed)) }
                } else null,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (valid) onSave(phrase) }),
            )
            LaunchedEffect(focus) { focus.requestFocus() }
        },
        confirmButton = {
            TextButton(onClick = { onSave(phrase) }, enabled = valid) {
                Text(stringResource(if (original.isEmpty()) R.string.add else R.string.save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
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

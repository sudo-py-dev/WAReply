// The app-wide "never reply" list and the contact opt-out words, each on its own screen.
package com.wareply.app.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PauseCircleOutline
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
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
        PhraseList(
            entries, R.string.never_reply_empty, canAdd = !full, onAdd = { editing = "" },
            onEdit = { editing = entries[it] }, onRemove = { index ->
                val entry = entries[index]
                save(entries.filterIndexed { position, _ -> position != index })
                scope.launch {
                    snackbar.currentSnackbarData?.dismiss()
                    if (snackbar.showSnackbar(removedMessage, undo) == SnackbarResult.ActionPerformed &&
                        entries.size < NeverReply.MAX_ENTRIES &&
                        entries.none { NeverReply.matchingKey(it) == NeverReply.matchingKey(entry) }
                    ) {
                        save(entries.toMutableList().apply { add(index.coerceAtMost(size), entry) })
                    }
                }
            },
        )
        if (full) Hint(stringResource(R.string.list_full))
    }

    editing?.let { original ->
        PhraseDialog(
            original, NeverReply.MAX_ENTRY, onDismiss = { editing = null },
            errorFor = { phrase ->
                val key = NeverReply.matchingKey(phrase)
                when {
                    key.isEmpty() -> R.string.phrase_required
                    entries.any { it != original && NeverReply.matchingKey(it) == key } -> R.string.already_listed
                    else -> null
                }
            },
            onSave = { phrase ->
                save(if (original.isEmpty()) entries + phrase else entries.map { if (it == original) phrase else it })
                editing = null
            },
        )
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

// App-wide limits, contact opt-out words and the never-reply list.
package com.wareply.app.ui.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PauseCircleOutline
import androidx.compose.material.icons.outlined.PersonOff
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material3.Icon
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
import com.wareply.app.R
import com.wareply.app.rules.NeverReply
import com.wareply.app.rules.OptOuts
import com.wareply.app.service.ReplyPrefs
import com.wareply.app.ui.AppViewModel
import com.wareply.app.ui.Page
import com.wareply.app.ui.components.ChatTextField
import com.wareply.app.ui.components.Hint
import com.wareply.app.ui.components.PhraseDialog
import com.wareply.app.ui.components.PhraseList
import com.wareply.app.ui.components.SectionCard
import com.wareply.app.ui.components.SectionHeader
import com.wareply.app.ui.components.SettingRow
import com.wareply.app.ui.components.SubPage
import com.wareply.app.ui.theme.Space
import kotlinx.coroutines.launch

@Composable
fun ReplySafeguardsScreen(vm: AppViewModel) {
    val snackbar = remember { SnackbarHostState() }
    SubPage(stringResource(R.string.reply_safeguards_title), vm::back, snackbar, spacing = Space.m) {
        SectionCard(stringResource(R.string.loop_title)) { LoopLimitsOptions() }
        SectionCard(stringResource(R.string.opt_out_title)) { OptOutOptions(vm) }
        SectionHeader(stringResource(R.string.never_reply_title))
        NeverReplyOptions(snackbar)
    }
}

@Composable
private fun NeverReplyOptions(snackbar: SnackbarHostState) {
    val context = LocalContext.current
    val prefs = remember { ReplyPrefs(context.applicationContext) }
    var entries by remember { mutableStateOf(prefs.neverReply) }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val removedMessage = stringResource(R.string.never_reply_removed)
    val undo = stringResource(R.string.undo)
    val full = entries.size >= NeverReply.MAX_ENTRIES

    fun save(updated: List<String>) {
        prefs.neverReply = updated
        entries = updated
    }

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
private fun OptOutOptions(vm: AppViewModel) {
    val context = LocalContext.current
    val prefs = remember { ReplyPrefs(context.applicationContext) }
    var stop by remember { mutableStateOf(prefs.optOutWord) }
    var resume by remember { mutableStateOf(prefs.optInWord) }
    Hint(stringResource(R.string.opt_out_info))
    ChatTextField(
        value = stop,
        onValueChange = { if (it.length <= OptOuts.MAX_WORD) { stop = it; prefs.optOutWord = it } },
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.opt_out_stop)) },
        leadingIcon = { Icon(Icons.Outlined.PauseCircleOutline, contentDescription = null) },
        singleLine = true,
    )
    ChatTextField(
        value = resume,
        onValueChange = { if (it.length <= OptOuts.MAX_WORD) { resume = it; prefs.optInWord = it } },
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.opt_out_resume)) },
        leadingIcon = { Icon(Icons.Outlined.PlayCircleOutline, contentDescription = null) },
        singleLine = true,
    )
    SettingRow(
        Icons.Outlined.PersonOff, stringResource(R.string.opted_out_title),
        stringResource(R.string.opted_out_summary), onClick = { vm.openScreen(Page.OPTED_OUT) },
    )
}

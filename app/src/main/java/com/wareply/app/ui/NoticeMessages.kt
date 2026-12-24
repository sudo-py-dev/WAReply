// The short messages at the bottom of the screen after a save, a delete or a backup, some with Undo.
package com.wareply.app.ui

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.wareply.app.R
import com.wareply.app.rules.Rule
import com.wareply.app.ui.AppViewModel
import com.wareply.app.ui.Notice
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map

@Composable
internal fun NoticeMessages(vm: AppViewModel, snackbar: SnackbarHostState, turnOnReplies: () -> Unit) {
    val saved = stringResource(R.string.saved)
    val created = stringResource(R.string.wizard_created)
    val createdOff = stringResource(R.string.wizard_created_off)
    val savedOff = stringResource(R.string.saved_off)
    val turnOn = stringResource(R.string.turn_on)
    val failed = stringResource(R.string.save_failed)
    val deleted = stringResource(R.string.rule_deleted)
    val undo = stringResource(R.string.undo)
    val backedUp = stringResource(R.string.backup_saved)
    val backupFailed = stringResource(R.string.backup_failed)
    val restored = stringResource(R.string.restore_done)
    val draftAdded = stringResource(R.string.draft_added)
    val invalid = stringResource(R.string.restore_invalid)
    val tooMany = pluralStringResource(R.plurals.restore_too_many, Rule.MAX_RULES, Rule.MAX_RULES)
    val statsSaved = stringResource(R.string.stats_export_saved)
    val statsFailed = stringResource(R.string.stats_export_failed)
    // Collected once, not keyed on the notice: clearing the notice would otherwise restart
    // the effect and cancel the snackbar it just started.
    LaunchedEffect(vm) {
        vm.ui.map { it.notice }.distinctUntilChanged().filterNotNull().collect { notice ->
            vm.noticeShown()
            when (notice) {
                Notice.SAVED -> snackbar.showSnackbar(saved)

                Notice.SAVED_OFF ->
                    if (snackbar.showSnackbar(savedOff, turnOn, duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) {
                        turnOnReplies()
                    }

                Notice.SAVE_FAILED -> snackbar.showSnackbar(failed, duration = SnackbarDuration.Long)

                Notice.DELETED ->
                    if (snackbar.showSnackbar(deleted, undo, duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) {
                        vm.list.undoDelete()
                    }

                Notice.BACKED_UP -> snackbar.showSnackbar(backedUp)

                Notice.BACKUP_FAILED -> snackbar.showSnackbar(backupFailed, duration = SnackbarDuration.Long)

                Notice.RESTORED ->
                    if (snackbar.showSnackbar(restored, undo, duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) {
                        vm.backup.undoRestore()
                    }

                Notice.RESTORE_INVALID -> snackbar.showSnackbar(invalid, duration = SnackbarDuration.Long)

                Notice.RESTORE_TOO_MANY -> snackbar.showSnackbar(tooMany, duration = SnackbarDuration.Long)

                Notice.STATS_SAVED -> snackbar.showSnackbar(statsSaved)

                Notice.STATS_FAILED -> snackbar.showSnackbar(statsFailed, duration = SnackbarDuration.Long)

                Notice.CREATED ->
                    if (snackbar.showSnackbar(created, undo, duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) {
                        vm.list.undoCreate()
                    }

                Notice.CREATED_OFF ->
                    if (snackbar.showSnackbar(createdOff, turnOn, duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) {
                        turnOnReplies()
                    }

                Notice.DRAFT_ADDED ->
                    if (snackbar.showSnackbar(draftAdded, undo, duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) {
                        vm.backup.undoRestore()
                    }
            }
        }
    }
}

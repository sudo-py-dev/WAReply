// Home's menu, with backup and restore.
@file:OptIn(ExperimentalMaterial3Api::class)

package com.wareply.app.ui.home

import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.PauseCircle
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.wareply.app.AppPrefs
import com.wareply.app.R
import com.wareply.app.rules.LogEntry
import com.wareply.app.rules.ReplyLogStore
import com.wareply.app.rules.Rule
import com.wareply.app.rules.RuleSearch
import com.wareply.app.rules.WizardGoal
import com.wareply.app.service.ReplyListener
import com.wareply.app.ui.AppViewModel
import com.wareply.app.ui.Page
import com.wareply.app.ui.UiState
import com.wareply.app.ui.components.ChatDialog
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
import com.wareply.app.update.Updates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** Statistics, back up and restore, behind the top bar's overflow button. */
@Composable
internal fun HomeMenu(state: UiState, vm: AppViewModel) {
    var open by remember { mutableStateOf(false) }
    // The system picker chooses where the file goes, so an existing file is never overwritten silently.
    val backUp = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(BACKUP_TYPE)) { uri ->
        uri?.let(vm::backUp)
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(vm::readBackup)
    }
    Box {
        IconButton(onClick = { open = true }, enabled = state.loaded) {
            Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.more_options))
        }
        DropdownMenu(
            shape = MaterialTheme.shapes.small,
            expanded = open, onDismissRequest = { open = false },
        ) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.back_up_rules)) },
                leadingIcon = { Icon(Icons.Outlined.Upload, contentDescription = null) },
                enabled = state.settings.rules.isNotEmpty() && !state.saving,
                onClick = { open = false; backUp.launch("wareply-rules-${LocalDate.now()}.json") },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.restore_rules)) },
                leadingIcon = { Icon(Icons.Outlined.Download, contentDescription = null) },
                enabled = !state.saving,
                // Some file managers label JSON as plain text or a generic file.
                onClick = { open = false; restore.launch(arrayOf(BACKUP_TYPE, "text/plain", "application/octet-stream")) },
            )
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text(stringResource(R.string.settings)) },
                leadingIcon = { Icon(Icons.Outlined.Settings, contentDescription = null) },
                onClick = { open = false; vm.openScreen(Page.SETTINGS) },
            )
        }
    }
    state.pendingRestore?.let { RestoreDialog(it.size, state.settings.rules.size, vm) }
}

/** Asks whether a backup replaces the current rules or is added after them. */
@Composable
private fun RestoreDialog(count: Int, current: Int, vm: AppViewModel) {
    val canAdd = current + count <= Rule.MAX_RULES
    ChatDialog(
        onDismissRequest = vm::cancelRestore,
        icon = { Icon(Icons.Outlined.Download, contentDescription = null) },
        title = { Text(pluralStringResource(R.plurals.restore_title, count, count)) },
        text = {
            Text(
                when {
                    current == 0 -> stringResource(R.string.restore_into_empty)
                    canAdd -> pluralStringResource(R.plurals.restore_choice, current, current)
                    else -> pluralStringResource(R.plurals.restore_replace_only, current, current, Rule.MAX_RULES)
                },
            )
        },
        confirmButton = {
            Row {
                if (current > 0 && canAdd) {
                    TextButton(onClick = { vm.restore(replace = false) }) { Text(stringResource(R.string.restore_add)) }
                }
                TextButton(onClick = { vm.restore(replace = true) }) {
                    Text(stringResource(if (current == 0) R.string.restore else R.string.restore_replace))
                }
            }
        },
        dismissButton = { TextButton(onClick = vm::cancelRestore) { Text(stringResource(R.string.cancel)) } },
    )
}

private const val BACKUP_TYPE = "application/json"

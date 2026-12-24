// The rule editor: step 1 picks the trigger, step 2 writes the replies, and optional conditions follow.
@file:OptIn(ExperimentalMaterial3Api::class)

package com.wareply.app.ui.editor

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.LastPage
import androidx.compose.material.icons.automirrored.outlined.ShortText
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Adjust
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FindInPage
import androidx.compose.material.icons.outlined.Functions
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.PauseCircle
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Spellcheck
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wareply.app.R
import com.wareply.app.rules.MatchResult
import com.wareply.app.rules.MatchType
import com.wareply.app.rules.Rule
import com.wareply.app.rules.RuleEngine
import com.wareply.app.rules.RuleProblem
import com.wareply.app.rules.TriggerKind
import com.wareply.app.ui.AppViewModel
import com.wareply.app.ui.UiState
import com.wareply.app.ui.components.ChatDialog
import com.wareply.app.ui.components.ChatTextField
import com.wareply.app.ui.components.LocalTonalCards
import com.wareply.app.ui.components.ToastHost
import com.wareply.app.ui.components.ruleTitle
import com.wareply.app.ui.theme.Accent
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
import kotlin.math.roundToInt

@Composable
private fun EditorTitle(rule: Rule, state: UiState, onRename: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f, fill = false)) {
            Text(
                rule.name.ifBlank {
                    stringResource(
                        when {
                            rule.isFollowUp && state.isNew -> R.string.new_follow_up
                            rule.isFollowUp -> R.string.follow_up
                            state.isNew -> R.string.new_rule
                            else -> R.string.rule
                        },
                    )
                },
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            state.parent?.let { parent ->
                Text(
                    stringResource(R.string.after_rule, ruleTitle(parent)), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        IconButton(onClick = onRename) {
            Icon(Icons.Outlined.Edit, contentDescription = stringResource(R.string.rename))
        }
    }
}

@Composable
fun EditorScreen(state: UiState, snackbar: SnackbarHostState, vm: AppViewModel, scroll: ScrollState, onBack: () -> Unit) {
    val rule = state.draft ?: return
    var renaming by rememberSaveable { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                title = { EditorTitle(rule, state) { renaming = true } },
                actions = {
                    // Without the overflow menu after it, keep the button off the screen edge.
                    Button(
                        contentPadding = UiSize.buttonPadding,
                        onClick = vm::save, enabled = !state.saving,
                        modifier = Modifier.padding(end = if (state.isNew) Space.s else 0.dp),
                    ) {
                        Text(stringResource(R.string.save))
                    }
                    if (!state.isNew) {
                        Box {
                            IconButton(onClick = { menu = true }) {
                                Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.more_options))
                            }
                            DropdownMenu(
                                shape = MaterialTheme.shapes.small,
                                expanded = menu, onDismissRequest = { menu = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.delete_rule)) },
                                    leadingIcon = { Icon(Icons.Outlined.DeleteOutline, contentDescription = null) },
                                    onClick = { menu = false; vm.delete(rule.id) },
                                )
                            }
                        }
                    }
                },
            )
        },
        snackbarHost = { ToastHost(snackbar) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).imePadding(), contentAlignment = Alignment.TopCenter) {
            CompositionLocalProvider(LocalTonalCards provides true) {
                Column(
                    Modifier.widthIn(max = UiSize.contentMaxWidth).fillMaxWidth().verticalScroll(scroll)
                        .padding(top = Space.s, bottom = Space.xl),
                    verticalArrangement = Arrangement.spacedBy(Space.m),
                ) {
                    if (state.problems.isNotEmpty()) {
                        Text(
                            stringResource(R.string.fix_problems), color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(horizontal = Space.l).semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                    TriggerStep(rule, state.problems, vm::change)
                    ReplyStep(rule, state.problems, vm::change)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(Space.s),
                        itemVerticalAlignment = Alignment.Bottom,
                        modifier = Modifier.padding(horizontal = Space.l).padding(top = Space.s),
                    ) {
                        Text(stringResource(R.string.only_if), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
                        Text(
                            stringResource(R.string.optional), style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Column(Modifier.padding(horizontal = Space.l), verticalArrangement = Arrangement.spacedBy(Space.m)) { ConditionRows(rule, state, vm) }
                }
            }
        }
    }
    if (renaming) {
        RenameDialog(rule.name, onDismiss = { renaming = false }) { name ->
            vm.change { it.copy(name = name) }
            renaming = false
        }
    }
}

/** The web server address, optional headers, and a Test button that sends a sample message. */
@Composable
private fun RenameDialog(current: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf(current) }
    ChatDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
        title = { Text(stringResource(R.string.rename)) },
        text = {
            ChatTextField(
                value = name,
                onValueChange = { if (it.length <= Rule.MAX_NAME) name = it },
                label = { Text(stringResource(R.string.rule_name)) },
                supportingText = { Text(stringResource(R.string.rule_name_hint)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            )
        },
        confirmButton = { TextButton(onClick = { onSave(name.trim()) }) { Text(stringResource(R.string.done)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
fun DiscardDialog(onKeep: () -> Unit, onDiscard: () -> Unit) {
    ChatDialog(
        onDismissRequest = onKeep,
        icon = { Icon(Icons.Outlined.DeleteOutline, contentDescription = null) },
        title = { Text(stringResource(R.string.discard_title)) },
        confirmButton = { TextButton(onClick = onDiscard) { Text(stringResource(R.string.discard)) } },
        dismissButton = { TextButton(onClick = onKeep) { Text(stringResource(R.string.keep_editing)) } },
    )
}

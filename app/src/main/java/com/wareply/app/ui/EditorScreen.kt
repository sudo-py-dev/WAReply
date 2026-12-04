// The rule editor: step 1 picks the trigger, step 2 writes the replies, and optional conditions follow.
@file:OptIn(ExperimentalMaterial3Api::class)

package com.wareply.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowDropUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DataObject
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.PauseCircle
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import com.wareply.app.BuildConfig
import com.wareply.app.web.AiReply
import com.wareply.app.web.SheetReply
import com.wareply.app.web.WebReply
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wareply.app.R
import com.wareply.app.rules.MatchResult
import com.wareply.app.rules.MatchType
import kotlin.math.roundToInt
import com.wareply.app.rules.ReplyMode
import com.wareply.app.rules.Rule
import com.wareply.app.rules.RuleEngine
import com.wareply.app.rules.RuleProblem
import com.wareply.app.rules.TriggerKind
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.Accent
import com.wareply.app.ui.theme.UiSize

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
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f, fill = false)) {
                            Text(
                                rule.name.ifBlank {
                                    stringResource(when {
                                        rule.isFollowUp && state.isNew -> R.string.new_follow_up
                                        rule.isFollowUp -> R.string.follow_up
                                        state.isNew -> R.string.new_rule
                                        else -> R.string.rule
                                    })
                                },
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                            state.parent?.let { parent ->
                                Text(stringResource(R.string.after_rule, ruleTitle(parent)), style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        IconButton(onClick = { renaming = true }) {
                            Icon(Icons.Outlined.Edit, contentDescription = stringResource(R.string.rename))
                        }
                    }
                },
                actions = {
                    // Without the overflow menu after it, keep the button off the screen edge.
                    Button(
                        shape = MaterialTheme.shapes.small,
                        contentPadding = UiSize.buttonPadding,
                        onClick = vm::save, enabled = !state.saving,
                        modifier = Modifier.padding(end = if (state.isNew) Space.s else 0.dp)) {
                        Text(stringResource(R.string.save))
                    }
                    if (!state.isNew) {
                        Box {
                            IconButton(onClick = { menu = true }) {
                                Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.more_options))
                            }
                            DropdownMenu(
                                shape = MaterialTheme.shapes.small,
                                expanded = menu, onDismissRequest = { menu = false }) {
                                DropdownMenuItem(text = { Text(stringResource(R.string.delete_rule)) },
                                    onClick = { menu = false; vm.delete(rule.id) })
                            }
                        }
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).imePadding(), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.widthIn(max = UiSize.contentMaxWidth).fillMaxWidth().verticalScroll(scroll)
                    .padding(start = Space.l, end = Space.l, top = Space.s, bottom = Space.xl),
                verticalArrangement = Arrangement.spacedBy(Space.m),
            ) {
                if (state.problems.isNotEmpty()) {
                    Text(stringResource(R.string.fix_problems), color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                }
                TriggerStep(rule, state.problems, vm::change)
                ReplyStep(rule, state.problems, vm::change)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s),
                    modifier = Modifier.padding(top = Space.s, start = Space.xs)) {
                    Text(stringResource(R.string.only_if), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
                    Text(stringResource(R.string.optional), style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                val who = whoSummary(rule)
                val time = whenSummary(rule.schedule)
                val delay = delaySummary(rule)
                val pause = rulePauseSummary(rule)
                val limit = pauseSummary(rule.followUpMinutes)
                RowGroup(buildList<@Composable () -> Unit> {
                    if (rule.isFollowUp) {
                        add { ConditionRow(Icons.Outlined.Timer, stringResource(R.string.time_limit), limit) { vm.open(Page.TIME_LIMIT) } }
                    }
                    add { ConditionRow(Icons.Outlined.Group, stringResource(R.string.who), who) { vm.open(Page.WHO) } }
                    add { ConditionRow(Icons.Outlined.Schedule, stringResource(R.string.when_title), time, Accent.HIGHLIGHT) { vm.open(Page.WHEN) } }
                    add { ConditionRow(Icons.Outlined.HourglassEmpty, stringResource(R.string.delay), delay, Accent.HIGHLIGHT) { vm.open(Page.DELAY) } }
                    add { ConditionRow(Icons.Outlined.PauseCircle, stringResource(R.string.pause), pause, Accent.HIGHLIGHT) { vm.open(Page.PAUSE) } }
                })
                if (state.depth < Rule.MAX_DEPTH) {
                    val count = state.followUps(rule.id).size
                    val value = if (count == 0) stringResource(R.string.none)
                        else pluralStringResource(R.plurals.follow_up_count, count, count)
                    RowGroup(listOf<@Composable () -> Unit>({
                        ConditionRow(Icons.Outlined.AccountTree, stringResource(R.string.follow_ups), value, Accent.ACTION) { vm.open(Page.FOLLOW_UPS) }
                    }))
                }
            }
        }
    }
    if (renaming) RenameDialog(rule.name, onDismiss = { renaming = false }) { name ->
        vm.change { it.copy(name = name) }
        renaming = false
    }
}

@Composable
private fun TriggerStep(rule: Rule, problems: List<RuleProblem>, change: ((Rule) -> Rule) -> Unit) {
    var picking by rememberSaveable { mutableStateOf(false) }
    var sample by rememberSaveable { mutableStateOf("") }
    StepCard(1, stringResource(R.string.step_trigger)) {
        Segmented(
            buildList {
                add(TriggerKind.ANY to stringResource(R.string.trigger_any))
                add(TriggerKind.TEXT to stringResource(R.string.trigger_text))
                // A follow-up always answers an ongoing chat, so "first message" never applies.
                if (!rule.isFollowUp) add(TriggerKind.FIRST_MESSAGE to stringResource(R.string.trigger_first))
            },
            rule.kind,
        ) { kind -> change { it.copy(kind = kind) } }
        when (rule.kind) {
            TriggerKind.ANY -> Hint(stringResource(R.string.trigger_any_info))
            TriggerKind.FIRST_MESSAGE -> Hint(stringResource(R.string.trigger_first_info))
            TriggerKind.TEXT -> {
                val error = when {
                    RuleProblem.TRIGGER_REQUIRED in problems -> R.string.trigger_required
                    RuleProblem.TRIGGER_INVALID in problems -> R.string.trigger_invalid
                    else -> null
                }
                TextButton(onClick = { picking = true }) {
                    Text(
                        stringResource(R.string.match_mode, stringResource(rule.matchType.label())),
                        Modifier.weight(1f, fill = false),
                    )
                    Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
                }
                OutlinedTextField(
                    value = rule.trigger,
                    onValueChange = { text -> if (text.length <= Rule.MAX_TRIGGER) change { it.copy(trigger = text) } },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = {
                        Text(stringResource(if (rule.matchType == MatchType.REGEX) R.string.trigger_regex_example else R.string.trigger_example))
                    },
                    label = { Text(stringResource(if (rule.matchType == MatchType.REGEX) R.string.pattern else R.string.keywords)) },
                    isError = error != null,
                    supportingText = { Text(stringResource(error ?: rule.matchType.description())) },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None),
                    singleLine = rule.matchType == MatchType.REGEX,
                )
                if (rule.matchType == MatchType.SIMILAR) {
                    val similarityLabel = stringResource(R.string.similarity_value, rule.similarity)
                    Text(similarityLabel, style = MaterialTheme.typography.titleSmall)
                    Slider(
                        value = rule.similarity.toFloat(),
                        onValueChange = { value -> change { it.copy(similarity = value.roundToInt()) } },
                        valueRange = Rule.MIN_SIMILARITY.toFloat()..Rule.MAX_SIMILARITY.toFloat(),
                        steps = (Rule.MAX_SIMILARITY - Rule.MIN_SIMILARITY) / 5 - 1,
                        modifier = Modifier.fillMaxWidth().semantics { contentDescription = similarityLabel },
                    )
                    Hint(stringResource(R.string.similarity_info))
                }
                if (rule.trigger.isNotBlank() || sample.isNotBlank()) OutlinedTextField(
                    value = sample,
                    onValueChange = { if (it.length <= Rule.MAX_MESSAGE) sample = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.try_message)) },
                    supportingText = if (sample.isBlank()) null else {
                        {
                            val result = RuleEngine.matchesText(rule, sample)
                            Text(
                                stringResource(when (result) {
                                    MatchResult.MATCH -> R.string.matched
                                    MatchResult.NO_MATCH -> R.string.no_match
                                    MatchResult.INVALID -> R.string.trigger_invalid
                                }),
                                color = if (result == MatchResult.MATCH) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                            )
                        }
                    },
                )
            }
        }
    }
    if (picking) {
        OptionSheet(
            title = stringResource(R.string.match_question),
            options = MatchType.entries.map { SheetOption(it, stringResource(it.label()), stringResource(it.description())) },
            selected = rule.matchType,
            onDismiss = { picking = false },
        ) { type ->
            change { it.copy(matchType = type) }
            picking = false
        }
    }
}

@Composable
private fun ReplyStep(rule: Rule, problems: List<RuleProblem>, change: ((Rule) -> Rule) -> Unit) {
    var focused by remember { mutableIntStateOf(0) }
    var inserting by rememberSaveable { mutableStateOf(false) }
    StepCard(2, stringResource(R.string.step_reply), accent = Accent.ORGANIZE) {
        SwitchRow(Icons.Outlined.Block, stringResource(R.string.silent_title), stringResource(R.string.silent_info), rule.silent) { on ->
            change { it.copy(silent = on) }
        }
        if (!rule.silent) {
            rule.replies.forEachIndexed { index, reply ->
                OutlinedTextField(
                    value = reply,
                    onValueChange = { text ->
                        if (text.length <= Rule.MAX_REPLY) {
                            change { it.copy(replies = it.replies.toMutableList().apply { set(index, text) }) }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().onFocusChanged { if (it.isFocused) focused = index },
                    label = { Text(if (rule.replies.size > 1) stringResource(R.string.reply_number, index + 1) else stringResource(R.string.reply)) },
                    placeholder = { Text(stringResource(R.string.reply_example)) },
                    minLines = 2,
                    isError = RuleProblem.REPLY_REQUIRED in problems && reply.isBlank(),
                    supportingText = if (RuleProblem.REPLY_REQUIRED in problems && index == 0) {
                        { Text(stringResource(R.string.reply_required)) }
                    } else null,
                    trailingIcon = if (rule.replies.size > 1) {
                        {
                            IconButton(onClick = {
                                change { it.copy(replies = it.replies.filterIndexed { i, _ -> i != index }) }
                                focused = 0
                            }) { Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.remove_reply, index + 1)) }
                        }
                    } else null,
                )
            }
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                TextButton(onClick = { inserting = true }) {
                    Icon(Icons.Outlined.DataObject, contentDescription = null)
                    Text(stringResource(R.string.insert_placeholder), Modifier.weight(1f, fill = false).padding(start = Space.s))
                }
                if (rule.replies.size < Rule.MAX_REPLIES) {
                    FilledTonalButton(
                        shape = MaterialTheme.shapes.small,
                        contentPadding = UiSize.buttonPadding,
                        onClick = { change { it.copy(replies = it.replies + "") } }) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Text(stringResource(R.string.add_reply), Modifier.weight(1f, fill = false).padding(start = Space.s))
                    }
                }
            }
            if (rule.replies.size > 1) {
                Segmented(
                    listOf(ReplyMode.ALL to stringResource(R.string.send_all), ReplyMode.RANDOM to stringResource(R.string.send_random)),
                    rule.replyMode,
                ) { mode -> change { it.copy(replyMode = mode) } }
            }
            if (BuildConfig.WEB_REPLY) OnlineReplyOptions(rule, change)
        }
    }
    if (inserting) {
        val labels = listOf(R.string.ph_name, R.string.ph_first_name, R.string.ph_last_name, R.string.ph_group, R.string.ph_message,
            R.string.ph_time, R.string.ph_hour, R.string.ph_minute, R.string.ph_date, R.string.ph_day,
            R.string.ph_day_of_month, R.string.ph_month, R.string.ph_year)
        val options = RuleEngine.PLACEHOLDERS.zip(labels).map { (token, label) -> SheetOption(token, stringResource(label), token) } +
            if (rule.kind == TriggerKind.TEXT && rule.matchType == MatchType.REGEX) {
                RuleEngine.CAPTURE_PLACEHOLDERS.mapIndexed { index, token ->
                    SheetOption(token, stringResource(R.string.ph_capture, index + 1), token)
                }
            } else emptyList()
        OptionSheet(
            title = stringResource(R.string.insert_title),
            options = options,
            selected = null,
            onDismiss = { inserting = false },
        ) { token ->
            val target = focused.coerceIn(0, rule.replies.lastIndex)
            change { current ->
                val text = current.replies[target]
                val joined = if (text.isEmpty() || text.endsWith(' ')) text + token else "$text $token"
                if (joined.length > Rule.MAX_REPLY) current
                else current.copy(replies = current.replies.toMutableList().apply { set(target, joined) })
            }
            inserting = false
        }
    }
}

@Composable
private fun OnlineReplyOptions(rule: Rule, change: ((Rule) -> Rule) -> Unit) {
    var expanded by rememberSaveable(rule.id) {
        mutableStateOf(listOf(rule.webUrl, rule.webHeaders, rule.aiPrompt, rule.sheetUrl).any { it.isNotBlank() })
    }
    OutlinedButton(
        shape = MaterialTheme.shapes.small,
        contentPadding = UiSize.buttonPadding,
        onClick = { expanded = !expanded }, modifier = Modifier.fillMaxWidth()) {
        Text(
            stringResource(if (expanded) R.string.hide_online_replies else R.string.show_online_replies),
            Modifier.weight(1f).padding(end = Space.s),
        )
        Icon(if (expanded) Icons.Filled.ArrowDropUp else Icons.Filled.ArrowDropDown, contentDescription = null)
    }
    if (expanded) {
        Hint(stringResource(R.string.online_reply_order))
        val badUrl = rule.webUrl.isNotBlank() && !WebReply.validUrl(rule.webUrl)
        OutlinedTextField(
            value = rule.webUrl,
            onValueChange = { text -> if (text.length <= WebReply.MAX_URL) change { it.copy(webUrl = text) } },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.web_reply_label)) },
            placeholder = { Text("https://") },
            singleLine = true,
            isError = badUrl,
            supportingText = { Text(stringResource(if (badUrl) R.string.web_reply_bad else R.string.web_reply_hint)) },
        )
        if (rule.webUrl.isNotBlank() || rule.webHeaders.isNotBlank()) {
            val badHeaders = WebReply.headers(rule.webHeaders) == null
            OutlinedTextField(
                value = rule.webHeaders,
                onValueChange = { text -> if (text.length <= WebReply.MAX_HEADERS_TEXT) change { it.copy(webHeaders = text) } },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.web_headers_label)) },
                placeholder = { Text("Authorization: Bearer …") },
                isError = badHeaders,
                supportingText = { Text(stringResource(if (badHeaders) R.string.web_headers_bad else R.string.web_headers_hint)) },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None),
                minLines = 1,
            )
        }
        OutlinedTextField(
            value = rule.aiPrompt,
            onValueChange = { text -> if (text.length <= AiReply.MAX_PROMPT) change { it.copy(aiPrompt = text) } },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.ai_reply_label)) },
            supportingText = { Text(stringResource(R.string.ai_reply_hint)) },
            minLines = 2,
        )
        val badSheet = rule.sheetUrl.isNotBlank() && !SheetReply.validUrl(rule.sheetUrl)
        OutlinedTextField(
            value = rule.sheetUrl,
            onValueChange = { text -> if (text.length <= WebReply.MAX_URL) change { it.copy(sheetUrl = text) } },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.sheet_reply_label)) },
            placeholder = { Text("https://docs.google.com/spreadsheets/") },
            singleLine = true,
            isError = badSheet,
            supportingText = { Text(stringResource(if (badSheet) R.string.sheet_reply_bad else R.string.sheet_reply_hint)) },
        )
    }
}

@Composable
private fun RenameDialog(current: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.rename)) },
        text = {
            OutlinedTextField(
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
    AlertDialog(
        onDismissRequest = onKeep,
        title = { Text(stringResource(R.string.discard_title)) },
        confirmButton = { TextButton(onClick = onDiscard) { Text(stringResource(R.string.discard)) } },
        dismissButton = { TextButton(onClick = onKeep) { Text(stringResource(R.string.keep_editing)) } },
    )
}

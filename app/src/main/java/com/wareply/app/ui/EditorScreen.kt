// The rule editor: step 1 picks the trigger, step 2 writes the replies, and optional conditions follow.
@file:OptIn(ExperimentalMaterial3Api::class)

package com.wareply.app.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.LastPage
import androidx.compose.material.icons.automirrored.outlined.ShortText
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Adjust
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DataObject
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FindInPage
import androidx.compose.material.icons.outlined.Functions
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.PauseCircle
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Spellcheck
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberSliderState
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.wareply.app.rules.ReplyMode
import com.wareply.app.rules.Rule
import com.wareply.app.rules.RuleEngine
import com.wareply.app.rules.RuleProblem
import com.wareply.app.rules.TriggerKind
import com.wareply.app.ui.theme.Accent
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
import com.wareply.app.web.AiReply
import com.wareply.app.web.SafeWorker
import com.wareply.app.web.SheetReply
import com.wareply.app.web.WebClient
import com.wareply.app.web.WebReply
import kotlin.math.roundToInt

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
                        IconButton(onClick = { renaming = true }) {
                            Icon(Icons.Outlined.Edit, contentDescription = stringResource(R.string.rename))
                        }
                    }
                },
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
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).imePadding(), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.widthIn(max = UiSize.contentMaxWidth).fillMaxWidth().verticalScroll(scroll)
                    .padding(start = Space.l, end = Space.l, top = Space.s, bottom = Space.xl),
                verticalArrangement = Arrangement.spacedBy(Space.m),
            ) {
                if (state.problems.isNotEmpty()) {
                    Text(
                        stringResource(R.string.fix_problems), color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                TriggerStep(rule, state.problems, vm::change)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ReplyStep(rule, state.problems, vm::change)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Space.s),
                    modifier = Modifier.padding(top = Space.xs),
                ) {
                    Text(stringResource(R.string.only_if), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
                    Text(
                        stringResource(R.string.optional), style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val who = whoSummary(rule)
                val time = whenSummary(rule.schedule)
                val delay = delaySummary(rule)
                val pause = rulePauseSummary(rule)
                val limit = pauseSummary(rule.followUpMinutes)
                RowGroup(
                    buildList<@Composable () -> Unit> {
                        if (rule.isFollowUp) {
                            add { ConditionRow(Icons.Outlined.Timer, stringResource(R.string.time_limit), limit) { vm.open(Page.TIME_LIMIT) } }
                        }
                        add { ConditionRow(Icons.Outlined.Group, stringResource(R.string.who), who) { vm.open(Page.WHO) } }
                        add { ConditionRow(Icons.Outlined.Schedule, stringResource(R.string.when_title), time, Accent.HIGHLIGHT) { vm.open(Page.WHEN) } }
                        add { ConditionRow(Icons.Outlined.HourglassEmpty, stringResource(R.string.delay), delay, Accent.HIGHLIGHT) { vm.open(Page.DELAY) } }
                        add { ConditionRow(Icons.Outlined.PauseCircle, stringResource(R.string.pause), pause, Accent.HIGHLIGHT) { vm.open(Page.PAUSE) } }
                    },
                )
                if (state.depth < Rule.MAX_DEPTH) {
                    val count = state.followUps(rule.id).size
                    val value = if (count == 0) {
                        stringResource(R.string.none)
                    } else {
                        pluralStringResource(R.plurals.follow_up_count, count, count)
                    }
                    RowGroup(
                        listOf<@Composable () -> Unit>({
                            ConditionRow(Icons.Outlined.AccountTree, stringResource(R.string.follow_ups), value, Accent.ACTION) { vm.open(Page.FOLLOW_UPS) }
                        }),
                    )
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

@Composable
private fun EditorStep(
    number: Int,
    title: String,
    accent: Accent = Accent.ACTION,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().animateContentSize(
            animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
            alignment = Alignment.TopStart,
        ),
        verticalArrangement = Arrangement.spacedBy(Space.m),
    ) {
        StepHeading(number, title, accent)
        content()
    }
}

@Composable
private fun TriggerStep(rule: Rule, problems: List<RuleProblem>, change: ((Rule) -> Rule) -> Unit) {
    var picking by rememberSaveable { mutableStateOf(false) }
    var testing by rememberSaveable { mutableStateOf(false) }
    var sample by rememberSaveable { mutableStateOf("") }
    val testFocus = remember { FocusRequester() }
    EditorStep(1, stringResource(R.string.step_trigger)) {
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
                OutlinedButton(onClick = { picking = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(rule.matchType.icon(), contentDescription = null, modifier = Modifier.size(UiSize.iconS))
                    Text(
                        stringResource(R.string.match_mode, stringResource(rule.matchType.label())),
                        Modifier.weight(1f).padding(horizontal = Space.s),
                    )
                    Icon(Icons.Outlined.ExpandMore, contentDescription = null)
                }
                if (rule.matchType == MatchType.REGEX) {
                    OutlinedTextField(
                        value = rule.trigger,
                        onValueChange = { text -> if (text.length <= Rule.MAX_TRIGGER) change { it.copy(trigger = text) } },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text(stringResource(R.string.trigger_regex_example)) },
                        label = { Text(stringResource(R.string.pattern)) },
                        isError = error != null,
                        supportingText = { Text(stringResource(error ?: rule.matchType.description())) },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None),
                        singleLine = true,
                    )
                } else {
                    Hint(stringResource(rule.matchType.description()))
                    RulePhraseList(rule.trigger) { trigger -> change { it.copy(trigger = trigger) } }
                    if (error != null) {
                        Text(stringResource(error), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                if (rule.trigger.isNotBlank() && !testing) {
                    TextButton(onClick = { testing = true }) {
                        Icon(Icons.Outlined.Science, contentDescription = null, modifier = Modifier.size(UiSize.iconS))
                        Spacer(Modifier.width(Space.s))
                        Text(stringResource(R.string.test_title))
                    }
                }
                if (testing) {
                    LaunchedEffect(Unit) { testFocus.requestFocus() }
                    TriggerTest(rule, sample, { if (it.length <= Rule.MAX_MESSAGE) sample = it }, Modifier.focusRequester(testFocus)) {
                        testing = false
                        sample = ""
                    }
                }
                if (rule.matchType == MatchType.SIMILAR) {
                    val similarityLabel = stringResource(R.string.similarity_value, rule.similarity)
                    Text(similarityLabel, style = MaterialTheme.typography.titleSmall)
                    val slider = rememberSliderState(
                        rule.similarity.toFloat(),
                        steps = (Rule.MAX_SIMILARITY - Rule.MIN_SIMILARITY) / 5 - 1,
                        trackRange = Rule.MIN_SIMILARITY.toFloat()..Rule.MAX_SIMILARITY.toFloat(),
                    )
                    LaunchedEffect(rule.similarity) { slider.value = rule.similarity.toFloat() }
                    Slider(
                        state = slider,
                        onValueChange = { value ->
                            slider.value = value
                            change { it.copy(similarity = value.roundToInt()) }
                        },
                        modifier = Modifier.fillMaxWidth().semantics { contentDescription = similarityLabel },
                    )
                    Hint(stringResource(R.string.similarity_info))
                }
            }
        }
    }
    if (picking) {
        OptionSheet(
            title = stringResource(R.string.match_question),
            options = MatchType.entries.map { type ->
                SheetOption(type, stringResource(type.label()), stringResource(type.description()), type.icon())
            },
            selected = rule.matchType,
            onDismiss = { picking = false },
        ) { type ->
            change { it.copy(matchType = type) }
            picking = false
        }
    }
}

@Composable
private fun RulePhraseList(trigger: String, onChange: (String) -> Unit) {
    val entries = remember(trigger) { RuleEngine.keywords(trigger) }
    var editing by rememberSaveable { mutableStateOf<Int?>(null) }
    PhraseList(
        entries, R.string.rule_phrases_empty, canAdd = true,
        onAdd = { editing = entries.size },
        onEdit = { editing = it },
        onRemove = { index -> onChange(entries.filterIndexed { position, _ -> position != index }.joinToString("\n")) },
    )
    editing?.let { index ->
        fun updated(phrase: String): String = entries.toMutableList().apply {
            if (index in indices) set(index, phrase) else add(phrase)
        }.joinToString("\n")
        PhraseDialog(
            entries.getOrNull(index).orEmpty(), Rule.MAX_TRIGGER, onDismiss = { editing = null },
            errorFor = { phrase ->
                when {
                    ',' in phrase -> R.string.rule_phrase_comma
                    RuleEngine.normalize(phrase).isBlank() -> R.string.phrase_required
                    updated(phrase).length > Rule.MAX_TRIGGER -> R.string.rule_phrases_limit
                    else -> null
                }
            },
            onSave = { phrase ->
                onChange(updated(phrase))
                editing = null
            },
        )
    }
}

private fun MatchType.icon(): ImageVector = when (this) {
    MatchType.EXACT -> Icons.Outlined.Adjust
    MatchType.CONTAINS -> Icons.Outlined.FindInPage
    MatchType.STARTS_WITH -> Icons.AutoMirrored.Outlined.ShortText
    MatchType.ENDS_WITH -> Icons.AutoMirrored.Outlined.LastPage
    MatchType.WILDCARD -> Icons.Outlined.StarOutline
    MatchType.SIMILAR -> Icons.Outlined.Spellcheck
    MatchType.REGEX -> Icons.Outlined.Functions
}

/** A scratch message checked live against the rule's keywords; nothing typed here is saved. */
@Composable
private fun TriggerTest(rule: Rule, sample: String, onSample: (String) -> Unit, modifier: Modifier, onClose: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val result = if (sample.isBlank()) null else RuleEngine.matchesText(rule, sample)
    val score = if (sample.isBlank()) null else RuleEngine.closestSimilarity(rule, sample)
    OutlinedTextField(
        value = sample,
        onValueChange = onSample,
        modifier = modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.try_message)) },
        placeholder = { Text(stringResource(R.string.try_message_placeholder)) },
        singleLine = true,
        leadingIcon = { Icon(Icons.Outlined.Science, contentDescription = null) },
        trailingIcon = { FieldIconButton(Icons.Outlined.Close, stringResource(R.string.close_test), onClick = onClose) },
        isError = result == MatchResult.INVALID,
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedContainerColor = colors.surfaceContainerHigh,
            focusedContainerColor = colors.surfaceContainerHigh,
            unfocusedBorderColor = Color.Transparent,
        ),
        supportingText = result?.let {
            {
                val matched = it == MatchResult.MATCH
                Row(
                    Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Space.xs),
                ) {
                    Icon(
                        if (matched) Icons.Outlined.CheckCircle else Icons.Outlined.Cancel,
                        contentDescription = null,
                        modifier = Modifier.size(UiSize.iconXs),
                        tint = if (matched) colors.primary else LocalContentColor.current,
                    )
                    Text(
                        stringResource(
                            when (it) {
                                MatchResult.MATCH -> R.string.matched
                                MatchResult.NO_MATCH -> R.string.no_match
                                MatchResult.INVALID -> R.string.trigger_invalid
                            },
                        ),
                        color = if (matched) colors.primary else Color.Unspecified,
                    )
                    if (score != null) {
                        val needed = rule.similarity.coerceIn(Rule.MIN_SIMILARITY, Rule.MAX_SIMILARITY)
                        Text(stringResource(R.string.similarity_score, score, needed))
                    }
                }
            }
        },
    )
}

@Composable
private fun ReplyStep(rule: Rule, problems: List<RuleProblem>, change: ((Rule) -> Rule) -> Unit) {
    // Which reply the insert sheet writes into: the one whose { } icon was tapped.
    var target by rememberSaveable { mutableIntStateOf(0) }
    var inserting by rememberSaveable { mutableStateOf(false) }
    EditorStep(2, stringResource(R.string.step_reply), accent = Accent.ORGANIZE) {
        SwitchRow(
            icon = Icons.Outlined.Block,
            title = stringResource(R.string.silent_title),
            supporting = stringResource(R.string.silent_info),
            checked = rule.silent,
            horizontalPadding = 0.dp,
        ) { on ->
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
                    modifier = Modifier.fillMaxWidth(),
                    label = {
                        Text(
                            if (rule.replies.size >
                                1
                            ) {
                                stringResource(R.string.reply_number, index + 1)
                            } else {
                                stringResource(R.string.reply)
                            },
                        )
                    },
                    placeholder = { Text(stringResource(R.string.reply_example)) },
                    // Starts as tall as every other field and grows with the text, up to a scrollable limit.
                    maxLines = 8,
                    isError = RuleProblem.REPLY_REQUIRED in problems && reply.isBlank(),
                    supportingText = if (RuleProblem.REPLY_REQUIRED in problems && index == 0) {
                        { Text(stringResource(R.string.reply_required)) }
                    } else {
                        null
                    },
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            FieldIconButton(Icons.Outlined.DataObject, stringResource(R.string.insert_placeholder)) {
                                target = index
                                inserting = true
                            }
                            if (rule.replies.size > 1) {
                                FieldIconButton(Icons.Outlined.Close, stringResource(R.string.remove_reply, index + 1)) {
                                    change { it.copy(replies = it.replies.filterIndexed { i, _ -> i != index }) }
                                }
                            }
                        }
                    },
                )
            }
            if (rule.replies.size < Rule.MAX_REPLIES) {
                AddButton(stringResource(R.string.add_reply), { change { it.copy(replies = it.replies + "") } })
            }
            if (rule.replies.size > 1) {
                Segmented(
                    listOf(ReplyMode.ALL to stringResource(R.string.send_all), ReplyMode.RANDOM to stringResource(R.string.send_random)),
                    rule.replyMode,
                ) { mode -> change { it.copy(replyMode = mode) } }
            }
            OnlineReplyOptions(rule, change)
        }
    }
    if (inserting) {
        InsertSheet(
            captures = rule.kind == TriggerKind.TEXT && rule.matchType == MatchType.REGEX,
            onDismiss = { inserting = false },
        ) { token ->
            val reply = target.coerceIn(0, rule.replies.lastIndex)
            change { current ->
                insertToken(current.replies[reply], token)
                    ?.let { current.copy(replies = current.replies.toMutableList().apply { set(reply, it) }) } ?: current
            }
            inserting = false
        }
    }
}

/** Online replies: pick one source, fill one field, press Test. Sources the rule already uses show first. */
@Composable
private fun OnlineReplyOptions(rule: Rule, change: ((Rule) -> Rule) -> Unit) {
    var expanded by rememberSaveable(rule.id) {
        mutableStateOf(listOf(rule.webUrl, rule.webHeaders, rule.aiPrompt, rule.sheetUrl).any { it.isNotBlank() })
    }
    OutlinedButton(
        contentPadding = UiSize.buttonPadding,
        onClick = { expanded = !expanded }, modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            stringResource(if (expanded) R.string.hide_online_replies else R.string.show_online_replies),
            Modifier.weight(1f).padding(end = Space.s),
        )
        DisclosureIcon(expanded)
    }
    if (!expanded) return
    var source by rememberSaveable(rule.id) { mutableStateOf(WebReply.firstSource(rule)) }
    var info by remember { mutableStateOf<InfoTopic?>(null) }
    info?.let { InfoTopicSheet(it, onDismiss = { info = null }) }
    Hint(stringResource(R.string.online_reply_order))
    Segmented(
        listOf(
            WebReply.Source.WEB to stringResource(R.string.online_web),
            WebReply.Source.AI to stringResource(R.string.online_ai),
            WebReply.Source.SHEET to stringResource(R.string.online_sheet),
        ),
        source,
        icons = mapOf(
            WebReply.Source.WEB to Icons.Outlined.Link,
            WebReply.Source.AI to Icons.Outlined.AutoAwesome,
            WebReply.Source.SHEET to Icons.Outlined.TableChart,
        ),
    ) { source = it }
    when (source) {
        WebReply.Source.WEB -> WebSourceFields(rule, change)

        WebReply.Source.AI -> OutlinedTextField(
            value = rule.aiPrompt,
            onValueChange = { text -> if (text.length <= AiReply.MAX_PROMPT) change { it.copy(aiPrompt = text) } },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.ai_reply_label)) },
            trailingIcon = { InfoButton { info = InfoTopic.AI_PROMPT } },
            placeholder = { Text(stringResource(R.string.ai_reply_example)) },
            supportingText = { Text(stringResource(R.string.ai_reply_hint)) },
            maxLines = 8,
        )

        WebReply.Source.SHEET -> {
            val badSheet = rule.sheetUrl.isNotBlank() && !SheetReply.validUrl(rule.sheetUrl)
            OutlinedTextField(
                value = rule.sheetUrl,
                onValueChange = { text -> if (text.length <= WebReply.MAX_URL) change { it.copy(sheetUrl = text) } },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.sheet_reply_label)) },
                leadingIcon = { Icon(Icons.Outlined.TableChart, contentDescription = null) },
                trailingIcon = { InfoButton { info = InfoTopic.SHEET } },
                placeholder = { Text("https://docs.google.com/spreadsheets/") },
                singleLine = true,
                isError = badSheet,
                supportingText = { Text(stringResource(if (badSheet) R.string.sheet_reply_bad else R.string.sheet_reply_hint)) },
            )
        }
    }
}

private sealed interface WebTest {
    data object Idle : WebTest
    data object Running : WebTest
    data class Done(val check: WebReply.Check, val sample: String) : WebTest
}

/** The web server address, optional headers, and a Test button that sends a sample message. */
@Composable
private fun WebSourceFields(rule: Rule, change: ((Rule) -> Rule) -> Unit) {
    val worker = remember { SafeWorker() }
    var test by remember(rule.id) { mutableStateOf<WebTest>(WebTest.Idle) }
    val badUrl = rule.webUrl.isNotBlank() && !WebReply.validUrl(rule.webUrl)
    OutlinedTextField(
        value = rule.webUrl,
        onValueChange = { text ->
            if (text.length <= WebReply.MAX_URL) {
                test = WebTest.Idle
                change { it.copy(webUrl = text) }
            }
        },
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.web_reply_label)) },
        leadingIcon = { Icon(Icons.Outlined.Link, contentDescription = null) },
        placeholder = { Text("https://") },
        singleLine = true,
        isError = badUrl,
        supportingText = { Text(stringResource(if (badUrl) R.string.web_reply_bad else R.string.web_reply_hint)) },
    )
    if (rule.webUrl.isNotBlank() || rule.webHeaders.isNotBlank()) {
        val badHeaders = WebReply.headers(rule.webHeaders) == null
        OutlinedTextField(
            value = rule.webHeaders,
            onValueChange = { text ->
                if (text.length <= WebReply.MAX_HEADERS_TEXT) {
                    test = WebTest.Idle
                    change { it.copy(webHeaders = text) }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.web_headers_label)) },
            placeholder = { Text("Authorization: Bearer …") },
            isError = badHeaders,
            supportingText = { Text(stringResource(if (badHeaders) R.string.web_headers_bad else R.string.web_headers_hint)) },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None),
            minLines = 1,
        )
    }
    val sampleMessage = stringResource(R.string.web_test_message)
    FilledTonalButton(
        onClick = {
            val early = WebReply.precheck(rule.webUrl, rule.webHeaders)
            if (early != null) {
                test = WebTest.Done(early, "")
            } else {
                test = WebTest.Running
                val url = rule.webUrl
                val headers = WebReply.headers(rule.webHeaders).orEmpty()
                val payload = WebReply.payload(sampleMessage, null, null, null, System.currentTimeMillis(), rule.name)
                worker.run(WebTest.Done(WebReply.Check.NO_ANSWER, ""), {
                    val answer = WebClient.fetchAnswer(url, payload, headers)
                    WebTest.Done(WebReply.diagnose(answer.code, answer.replies), answer.replies.firstOrNull().orEmpty())
                }) { test = it }
            }
        },
        enabled = rule.webUrl.isNotBlank() && test != WebTest.Running,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Icon(Icons.Outlined.Bolt, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
        Spacer(Modifier.width(ButtonDefaults.IconSpacing))
        Text(stringResource(R.string.web_test))
    }
    when (val result = test) {
        WebTest.Idle -> Unit

        WebTest.Running -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            CircularProgressIndicator(Modifier.size(UiSize.iconM), strokeWidth = UiSize.progressStroke)
            Text(stringResource(R.string.ai_testing), style = MaterialTheme.typography.bodyMedium)
        }

        is WebTest.Done -> {
            val ok = result.check == WebReply.Check.OK
            Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }, verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                    Icon(
                        if (ok) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
                        contentDescription = null,
                        tint = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    )
                    Text(
                        stringResource(
                            when (result.check) {
                                WebReply.Check.OK -> R.string.web_test_ok
                                WebReply.Check.BAD_ADDRESS -> R.string.web_reply_bad
                                WebReply.Check.BAD_HEADERS -> R.string.web_headers_bad
                                WebReply.Check.NO_ANSWER -> R.string.web_test_none
                                WebReply.Check.OFFLINE -> R.string.web_test_offline
                                WebReply.Check.REJECTED -> R.string.web_test_rejected
                                WebReply.Check.NOT_FOUND -> R.string.web_test_notfound
                                WebReply.Check.LIMIT -> R.string.web_test_limit
                                WebReply.Check.SERVER -> R.string.web_test_server
                            },
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                if (ok) Text(result.sample, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun RenameDialog(current: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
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
        icon = { Icon(Icons.Outlined.DeleteOutline, contentDescription = null) },
        title = { Text(stringResource(R.string.discard_title)) },
        confirmButton = { TextButton(onClick = onDiscard) { Text(stringResource(R.string.discard)) } },
        dismissButton = { TextButton(onClick = onKeep) { Text(stringResource(R.string.keep_editing)) } },
    )
}

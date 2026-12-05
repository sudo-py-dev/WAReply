// The rule editor: step 1 picks the trigger, step 2 writes the replies, and optional conditions follow.
@file:OptIn(ExperimentalMaterial3Api::class)

package com.wareply.app.ui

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
import androidx.compose.material.icons.outlined.Tune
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
import androidx.compose.material3.Surface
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
import com.wareply.app.rules.ReplyMode
import com.wareply.app.rules.Rule
import com.wareply.app.rules.RuleEngine
import com.wareply.app.rules.RuleProblem
import com.wareply.app.rules.TriggerKind
import com.wareply.app.ui.theme.Accent
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
import com.wareply.app.ui.theme.accent
import com.wareply.app.web.AiReply
import com.wareply.app.web.SafeWorker
import com.wareply.app.web.SheetReply
import com.wareply.app.web.WebClient
import com.wareply.app.web.WebReply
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

/** The optional conditions and follow-ups as one list: icon, name, current value, chevron. */
@Composable
private fun ConditionRows(rule: Rule, state: UiState, vm: AppViewModel) {
    val who = whoSummary(rule)
    val time = ruleWhenSummary(rule)
    val delay = delaySummary(rule)
    val pause = rulePauseSummary(rule)
    val limit = pauseSummary(rule.followUpMinutes)
    val more = moreSummary(rule)
    val followUps = state.followUps(rule.id).size
    val target = rule.goTo?.let { id -> state.settings.rules.firstOrNull { it.id == id } }
    val followUpValue = when {
        target != null -> stringResource(R.string.goto_value, ruleTitle(target))
        followUps == 0 -> stringResource(R.string.none)
        else -> pluralStringResource(R.plurals.follow_up_count, followUps, followUps)
    }
    RowGroup(
        buildList<@Composable () -> Unit> {
            if (rule.isFollowUp) {
                add { EditorRow(Icons.Outlined.Timer, stringResource(R.string.time_limit), limit) { vm.open(Page.TIME_LIMIT) } }
            }
            add { EditorRow(Icons.Outlined.Group, stringResource(R.string.who), who) { vm.open(Page.WHO) } }
            add { EditorRow(Icons.Outlined.Schedule, stringResource(R.string.when_title), time, Accent.HIGHLIGHT) { vm.open(Page.WHEN) } }
            add { EditorRow(Icons.Outlined.HourglassEmpty, stringResource(R.string.delay), delay, Accent.HIGHLIGHT) { vm.open(Page.DELAY) } }
            add { EditorRow(Icons.Outlined.PauseCircle, stringResource(R.string.pause), pause, Accent.HIGHLIGHT) { vm.open(Page.PAUSE) } }
            if (state.depth < Rule.MAX_DEPTH) {
                add {
                    EditorRow(Icons.Outlined.AccountTree, stringResource(R.string.follow_ups), followUpValue, Accent.ACTION) {
                        vm.open(Page.FOLLOW_UPS)
                    }
                }
            }
            add { EditorRow(Icons.Outlined.Tune, stringResource(R.string.more_options), more) { vm.open(Page.MORE) } }
        },
        dividerInset = EDITOR_ROW_TEXT_INSET,
    )
}

private val EDITOR_ROW_TEXT_INSET = Space.l + UiSize.iconL + Space.l

/** A compact one-line row: the value sits at the end so the whole rule reads at a glance. */
@Composable
private fun EditorRow(icon: ImageVector, title: String, value: String, accent: Accent = Accent.ORGANIZE, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = UiSize.listRowMinHeight)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {}
            .padding(start = Space.l, end = Space.s, top = Space.m, bottom = Space.m),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.l),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.accent(accent).ink)
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(
            value, Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End, maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
        Chevron()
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
                ReplyStep(rule, state.problems, vm::change)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Space.s),
                    itemVerticalAlignment = Alignment.Bottom,
                    modifier = Modifier.padding(start = Space.s, top = Space.s),
                ) {
                    Text(stringResource(R.string.only_if), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
                    Text(
                        stringResource(R.string.optional), style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                ConditionRows(rule, state, vm)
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

/** One numbered step of the editor on its own card, with an optional control at the end of the heading. */
@Composable
internal fun EditorStep(
    number: Int,
    title: String,
    accent: Accent = Accent.ACTION,
    action: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    CardSurface(Modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxWidth()
                .animateContentSize(
                    animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                    alignment = Alignment.TopStart,
                )
                .padding(Space.l),
            verticalArrangement = Arrangement.spacedBy(Space.m),
        ) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = UiSize.touchTarget),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.m),
            ) {
                Row(
                    Modifier.weight(1f).semantics(mergeDescendants = true) { heading() },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Space.m),
                ) {
                    StepBadge(number, accent)
                    Text(title, style = MaterialTheme.typography.titleLarge)
                }
                action()
            }
            content()
        }
    }
}

@Composable
private fun StepBadge(number: Int, accent: Accent) {
    val colors = MaterialTheme.colorScheme.accent(accent)
    Surface(shape = CircleShape, color = colors.container, contentColor = colors.onContainer) {
        Box(Modifier.size(STEP_BADGE), contentAlignment = Alignment.Center) {
            Text(number.toString(), style = MaterialTheme.typography.titleSmall)
        }
    }
}

private val STEP_BADGE = 32.dp

/** A compact outlined choice for a step heading, like "Contains" or "Text", that opens its options. */
@Composable
internal fun StepPill(label: String, description: String, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
        modifier = Modifier.heightIn(min = UiSize.touchTarget).semantics { contentDescription = description },
    ) {
        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.width(ButtonDefaults.IconSpacing))
        Icon(Icons.Outlined.ExpandMore, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
    }
}

@Composable
private fun SimilarityControl(rule: Rule, change: ((Rule) -> Rule) -> Unit) {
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

@Composable
private fun RegexField(rule: Rule, error: Int?, change: ((Rule) -> Rule) -> Unit) {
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
}

@Composable
private fun TriggerStep(rule: Rule, problems: List<RuleProblem>, change: ((Rule) -> Rule) -> Unit) {
    var picking by rememberSaveable { mutableStateOf(false) }
    var testing by rememberSaveable { mutableStateOf(false) }
    var sample by rememberSaveable { mutableStateOf("") }
    val testFocus = remember { FocusRequester() }
    val matchLabel = stringResource(rule.matchType.label())
    val matchDescription = stringResource(R.string.match_mode, matchLabel)
    EditorStep(
        1, stringResource(R.string.step_trigger),
        action = { if (rule.kind == TriggerKind.TEXT) StepPill(matchLabel, matchDescription) { picking = true } },
    ) {
        Segmented(
            buildList {
                add(TriggerKind.ANY to stringResource(R.string.trigger_any))
                add(TriggerKind.TEXT to stringResource(R.string.trigger_text))
                // A follow-up always answers an ongoing chat, so "first message" never applies.
                if (!rule.isFollowUp) add(TriggerKind.FIRST_MESSAGE to stringResource(R.string.trigger_first))
            },
            rule.kind,
        ) { kind -> change { it.copy(kind = kind) } }
        val stepTitle = stringResource(R.string.step_trigger)
        when (rule.kind) {
            TriggerKind.ANY -> HintRow(stringResource(R.string.trigger_any_info), stepTitle, stringResource(R.string.trigger_any_help))

            TriggerKind.FIRST_MESSAGE -> HintRow(stringResource(R.string.trigger_first_info), stepTitle, stringResource(R.string.trigger_first_help))

            TriggerKind.TEXT -> {
                val error = when {
                    RuleProblem.TRIGGER_REQUIRED in problems -> R.string.trigger_required
                    RuleProblem.TRIGGER_INVALID in problems -> R.string.trigger_invalid
                    else -> null
                }
                if (rule.matchType == MatchType.REGEX) {
                    RegexField(rule, error, change)
                } else {
                    HintRow(stringResource(rule.matchType.description()), stepTitle, stringResource(R.string.trigger_text_help))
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
                if (rule.matchType == MatchType.SIMILAR) SimilarityControl(rule, change)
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

/** The web server address, optional headers, and a Test button that sends a sample message. */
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

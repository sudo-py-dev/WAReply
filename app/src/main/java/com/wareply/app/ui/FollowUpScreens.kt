// Follow-up replies: answers that only apply right after a rule replied, such as the options of a menu.
package com.wareply.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Reply
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.wareply.app.R
import com.wareply.app.rules.MatchType
import com.wareply.app.rules.Rule
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize

/**
 * The follow-up replies of the open rule, laid out as a conversation: what WAReply sends, then one row
 * per answer the person may send and the reply to it. Each row opens in place with those two
 * fields and an Advanced section: how the answer is matched, the wait and the time limit.
 */
@Composable
fun FollowUpsScreen(state: UiState, snackbar: SnackbarHostState, vm: AppViewModel) {
    val rule = state.draft ?: return
    val children = state.followUps(rule.id)
    // A rule can point at another rule's follow-ups instead of having its own, like a menu that loops back.
    var goTo by rememberSaveable(rule.id) { mutableStateOf(rule.goTo != null) }
    // The follow-up open for editing: its id, or empty for a new one. Only one is open at a time.
    var open by rememberSaveable(rule.id) { mutableStateOf<String?>(null) }
    val title = stringResource(R.string.follow_ups)
    ConditionPage(title, vm::back, snackbar) {
        SectionCard(null) {
            Text(stringResource(R.string.follow_ups_how), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
            HintRow(stringResource(R.string.follow_ups_empty), title, stringResource(R.string.follow_ups_help))
            rule.replies.firstOrNull { it.isNotBlank() }?.let { reply ->
                // The parent's reply is usually the menu the follow-ups answer, so keep it in view.
                Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                    Column(Modifier.fillMaxWidth().padding(Space.m), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                        Text(
                            stringResource(R.string.this_rule_replies), style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(reply, style = MaterialTheme.typography.bodyMedium, maxLines = 8, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        if (!goTo) {
            if (children.isNotEmpty()) {
                CardSurface {
                    Column(Modifier.fillMaxWidth().padding(vertical = Space.s).animateContentSize()) {
                        children.forEach { child ->
                            if (open == child.id) {
                                FollowUpEditor(
                                    child, child.trigger,
                                    onSave = { edit ->
                                        if (vm.changeFollowUp(child.id) { edit.applyTo(it) }) open = null
                                    },
                                    onCancel = { open = null },
                                    onMore = { open = null; vm.edit(child.id) },
                                    onDelete = { open = null; vm.delete(child.id) },
                                )
                            } else {
                                FollowUpRow(child, onToggle = { vm.setRuleEnabled(child.id, it) }) { open = child.id }
                            }
                        }
                    }
                }
            }
            if (open == "") {
                CardSurface {
                    FollowUpEditor(
                        null, (children.size + 1).toString(),
                        onSave = { edit -> if (vm.saveFollowUp(null, edit.answer, edit.reply)) open = null },
                        onCancel = { open = null },
                        onMore = null,
                        onDelete = null,
                    )
                }
            }
            val room = state.settings.rules.size + (if (state.isNew) 2 else 1) <= Rule.MAX_RULES
            if (room) {
                AddButton(
                    stringResource(R.string.add_follow_up),
                    { open = "" },
                    Modifier.fillMaxWidth(),
                    enabled = !state.saving,
                    prominent = children.isEmpty(),
                )
                if (state.isNew || state.dirty) Hint(stringResource(R.string.add_follow_up_saves), Modifier.padding(horizontal = Space.xs))
            } else {
                Text(stringResource(R.string.rule_limit, Rule.MAX_RULES))
            }
        }
        // Reusing another rule's replies is the advanced case, so it sits last.
        CardSurface {
            SettingRow(
                Icons.Outlined.Replay, stringResource(R.string.goto_switch), stringResource(R.string.goto_switch_desc),
                onClick = {
                    goTo = !goTo
                    if (!goTo) vm.change { it.copy(goTo = null) }
                },
                stateDescription = stringResource(if (goTo) R.string.switch_on else R.string.status_off),
                trailing = { Switch(checked = goTo, onCheckedChange = null) },
            )
        }
        if (goTo) GoToRule(state, rule, vm)
    }
}

/** One follow-up as "they send [answer] → WAReply replies [text]". */
@Composable
private fun FollowUpRow(child: Rule, onToggle: (Boolean) -> Unit, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val switchLabel = stringResource(if (child.enabled) R.string.rule_switch_turn_off else R.string.rule_switch_turn_on, ruleTitle(child))
    val switchState = stringResource(if (child.enabled) R.string.rule_on else R.string.rule_off)
    Row(Modifier.fillMaxWidth().padding(end = Space.s), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).clickable(role = Role.Button, onClick = onClick).heightIn(min = UiSize.touchTarget)
                .padding(start = Space.l, end = Space.s, top = Space.s, bottom = Space.s),
            horizontalArrangement = Arrangement.spacedBy(Space.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // The answer the person sends, as a chip, like a menu number.
            Surface(shape = MaterialTheme.shapes.medium, color = colors.primaryContainer, contentColor = colors.onPrimaryContainer) {
                Box(Modifier.widthIn(min = UiSize.touchTarget).padding(horizontal = Space.s, vertical = Space.s), contentAlignment = Alignment.Center) {
                    Text(
                        child.trigger, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = UiSize.touchTarget * 2),
                    )
                }
            }
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.follow_up_replies), style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                Text(
                    child.replies.firstOrNull { it.isNotBlank() } ?: stringResource(R.string.silent_summary),
                    style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
            Chevron()
        }
        ChatSwitch(
            checked = child.enabled,
            onChange = onToggle,
            modifier = Modifier.semantics {
                contentDescription = switchLabel
                stateDescription = switchState
            },
        )
    }
}

/** What the open follow-up card holds: the answer, the reply and the advanced options. */
private data class FollowUpEdit(val answer: String, val reply: String, val match: MatchType, val low: Int, val high: Int, val minutes: Int) {
    fun applyTo(rule: Rule): Rule = rule.copy(
        trigger = answer.trim(),
        replies = listOf(reply) + rule.replies.drop(1),
        matchType = match,
        delayMin = low,
        delayMax = high,
        followUpMinutes = minutes,
    )
}

/**
 * A follow-up opened in place: what the person sends and what WAReply answers, with the rarer options
 * folded under Advanced. A new follow-up ([child] null) has only the two fields; the rest keep their defaults.
 */
@Composable
private fun FollowUpEditor(
    child: Rule?,
    suggested: String,
    onSave: (FollowUpEdit) -> Unit,
    onCancel: () -> Unit,
    onMore: (() -> Unit)?,
    onDelete: (() -> Unit)?,
) {
    var answer by rememberSaveable(child?.id) { mutableStateOf(suggested) }
    var reply by rememberSaveable(child?.id) { mutableStateOf(child?.replies?.firstOrNull().orEmpty()) }
    var match by rememberSaveable(child?.id) { mutableStateOf(child?.matchType ?: MatchType.EXACT) }
    var low by rememberSaveable(child?.id) { mutableIntStateOf(child?.delayMin ?: 0) }
    var high by rememberSaveable(child?.id) { mutableIntStateOf(child?.delayMax ?: 0) }
    var minutes by rememberSaveable(child?.id) { mutableIntStateOf(child?.followUpMinutes ?: DEFAULT_MINUTES) }
    var advanced by rememberSaveable(child?.id) { mutableStateOf(false) }
    var picking by rememberSaveable(child?.id) { mutableStateOf(false) }
    val valid = answer.isNotBlank() && answer.length <= Rule.MAX_TRIGGER && reply.isNotBlank() && reply.length <= Rule.MAX_REPLY
    Column(Modifier.fillMaxWidth().padding(Space.l), verticalArrangement = Arrangement.spacedBy(Space.m)) {
        ChatTextField(
            value = answer,
            onValueChange = { if (it.length <= Rule.MAX_TRIGGER) answer = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.follow_up_answer)) },
            supportingText = { Text(stringResource(R.string.follow_up_answer_hint)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None),
        )
        ChatTextField(
            value = reply,
            onValueChange = { if (it.length <= Rule.MAX_REPLY) reply = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.follow_up_replies)) },
            minLines = 3,
            maxLines = 6,
        )
        if (child != null) {
            TextButton(onClick = { advanced = !advanced }) {
                Text(stringResource(R.string.advanced))
                Icon(if (advanced) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, contentDescription = null)
            }
            AnimatedVisibility(advanced) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                    Text(stringResource(R.string.match_question), style = MaterialTheme.typography.labelLarge)
                    StepPill(stringResource(match.label()), stringResource(R.string.match_mode, stringResource(match.label()))) { picking = true }
                    Text(stringResource(R.string.delay_wait), style = MaterialTheme.typography.labelLarge)
                    ChoiceChips(
                        (DELAY_PRESETS + (low to high)).distinct().map { (first, last) ->
                            (first to last) to if (last == 0) stringResource(R.string.off) else stringResource(R.string.seconds_range, first, last)
                        },
                        low to high,
                    ) { (first, last) ->
                        low = first
                        high = last
                    }
                    Text(stringResource(R.string.time_limit_title), style = MaterialTheme.typography.labelLarge)
                    ChoiceChips(
                        (listOf(5, 10, 30, 60, 24 * 60) + minutes).distinct().sorted().map { it to pauseSummary(it) },
                        minutes,
                    ) { minutes = it }
                    onMore?.let { TextButton(onClick = it) { Text(stringResource(R.string.more_options)) } }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            if (onDelete != null) {
                TextButton(onClick = onDelete) { Text(stringResource(R.string.follow_up_delete), color = MaterialTheme.colorScheme.error) }
            } else {
                Spacer(Modifier)
            }
            Row {
                TextButton(onClick = onCancel) { Text(stringResource(R.string.cancel)) }
                TextButton(onClick = { onSave(FollowUpEdit(answer, reply, match, low, high, minutes)) }, enabled = valid) {
                    Text(stringResource(R.string.save))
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
            selected = match,
            onDismiss = { picking = false },
        ) { type ->
            match = type
            picking = false
        }
    }
}

private const val DEFAULT_MINUTES = 10
private val DELAY_PRESETS = listOf(0 to 0, 5 to 15, 30 to 60, 60 to 180)

/** Picks the rule whose follow-ups answer after this one: any other rule that has follow-ups. */
@Composable
private fun GoToRule(state: UiState, rule: Rule, vm: AppViewModel) {
    val targets = state.settings.rules.filter { it.id != rule.id && state.followUps(it.id).isNotEmpty() }
    SectionCard(null) {
        Hint(stringResource(R.string.goto_info))
        if (targets.isEmpty()) {
            EmptyNote(Icons.AutoMirrored.Outlined.Reply, stringResource(R.string.goto_empty))
        } else {
            Column(Modifier.selectableGroup()) {
                targets.forEach { target ->
                    Choice(selected = rule.goTo == target.id, label = ruleTitle(target)) {
                        vm.change { it.copy(goTo = target.id) }
                    }
                }
            }
        }
    }
}

@Composable
fun TimeLimitScreen(rule: Rule, change: ((Rule) -> Rule) -> Unit, onDone: () -> Unit) {
    ConditionPage(stringResource(R.string.time_limit), onDone) {
        SectionCard(stringResource(R.string.time_limit_title)) {
            Hint(stringResource(R.string.time_limit_info))
            Column(Modifier.selectableGroup()) {
                (listOf(5, 10, 30, 60, 24 * 60) + rule.followUpMinutes).distinct().sorted().forEach { minutes ->
                    Choice(selected = rule.followUpMinutes == minutes, label = pauseSummary(minutes)) {
                        change { it.copy(followUpMinutes = minutes) }
                    }
                }
            }
        }
    }
}

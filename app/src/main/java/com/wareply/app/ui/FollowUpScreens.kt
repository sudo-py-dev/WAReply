// Follow-up replies: answers that only apply right after a rule replied, such as the options of a menu.
package com.wareply.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Reply
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.wareply.app.R
import com.wareply.app.rules.Rule
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize

/** Which follow-up the quick form edits: [id] null adds a new one starting from [answer]. */
private data class FollowUpForm(val id: String?, val answer: String, val reply: String)

/**
 * The follow-up replies of the open rule, laid out as a conversation: what WAReply sends, then one row
 * per answer the person may send and the reply to it. Each row opens a short form with just those two
 * fields; the full editor is one tap further for everything else.
 */
@Composable
fun FollowUpsScreen(state: UiState, snackbar: SnackbarHostState, vm: AppViewModel) {
    val rule = state.draft ?: return
    val children = state.followUps(rule.id)
    // A rule can point at another rule's follow-ups instead of having its own, like a menu that loops back.
    var goTo by rememberSaveable(rule.id) { mutableStateOf(rule.goTo != null) }
    var form by rememberSaveable(rule.id, stateSaver = formSaver) { mutableStateOf<FollowUpForm?>(null) }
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
                    Column(Modifier.fillMaxWidth().padding(vertical = Space.s)) {
                        children.forEach { child ->
                            FollowUpRow(child) { form = FollowUpForm(child.id, child.trigger, child.replies.firstOrNull().orEmpty()) }
                        }
                    }
                }
            }
            val room = state.settings.rules.size + (if (state.isNew) 2 else 1) <= Rule.MAX_RULES
            if (room) {
                AddButton(
                    stringResource(R.string.add_follow_up),
                    { form = FollowUpForm(null, (children.size + 1).toString(), "") },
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
    form?.let { current ->
        FollowUpDialog(
            current,
            onDismiss = { form = null },
            onSave = { answer, reply -> if (vm.saveFollowUp(current.id, answer, reply)) form = null },
            onMore = current.id?.let { id -> { form = null; vm.edit(id) } },
            onDelete = current.id?.let { id -> { form = null; vm.delete(id) } },
        )
    }
}

private val formSaver = listSaver<FollowUpForm?, String>(
    save = { form -> form?.let { listOf(it.id.orEmpty(), it.answer, it.reply) } ?: emptyList() },
    restore = { list -> if (list.size == 3) FollowUpForm(list[0].ifEmpty { null }, list[1], list[2]) else null },
)

/** One follow-up as "they send [answer] → WAReply replies [text]". */
@Composable
private fun FollowUpRow(child: Rule, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).heightIn(min = UiSize.touchTarget)
            .padding(horizontal = Space.l, vertical = Space.s),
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
}

/** The quick form: what the person sends and what WAReply answers. Everything else is in the full editor. */
@Composable
private fun FollowUpDialog(
    form: FollowUpForm,
    onDismiss: () -> Unit,
    onSave: (answer: String, reply: String) -> Unit,
    onMore: (() -> Unit)?,
    onDelete: (() -> Unit)?,
) {
    var answer by rememberSaveable(form.id) { mutableStateOf(form.answer) }
    var reply by rememberSaveable(form.id) { mutableStateOf(form.reply) }
    val valid = answer.isNotBlank() && answer.length <= Rule.MAX_TRIGGER && reply.isNotBlank() && reply.length <= Rule.MAX_REPLY
    AlertDialog(
        shape = MaterialTheme.shapes.medium,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (form.id == null) R.string.new_follow_up else R.string.follow_up)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Space.m)) {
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
                if (onMore != null || onDelete != null) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        onMore?.let { TextButton(onClick = it) { Text(stringResource(R.string.more_options)) } }
                        onDelete?.let {
                            TextButton(onClick = it) { Text(stringResource(R.string.follow_up_delete), color = MaterialTheme.colorScheme.error) }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(answer, reply) }, enabled = valid) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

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

// Follow-up rules: answers that only apply right after a rule replied, such as the options of a menu.
package com.wareply.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Reply
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.wareply.app.R
import com.wareply.app.rules.Rule
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize

@Composable
fun FollowUpsScreen(state: UiState, snackbar: SnackbarHostState, vm: AppViewModel) {
    val rule = state.draft ?: return
    val children = state.followUps(rule.id)
    // A rule can point at another rule's follow-ups instead of having its own, like a menu that loops back.
    var goTo by rememberSaveable(rule.id) { mutableStateOf(rule.goTo != null) }
    val title = stringResource(R.string.follow_ups)
    ConditionPage(title, vm::back, snackbar) {
        Segmented(
            listOf(false to stringResource(R.string.follow_mode_own), true to stringResource(R.string.follow_mode_goto)),
            goTo,
        ) { on ->
            goTo = on
            if (!on) vm.change { it.copy(goTo = null) }
        }
        if (goTo) {
            GoToRule(state, rule, vm)
            return@ConditionPage
        }
        SectionCard(stringResource(R.string.follow_ups_how)) {
            HintRow(stringResource(R.string.follow_ups_info), title, stringResource(R.string.follow_ups_help))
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
        if (children.isEmpty()) {
            EmptyNote(Icons.AutoMirrored.Outlined.Reply, stringResource(R.string.follow_ups_empty))
        }
        children.forEachIndexed { index, child ->
            RuleCard(
                child, index, children.size, state.followUps(child.id).size,
                canDuplicate = false, vm = vm,
            )
        }
        val room = state.settings.rules.size + (if (state.isNew) 2 else 1) <= Rule.MAX_RULES
        if (room) {
            AddButton(stringResource(R.string.add_follow_up), vm::addFollowUp, Modifier.fillMaxWidth(), enabled = !state.saving)
            if (state.isNew || state.dirty) Hint(stringResource(R.string.add_follow_up_saves), Modifier.padding(horizontal = Space.xs))
        } else {
            Text(stringResource(R.string.rule_limit, Rule.MAX_RULES))
        }
    }
}

/** Picks the rule whose follow-ups answer after this one: any other rule that has follow-ups. */
@Composable
private fun GoToRule(state: UiState, rule: Rule, vm: AppViewModel) {
    val targets = state.settings.rules.filter { it.id != rule.id && state.followUps(it.id).isNotEmpty() }
    SectionCard(stringResource(R.string.follow_mode_goto)) {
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

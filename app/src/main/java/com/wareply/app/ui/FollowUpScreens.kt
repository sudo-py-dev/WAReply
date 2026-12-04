// Follow-up rules: answers that only apply right after a rule replied, such as the options of a menu.
package com.wareply.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
    ConditionPage(stringResource(R.string.follow_ups), vm::back, snackbar) {
        SectionCard(stringResource(R.string.follow_ups_how)) {
            Hint(stringResource(R.string.follow_ups_info))
            rule.replies.firstOrNull { it.isNotBlank() }?.let { reply ->
                // The parent's reply is usually the menu the follow-ups answer, so keep it in view.
                Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                    Column(Modifier.fillMaxWidth().padding(Space.m), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                        Text(stringResource(R.string.this_rule_replies), style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary)
                        Text(reply, style = MaterialTheme.typography.bodyMedium, maxLines = 8, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        if (children.isEmpty()) {
            Hint(stringResource(R.string.follow_ups_empty), Modifier.padding(horizontal = Space.xs))
        }
        children.forEachIndexed { index, child ->
            RuleCard(child, index, children.size, state.followUps(child.id).size,
                canDuplicate = false, enabled = !state.saving, vm = vm)
        }
        val room = state.settings.rules.size + (if (state.isNew) 2 else 1) <= Rule.MAX_RULES
        if (room) {
            FilledTonalButton(
                shape = MaterialTheme.shapes.small,
                contentPadding = UiSize.buttonPadding,
                onClick = vm::addFollowUp, enabled = !state.saving, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Text(stringResource(R.string.add_follow_up), Modifier.padding(start = Space.s))
            }
            if (state.isNew || state.dirty) Hint(stringResource(R.string.add_follow_up_saves), Modifier.padding(horizontal = Space.xs))
        } else {
            Text(stringResource(R.string.rule_limit, Rule.MAX_RULES))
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

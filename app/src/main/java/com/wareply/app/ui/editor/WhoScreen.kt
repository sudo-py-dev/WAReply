// Condition page: who gets replies.
@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.wareply.app.ui.editor

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.wareply.app.R
import com.wareply.app.rules.ChatScope
import com.wareply.app.rules.ContactFilter
import com.wareply.app.rules.Rule
import com.wareply.app.rules.RuleProblem
import com.wareply.app.ui.components.Choice
import com.wareply.app.ui.components.Hint
import com.wareply.app.ui.components.SectionCard
import com.wareply.app.ui.components.Segmented
import com.wareply.app.ui.theme.Space

@Composable
fun WhoScreen(
    rule: Rule,
    problems: List<RuleProblem>,
    change: ((Rule) -> Rule) -> Unit,
    onDone: () -> Unit,
) {
    // Opening this page is the review an update asked for: the mark goes, and the rule stays off until the user turns it on.
    LaunchedEffect(rule.id) {
        if (rule.reviewWho) change { it.copy(reviewWho = false) }
    }
    ConditionPage(stringResource(R.string.who), onDone) {
        RecipientOptions(rule, problems, change)
    }
}

@Composable
internal fun RecipientOptions(rule: Rule, problems: List<RuleProblem>, change: ((Rule) -> Rule) -> Unit) {
    SectionCard(stringResource(R.string.chat_type)) {
        Segmented(
            listOf(
                ChatScope.DIRECT to stringResource(R.string.who_individuals),
                ChatScope.GROUPS to stringResource(R.string.who_groups),
                ChatScope.ALL to stringResource(R.string.who_both_short),
            ),
            rule.chats,
        ) { scope -> change { it.copy(chats = scope) } }
        if (rule.chats != ChatScope.GROUPS) {
            Text(
                stringResource(R.string.senders),
                modifier = Modifier.padding(top = Space.xs),
                style = MaterialTheme.typography.titleSmall,
            )
            SenderChoices(rule.contacts, enabled = rule.only.isEmpty()) { filter -> change { it.copy(contacts = filter) } }
            if (rule.only.isNotEmpty()) Hint(stringResource(R.string.only_list_decides))
        }
    }
    val invalid = RuleProblem.NAME_INVALID in problems
    ChatList(stringResource(R.string.only_these), stringResource(R.string.only_these_info), rule.only, invalid) { list ->
        change { it.copy(only = list) }
    }
    // The skip list is rarely needed, so it stays behind a link until it is used or already has names.
    var showSkip by rememberSaveable { mutableStateOf(false) }
    if (showSkip || rule.ignore.isNotEmpty()) {
        ChatList(stringResource(R.string.never_these), stringResource(R.string.never_these_info), rule.ignore, invalid) { list ->
            change { it.copy(ignore = list) }
        }
    } else {
        TextButton(onClick = { showSkip = true }, Modifier.padding(horizontal = Space.s)) { Text(stringResource(R.string.add_exception)) }
    }
}

/** Which private-chat senders get the reply. */
@Composable
internal fun SenderChoices(selected: ContactFilter, enabled: Boolean = true, onSelect: (ContactFilter) -> Unit) {
    Column(Modifier.fillMaxWidth().selectableGroup()) {
        listOf(
            ContactFilter.EVERYONE to R.string.everyone,
            ContactFilter.SAVED to R.string.sender_saved,
            ContactFilter.UNKNOWN to R.string.sender_unknown,
        ).forEach { (filter, label) ->
            Choice(selected == filter, stringResource(label), enabled = enabled) { onSelect(filter) }
        }
    }
}

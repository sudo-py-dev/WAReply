// The quick form for one follow-up: the answer it waits for and its reply.
package com.wareply.app.ui.editor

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
import com.wareply.app.ui.components.ChatTextField
import com.wareply.app.ui.components.ChoiceChips
import com.wareply.app.ui.components.MatchTypeSheet
import com.wareply.app.ui.components.label
import com.wareply.app.ui.components.pauseSummary
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize

/** What the open follow-up card holds: the answer, the reply and the advanced options. */
internal data class FollowUpEdit(val answer: String, val reply: String, val match: MatchType, val low: Int, val high: Int, val minutes: Int) {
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
internal fun FollowUpEditor(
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
        MatchTypeSheet(match, onDismiss = { picking = false }) { type ->
            match = type
            picking = false
        }
    }
}

private const val DEFAULT_MINUTES = 10
private val DELAY_PRESETS = listOf(0 to 0, 5 to 15, 30 to 60, 60 to 180)

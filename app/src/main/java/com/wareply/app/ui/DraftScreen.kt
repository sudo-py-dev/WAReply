// Create a rule from plain words: the user describes the replies they want, their own AI provider
// drafts the rules, and nothing is saved until the user reviews them. The description goes only to
// the provider the user set up, under the user's own key. The call itself lives in AppViewModel,
// and one failed answer goes back for a single fix before giving up.
package com.wareply.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.SubdirectoryArrowRight
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import com.wareply.app.AppPrefs
import com.wareply.app.R
import com.wareply.app.rules.ReplyMode
import com.wareply.app.rules.Rule
import com.wareply.app.rules.RuleTree
import com.wareply.app.rules.TriggerKind
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
import com.wareply.app.web.AiDraft
import com.wareply.app.web.AiProvider

@Composable
fun DraftScreen(state: UiState, vm: AppViewModel) {
    val context = LocalContext.current
    val prefs = remember(context) { AppPrefs(context) }
    var description by rememberSaveable { mutableStateOf("") }
    val call = state.draftCall
    val running = call == DraftCall.Running
    val draft = state.pendingDraft
    SubPage(stringResource(R.string.draft_title), vm::back, spacing = Space.m) {
        // Read on every visit: the setup steps send the user to the AI page and back.
        val endpoint = prefs.aiEndpoint
        val model = prefs.aiModel
        if (!AiDraft.ready(prefs.aiKey, endpoint, model)) {
            SetupSteps(vm)
            return@SubPage
        }
        Hint(stringResource(R.string.draft_intro))
        Hint(
            stringResource(R.string.draft_using, AiProvider.detect(endpoint).title.ifEmpty { endpoint }, model) +
                " " + stringResource(R.string.draft_privacy),
        )
        ChatTextField(
            value = description,
            // A paste over the limit is cut, not ignored.
            onValueChange = { description = it.take(AiDraft.MAX_DESCRIPTION) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.draft_field)) },
            placeholder = { Text(stringResource(R.string.draft_example)) },
            supportingText = { Text(stringResource(R.string.draft_count, description.length, AiDraft.MAX_DESCRIPTION)) },
            minLines = 3,
            // Locked while the AI works and while its rules wait for review, so what is shown matches what was asked.
            enabled = !running && draft == null,
        )
        when (call) {
            DraftCall.Running -> Row(
                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.s),
            ) {
                CircularProgressIndicator(Modifier.size(UiSize.iconM), strokeWidth = UiSize.progressStroke)
                Text(stringResource(R.string.draft_working), style = MaterialTheme.typography.bodyMedium)
            }

            is DraftCall.Failed -> Text(
                failureText(call.failure),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )

            DraftCall.Idle -> Unit
        }
        if (draft == null) {
            Button(
                onClick = { vm.generateDraft(description) },
                enabled = description.isNotBlank() && !running,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                Text(stringResource(if (call is DraftCall.Failed) R.string.draft_try_again else R.string.draft_generate))
            }
        } else {
            ReviewList(draft, vm)
        }
    }
}

@Composable
private fun failureText(failure: AiDraft.Failure): String = when (failure) {
    AiDraft.Failure.KEY -> stringResource(R.string.ai_test_key)
    AiDraft.Failure.MODEL_OR_ADDRESS -> stringResource(R.string.ai_test_model)
    AiDraft.Failure.LIMIT -> stringResource(R.string.ai_test_limit)
    AiDraft.Failure.SERVER -> stringResource(R.string.ai_test_server)
    AiDraft.Failure.OFFLINE -> stringResource(R.string.draft_failed_offline)
    AiDraft.Failure.READ -> stringResource(R.string.draft_failed_read)
    AiDraft.Failure.EMPTY -> stringResource(R.string.draft_failed_empty)
    AiDraft.Failure.PROBLEMS -> stringResource(R.string.draft_failed_problems)
    AiDraft.Failure.TOO_MANY -> pluralStringResource(R.plurals.draft_failed_too_many, Rule.MAX_RULES, Rule.MAX_RULES)
}

/** The rules the AI made, for review. Follow-ups sit under their parent; each card can be dropped. */
@Composable
private fun ReviewList(draft: List<Rule>, vm: AppViewModel) {
    val top = RuleTree.children(draft, null)
    Text(
        pluralStringResource(R.plurals.draft_review_title, draft.size, draft.size),
        Modifier.padding(top = Space.s).semantics { heading() },
        style = MaterialTheme.typography.titleMedium,
    )
    Hint(stringResource(R.string.draft_review_note))
    top.forEach { rule -> DraftCard(draft, rule, depth = 0, vm = vm) }
    Button(onClick = vm::saveDraft, modifier = Modifier.fillMaxWidth().padding(top = Space.s)) {
        Text(pluralStringResource(R.plurals.draft_add, draft.size, draft.size))
    }
    TextButton(onClick = vm::dismissDraft, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.draft_discard))
    }
}

/** One drafted rule the way it will behave: trigger, who, when, timing and every reply, then its follow-ups. */
@Composable
private fun DraftCard(draft: List<Rule>, rule: Rule, depth: Int, vm: AppViewModel) {
    val title = ruleTitle(rule)
    Row(Modifier.fillMaxWidth().padding(start = Space.l * depth)) {
        if (depth > 0) {
            Icon(
                Icons.AutoMirrored.Outlined.SubdirectoryArrowRight,
                contentDescription = stringResource(R.string.follow_up),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = Space.l, end = Space.xs).size(UiSize.iconM),
            )
        }
        CardSurface(Modifier.weight(1f)) {
            Column(Modifier.padding(Space.l), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHighest, modifier = Modifier.size(UiSize.avatar)) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                triggerInfo(rule).icon(), contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(UiSize.iconM),
                            )
                        }
                    }
                    Spacer(Modifier.width(Space.m))
                    Text(
                        title,
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    IconButton(onClick = { vm.removeDraftRule(rule.id) }) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = stringResource(R.string.draft_remove_rule, title))
                    }
                }
                if (rule.kind == TriggerKind.TEXT && rule.trigger.isNotBlank()) {
                    DraftDetail(Icons.Outlined.TextFields, rule.trigger, stringResource(rule.matchType.label()))
                }
                DraftDetail(Icons.Outlined.Groups, whoSummary(rule))
                DraftDetail(Icons.Outlined.Schedule, ruleWhenSummary(rule))
                if (rule.delayMax > 0) DraftDetail(Icons.Outlined.HourglassEmpty, delaySummary(rule))
                if (rule.once || rule.pauseMinutes > 0 || rule.pauseUntil >= 0) DraftDetail(Icons.Outlined.Timer, rulePauseSummary(rule))
                if (rule.chance < Rule.MAX_CHANCE || rule.notify || rule.label.isNotBlank() || rule.apps.isNotEmpty()) {
                    DraftDetail(Icons.Outlined.Tune, moreSummary(rule))
                }
                Replies(rule)
            }
        }
    }
    RuleTree.children(draft, rule.id).forEach { DraftCard(draft, it, depth = depth + 1, vm = vm) }
}

/** Every reply as a chat bubble, so the user reads exactly what would be sent. */
@Composable
private fun Replies(rule: Rule) {
    if (rule.silent) {
        DraftDetail(Icons.Outlined.NotificationsOff, stringResource(R.string.silent_summary))
        return
    }
    val replies = rule.replies.filter { it.isNotBlank() }
    if (replies.size > 1 && rule.replyMode == ReplyMode.RANDOM) {
        DraftDetail(Icons.Outlined.Shuffle, stringResource(R.string.send_random))
    }
    replies.forEach { reply ->
        Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.secondaryContainer) {
            Text(
                formattedHighlighted(reply, ""),
                Modifier.padding(horizontal = Space.m, vertical = Space.s),
                style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Content),
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
    }
}

@Composable
private fun DraftDetail(icon: ImageVector, text: String, label: String? = null) {
    Row(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalAlignment = Alignment.Top) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(UiSize.iconS))
        Column(Modifier.weight(1f)) {
            label?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Content),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** The steps to set up an AI key, shown until one is in place. */
@Composable
private fun SetupSteps(vm: AppViewModel) {
    SectionCard(stringResource(R.string.draft_no_key_title)) {
        Text(stringResource(R.string.draft_no_key_intro), style = MaterialTheme.typography.bodyMedium)
        SetupStep(Icons.Outlined.Language, stringResource(R.string.draft_no_key_step1))
        SetupStep(Icons.Outlined.Key, stringResource(R.string.draft_no_key_step2))
        SetupStep(Icons.Outlined.Memory, stringResource(R.string.draft_no_key_step3))
        Button(onClick = { vm.openScreen(Page.AI) }, modifier = Modifier.fillMaxWidth().padding(top = Space.s)) {
            Text(stringResource(R.string.draft_no_key_open))
        }
    }
    Hint(stringResource(R.string.draft_no_key_note))
}

@Composable
private fun SetupStep(icon: ImageVector, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(Space.m), verticalAlignment = Alignment.Top) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(UiSize.iconM))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

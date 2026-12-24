// One rule the AI wrote, shown as a short chat with its details.
package com.wareply.app.ui.draft

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.automirrored.outlined.Reply
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import com.wareply.app.R
import com.wareply.app.rules.MatchType
import com.wareply.app.rules.ReplyMode
import com.wareply.app.rules.Rule
import com.wareply.app.rules.RuleTree
import com.wareply.app.rules.TextMatcher
import com.wareply.app.rules.TriggerKind
import com.wareply.app.ui.AppViewModel
import com.wareply.app.ui.components.CardSurface
import com.wareply.app.ui.components.delaySummary
import com.wareply.app.ui.components.formattedHighlighted
import com.wareply.app.ui.components.icon
import com.wareply.app.ui.components.label
import com.wareply.app.ui.components.moreSummary
import com.wareply.app.ui.components.rulePauseSummary
import com.wareply.app.ui.components.ruleTitle
import com.wareply.app.ui.components.ruleWhenSummary
import com.wareply.app.ui.components.whoSummary
import com.wareply.app.ui.theme.BubbleShape
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize

/** One drafted rule as it will behave: what the person sends, what goes back, then who, when and timing, and its follow-ups. */
@Composable
internal fun DraftCard(draft: List<Rule>, rule: Rule, depth: Int, vm: AppViewModel) {
    val title = ruleTitle(rule)
    Row(Modifier.fillMaxWidth().padding(start = Space.l * depth)) {
        if (depth > 0) {
            Icon(
                Icons.AutoMirrored.Outlined.Reply,
                contentDescription = stringResource(R.string.follow_up),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = Space.l, end = Space.xs).size(UiSize.iconM),
            )
        }
        CardSurface(Modifier.weight(1f)) {
            Column(Modifier.padding(Space.l), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        title,
                        Modifier.weight(1f).semantics { heading() },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    IconButton(onClick = { vm.removeDraftRule(rule.id) }) {
                        Icon(
                            Icons.Outlined.DeleteOutline,
                            contentDescription = stringResource(R.string.draft_remove_rule, title),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                // The conversation on its own darker panel, so it reads apart from the settings under it.
                Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLowest, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                        Incoming(rule)
                        Replies(rule)
                    }
                }
                HorizontalDivider(Modifier.padding(vertical = Space.xs), color = MaterialTheme.colorScheme.outlineVariant)
                DraftDetail(Icons.Outlined.Groups, whoSummary(rule))
                DraftDetail(Icons.Outlined.Schedule, ruleWhenSummary(rule))
                if (rule.delayMax > 0) DraftDetail(Icons.Outlined.HourglassEmpty, delaySummary(rule))
                if (rule.once || rule.pauseMinutes > 0 || rule.pauseUntil >= 0) DraftDetail(Icons.Outlined.Timer, rulePauseSummary(rule))
                if (rule.chance < Rule.MAX_CHANCE || rule.notify || rule.label.isNotBlank() || rule.apps.isNotEmpty()) {
                    DraftDetail(Icons.Outlined.Tune, moreSummary(rule))
                }
            }
        }
    }
    RuleTree.children(draft, rule.id).forEach { DraftCard(draft, it, depth = depth + 1, vm = vm) }
}

/** What the person sends, as an incoming bubble: the keywords or pattern, or which messages for the other triggers. */
@Composable
private fun Incoming(rule: Rule) {
    Row(Modifier.fillMaxWidth().padding(end = UiSize.bubbleInset)) {
        Surface(shape = BubbleShape.received, color = MaterialTheme.colorScheme.surfaceContainerHighest) {
            Box(Modifier.padding(horizontal = Space.m, vertical = Space.s)) {
                when {
                    rule.kind == TriggerKind.FIRST_MESSAGE -> BubbleText(stringResource(R.string.trigger_first))
                    rule.kind == TriggerKind.TEXT && rule.trigger.isNotBlank() -> TriggerLine(rule)
                    else -> BubbleText(stringResource(R.string.trigger_any))
                }
            }
        }
    }
}

/** Every reply as an outgoing chat bubble, so the user reads exactly what would be sent. */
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
    replies.forEach { reply -> OutgoingBubble(formattedHighlighted(reply, "")) }
}

/** How a drafted rule matches: the match type the AI chose, then each keyword as a pill, or the pattern as written. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TriggerLine(rule: Rule) {
    Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
        Row(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalAlignment = Alignment.CenterVertically) {
            Icon(rule.matchType.icon(), contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(UiSize.iconS))
            Text(stringResource(rule.matchType.label()), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.tertiary)
        }
        val words = if (rule.matchType == MatchType.REGEX) listOf(rule.trigger) else TextMatcher.keywords(rule.trigger)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.xs), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
            words.take(MAX_PILLS).forEach { word ->
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.tertiaryContainer) {
                    Text(
                        word,
                        Modifier.padding(horizontal = Space.m, vertical = Space.xs),
                        style = MaterialTheme.typography.labelLarge.copy(
                            textDirection = TextDirection.Content,
                            fontFamily = if (rule.matchType == MatchType.REGEX) FontFamily.Monospace else null,
                        ),
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (words.size > MAX_PILLS) {
                Text(
                    pluralStringResource(R.plurals.draft_more_keywords, words.size - MAX_PILLS, words.size - MAX_PILLS),
                    Modifier.padding(horizontal = Space.xs, vertical = Space.xs),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun DraftDetail(icon: ImageVector, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalAlignment = Alignment.Top) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(UiSize.iconS))
        Text(
            text,
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Content),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Keywords shown on a review card before the rest are counted. */
private const val MAX_PILLS = 12

/** The character count shows from this share of the limit, in percent. */
internal const val COUNT_FROM = 80

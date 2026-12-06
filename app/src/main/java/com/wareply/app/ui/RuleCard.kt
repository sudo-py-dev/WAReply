// A rule at a glance on the home list.
@file:OptIn(ExperimentalMaterial3Api::class)

package com.wareply.app.ui

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DragHandle
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wareply.app.R
import com.wareply.app.rules.Rule
import com.wareply.app.rules.RuleEngine
import com.wareply.app.rules.RuleSearch
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize

/** A rule at a glance, with its own switch and a menu to reorder, copy or delete it. */
@Composable
fun RuleCard(
    rule: Rule,
    index: Int,
    count: Int,
    canDuplicate: Boolean,
    vm: AppViewModel,
    modifier: Modifier = Modifier,
    query: String = "",
) {
    var menu by remember { mutableStateOf(false) }
    var drag by remember { mutableFloatStateOf(0f) }
    var rowHeight by remember { mutableFloatStateOf(0f) }
    val title = ruleTitle(rule)
    val on = stringResource(R.string.rule_on)
    val off = stringResource(R.string.rule_off)
    val firstReply = if (rule.silent) stringResource(R.string.silent_summary) else rule.replies.firstOrNull { it.isNotBlank() }.orEmpty()
    val hint = when {
        query.isBlank() -> null

        !RuleSearch.matches(rule, query) -> R.string.match_in_follow_up

        listOf(title, ReplyMarkup.parse(firstReply).text, rule.label).all { RuleSearch.highlights(it, query).isEmpty() } ->
            R.string.match_elsewhere

        else -> null
    }
    val switchLabel = stringResource(if (rule.enabled) R.string.rule_switch_turn_off else R.string.rule_switch_turn_on, title)
    val reorderLabel = stringResource(R.string.reorder_handle, title)
    val trigger = triggerInfo(rule)
    val badges = badgesOf(rule)
    val snoozed = RuleEngine.snoozed(rule, System.currentTimeMillis())
    // A tap opens the rule; a long press opens the actions menu, which hangs off the row.
    Box(modifier.fillMaxWidth().onSizeChanged { rowHeight = it.height.toFloat() }) {
        Surface(
            shape = MaterialTheme.shapes.small,
            color = Color.Transparent,
            modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).combinedClickable(
                onClick = { vm.edit(rule.id) },
                onLongClick = { menu = true },
                onLongClickLabel = stringResource(R.string.rule_actions, title),
            ),
        ) {
            Row(Modifier.padding(start = Space.l, end = Space.s, top = Space.m, bottom = Space.m), verticalAlignment = Alignment.CenterVertically) {
                if (count > 1) {
                    Text(
                        (index + 1).toString(),
                        Modifier.width(RULE_NUMBER_WIDTH).clearAndSetSemantics { },
                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                // A round leading mark with what the rule does, like a contact's picture in a chat list.
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.size(UiSize.touchTarget)) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(trigger.icon(), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(UiSize.iconL))
                    }
                }
                Spacer(Modifier.width(Space.m))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                    Text(highlighted(title, query), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    // Two lines only: a paused rule says so in place of its reply.
                    Text(
                        if (snoozed) {
                            stringResource(
                                R.string.paused_until,
                                android.text.format.DateUtils.formatDateTime(
                                    LocalContext.current, rule.snoozedUntil,
                                    android.text.format.DateUtils.FORMAT_SHOW_DATE or android.text.format.DateUtils.FORMAT_SHOW_TIME or
                                        android.text.format.DateUtils.FORMAT_ABBREV_ALL,
                                ),
                            ).let(::AnnotatedString)
                        } else {
                            formattedHighlighted(firstReply, query)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.xs), verticalAlignment = Alignment.CenterVertically) {
                        TriggerChipView(trigger)
                        badges.forEach { badge ->
                            Icon(
                                badge.icon(), contentDescription = stringResource(badge.label()),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(BADGE_SIZE),
                            )
                        }
                    }
                    hint?.let {
                        Text(
                            stringResource(it), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (rule.reviewWho) {
                        Text(
                            stringResource(R.string.review_who_row), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error,
                            maxLines = 2, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                ChatSwitch(
                    checked = rule.enabled,
                    onChange = { vm.setRuleEnabled(rule.id, it) },
                    modifier = Modifier.padding(start = Space.s).scale(RULE_SWITCH_SCALE).semantics {
                        contentDescription = switchLabel
                        stateDescription = if (rule.enabled) on else off
                    },
                )
                if (count > 1) {
                    val moveUp = stringResource(R.string.move_up)
                    val moveDown = stringResource(R.string.move_down)
                    Box(
                        Modifier.size(UiSize.touchTarget)
                            .pointerInput(rule.id, count) {
                                detectVerticalDragGestures(
                                    onDragEnd = { drag = 0f },
                                    onDragCancel = { drag = 0f },
                                ) { change, amount ->
                                    change.consume()
                                    drag += amount
                                    val rows = rowsDragged(drag, rowHeight)
                                    if (rows != 0) {
                                        vm.move(rule.id, rows)
                                        drag = dragRemainder(drag, rowHeight, rows)
                                    }
                                }
                            }
                            .semantics {
                                contentDescription = reorderLabel
                                customActions = listOf(
                                    CustomAccessibilityAction(moveUp) { if (index > 0) vm.move(rule.id, -1); true },
                                    CustomAccessibilityAction(moveDown) { if (index < count - 1) vm.move(rule.id, 1); true },
                                )
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Outlined.DragHandle, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        DropdownMenu(
            shape = MaterialTheme.shapes.small,
            expanded = menu, onDismissRequest = { menu = false },
        ) {
            if (index > 0) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.move_up)) },
                    leadingIcon = { Icon(Icons.Outlined.ArrowUpward, contentDescription = null) },
                    onClick = { menu = false; vm.move(rule.id, -1) },
                )
            }
            if (index < count - 1) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.move_down)) },
                    leadingIcon = { Icon(Icons.Outlined.ArrowDownward, contentDescription = null) },
                    onClick = { menu = false; vm.move(rule.id, 1) },
                )
            }
            if (canDuplicate && !rule.isFollowUp) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.duplicate)) },
                    leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null) },
                    onClick = { menu = false; vm.duplicate(rule.id) },
                )
            }
            if (RuleEngine.snoozed(rule, System.currentTimeMillis())) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.resume_rule)) },
                    leadingIcon = { Icon(Icons.Outlined.Schedule, contentDescription = null) },
                    onClick = { menu = false; vm.snooze(rule.id, 0) },
                )
            } else {
                listOf(R.string.pause_hour to 60L, R.string.pause_day to 24 * 60L, R.string.pause_week to 7 * 24 * 60L).forEach { (label, minutes) ->
                    DropdownMenuItem(
                        text = { Text(stringResource(label)) },
                        leadingIcon = { Icon(Icons.Outlined.Schedule, contentDescription = null) },
                        onClick = { menu = false; vm.snooze(rule.id, minutes * 60_000L) },
                    )
                }
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.delete_rule)) },
                leadingIcon = { Icon(Icons.Outlined.DeleteOutline, contentDescription = null) },
                onClick = { menu = false; vm.delete(rule.id) },
            )
        }
    }
}

/** The rule switch is drawn smaller than the master switch in the header; its touch area stays the same. */
private const val RULE_SWITCH_SCALE = 0.75f

internal val BADGE_SIZE = 16.dp
private val RULE_NUMBER_WIDTH = 24.dp

@Composable
internal fun TriggerChipView(info: TriggerInfo) {
    val text = when (info.chip) {
        TriggerChip.ANY -> stringResource(R.string.trigger_chip_any)

        TriggerChip.FIRST -> stringResource(R.string.trigger_chip_first)

        TriggerChip.PATTERN -> stringResource(R.string.trigger_chip_pattern)

        TriggerChip.KEYWORD ->
            if (info.more > 0) {
                stringResource(R.string.trigger_chip_keywords_more, info.keyword.orEmpty(), info.more)
            } else {
                stringResource(R.string.trigger_chip_keyword, info.keyword.orEmpty())
            }
    }
    Surface(shape = MaterialTheme.shapes.extraSmall, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Text(
            text, modifier = Modifier.padding(horizontal = Space.s, vertical = 2.dp),
            style = MaterialTheme.typography.labelSmall.copy(textDirection = TextDirection.Content),
            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

internal fun TriggerInfo.icon(): ImageVector = when (chip) {
    TriggerChip.ANY -> Icons.Outlined.Forum
    TriggerChip.FIRST -> Icons.Outlined.PersonAdd
    TriggerChip.KEYWORD -> Icons.Outlined.TextFields
    TriggerChip.PATTERN -> Icons.Outlined.Code
}

internal fun RuleBadge.icon(): ImageVector = when (this) {
    RuleBadge.SCHEDULE -> Icons.Outlined.Schedule
    RuleBadge.CHATS -> Icons.Outlined.Groups
    RuleBadge.DELAY -> Icons.Outlined.HourglassEmpty
    RuleBadge.ONLINE -> Icons.Outlined.Cloud
    RuleBadge.SILENT -> Icons.Outlined.NotificationsOff
}

internal fun RuleBadge.label(): Int = when (this) {
    RuleBadge.SCHEDULE -> R.string.badge_schedule
    RuleBadge.CHATS -> R.string.badge_chats
    RuleBadge.DELAY -> R.string.badge_delay
    RuleBadge.ONLINE -> R.string.badge_online
    RuleBadge.SILENT -> R.string.badge_silent
}

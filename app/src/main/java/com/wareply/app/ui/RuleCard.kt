// A rule at a glance on the home list.
@file:OptIn(ExperimentalMaterial3Api::class)

package com.wareply.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Autorenew
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FlashOn
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.wareply.app.R
import com.wareply.app.rules.Rule
import com.wareply.app.rules.RuleEngine
import com.wareply.app.rules.RuleSearch
import com.wareply.app.rules.RuleTemplate
import com.wareply.app.rules.RuleTemplates
import com.wareply.app.rules.SetupStep
import com.wareply.app.rules.SetupSteps
import com.wareply.app.rules.TriggerKind
import com.wareply.app.ui.theme.Accent
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
import com.wareply.app.ui.theme.accent
import com.wareply.app.ui.theme.brandGreen
import com.wareply.app.update.Updates
import java.time.LocalDate
import java.util.UUID

/** A rule at a glance, with its own switch and a menu to reorder, copy or delete it. */
@Composable
fun RuleCard(
    rule: Rule,
    index: Int,
    count: Int,
    followUps: Int,
    canDuplicate: Boolean,
    vm: AppViewModel,
    modifier: Modifier = Modifier,
    query: String = "",
) {
    var menu by remember { mutableStateOf(false) }
    val title = ruleTitle(rule)
    val on = stringResource(R.string.rule_on)
    val off = stringResource(R.string.rule_off)
    val firstReply = if (rule.silent) stringResource(R.string.silent_summary) else rule.replies.firstOrNull { it.isNotBlank() }.orEmpty()
    val hint = when {
        query.isBlank() -> null

        !RuleSearch.matches(rule, query) -> R.string.match_in_follow_up

        listOf(title, firstReply, rule.label).all { RuleSearch.highlights(it, query).isEmpty() } ->
            R.string.match_elsewhere

        else -> null
    }
    val (triggerIcon, triggerAccent) = when {
        rule.silent -> Icons.Outlined.Block to Accent.HIGHLIGHT
        rule.kind == TriggerKind.FIRST_MESSAGE -> Icons.Outlined.ChatBubbleOutline to Accent.HIGHLIGHT
        rule.kind == TriggerKind.TEXT -> Icons.Outlined.TextFields to Accent.ORGANIZE
        else -> Icons.Outlined.FlashOn to Accent.ACTION
    }
    val triggerColor = MaterialTheme.colorScheme.accent(triggerAccent).ink
    // Surface's own onClick clips the ripple to the card's rounded corners.
    Surface(
        onClick = { vm.edit(rule.id) },
        shape = MaterialTheme.shapes.small,
        color = Color.Transparent,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(start = Space.l, top = Space.m, bottom = Space.m), verticalAlignment = Alignment.CenterVertically) {
            // A round leading mark with the kind of trigger, like a contact's picture in a chat list.
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.size(UiSize.touchTarget)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(triggerIcon, contentDescription = null, tint = triggerColor, modifier = Modifier.size(UiSize.iconL))
                }
            }
            Spacer(Modifier.width(Space.m))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                Text(highlighted(title, query), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    highlighted(firstReply, query), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                    Icon(triggerIcon, contentDescription = null, tint = triggerColor, modifier = Modifier.size(UiSize.iconXs))
                    Text(
                        triggerSummary(rule),
                        style = MaterialTheme.typography.labelLarge,
                        color = triggerColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    // The user's own tag for grouping rules, such as "Work" or "Menu".
                    if (rule.label.isNotBlank()) {
                        Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.secondaryContainer) {
                            Text(
                                highlighted(rule.label, query),
                                Modifier.padding(horizontal = Space.s, vertical = Space.xxs),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                hint?.let {
                    Text(
                        stringResource(it), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                if (RuleEngine.snoozed(rule, System.currentTimeMillis())) {
                    Text(
                        stringResource(
                            R.string.paused_until,
                            android.text.format.DateUtils.formatDateTime(
                                LocalContext.current, rule.snoozedUntil,
                                android.text.format.DateUtils.FORMAT_SHOW_DATE or android.text.format.DateUtils.FORMAT_SHOW_TIME or
                                    android.text.format.DateUtils.FORMAT_ABBREV_ALL,
                            ),
                        ),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                conditionsSummary(rule)?.let {
                    Text(
                        it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                if (followUps > 0) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                        Icon(
                            Icons.Outlined.AccountTree, contentDescription = null, modifier = Modifier.size(UiSize.iconXs),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            pluralStringResource(R.plurals.follow_up_count, followUps, followUps),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
            ChatSwitch(
                checked = rule.enabled,
                onChange = { vm.setRuleEnabled(rule.id, it) },
                modifier = Modifier.padding(start = Space.s).semantics {
                    contentDescription = title
                    stateDescription = if (rule.enabled) on else off
                },
            )
            Box {
                IconButton(onClick = { menu = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.rule_actions, title))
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
    }
}

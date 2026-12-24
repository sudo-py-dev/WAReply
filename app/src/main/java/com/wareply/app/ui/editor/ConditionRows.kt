// The optional conditions under the two editor steps, one row for each page.
@file:OptIn(ExperimentalMaterial3Api::class)

package com.wareply.app.ui.editor

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.LastPage
import androidx.compose.material.icons.automirrored.outlined.ShortText
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Adjust
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FindInPage
import androidx.compose.material.icons.outlined.Functions
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.PauseCircle
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Spellcheck
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wareply.app.R
import com.wareply.app.rules.MatchResult
import com.wareply.app.rules.MatchType
import com.wareply.app.rules.Rule
import com.wareply.app.rules.RuleEngine
import com.wareply.app.rules.RuleProblem
import com.wareply.app.rules.TriggerKind
import com.wareply.app.ui.AppViewModel
import com.wareply.app.ui.Page
import com.wareply.app.ui.UiState
import com.wareply.app.ui.components.Chevron
import com.wareply.app.ui.components.RowGroup
import com.wareply.app.ui.components.delaySummary
import com.wareply.app.ui.components.moreSummary
import com.wareply.app.ui.components.pauseSummary
import com.wareply.app.ui.components.rulePauseSummary
import com.wareply.app.ui.components.ruleTitle
import com.wareply.app.ui.components.ruleWhenSummary
import com.wareply.app.ui.components.whoSummary
import com.wareply.app.ui.theme.Accent
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
import com.wareply.app.ui.theme.accent
import kotlin.math.roundToInt

/** The optional conditions and follow-ups as one list: icon, name, current value, chevron. */
@Composable
internal fun ConditionRows(rule: Rule, state: UiState, vm: AppViewModel) {
    val who = whoSummary(rule)
    val time = ruleWhenSummary(rule)
    val delay = delaySummary(rule)
    val pause = rulePauseSummary(rule)
    val limit = pauseSummary(rule.followUpMinutes)
    val more = moreSummary(rule)
    val followUps = state.followUps(rule.id).size
    val target = rule.goTo?.let { id -> state.settings.rules.firstOrNull { it.id == id } }
    val followUpValue = when {
        target != null -> stringResource(R.string.goto_value, ruleTitle(target))
        followUps == 0 -> stringResource(R.string.none)
        else -> pluralStringResource(R.plurals.follow_up_count, followUps, followUps)
    }
    if (rule.reviewWho) {
        Text(
            stringResource(R.string.review_who_editor),
            Modifier.padding(horizontal = Space.l).semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error,
        )
    }
    if (ListOverridesSenders.applies(rule)) {
        Text(
            stringResource(R.string.only_list_overrides),
            Modifier.padding(horizontal = Space.l).semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error,
        )
    }
    RowGroup(
        buildList<@Composable () -> Unit> {
            if (rule.isFollowUp) {
                add { EditorRow(Icons.Outlined.Timer, stringResource(R.string.time_limit), limit) { vm.open(Page.TIME_LIMIT) } }
            }
            add { EditorRow(Icons.Outlined.Group, stringResource(R.string.who), who) { vm.open(Page.WHO) } }
            add { EditorRow(Icons.Outlined.Schedule, stringResource(R.string.when_title), time) { vm.open(Page.WHEN) } }
            add { EditorRow(Icons.Outlined.HourglassEmpty, stringResource(R.string.delay), delay) { vm.open(Page.DELAY) } }
            add { EditorRow(Icons.Outlined.PauseCircle, stringResource(R.string.pause), pause) { vm.open(Page.PAUSE) } }
            if (state.depth < Rule.MAX_DEPTH) {
                add {
                    EditorRow(Icons.Outlined.AccountTree, stringResource(R.string.follow_ups), followUpValue) {
                        vm.open(Page.FOLLOW_UPS)
                    }
                }
            }
            add { EditorRow(Icons.Outlined.Tune, stringResource(R.string.more_options), more) { vm.open(Page.MORE) } }
        },
        dividerInset = EDITOR_ROW_TEXT_INSET,
    )
}

private val EDITOR_ROW_TEXT_INSET = Space.l + UiSize.iconL + Space.l

/** A compact one-line row: the value sits at the end so the whole rule reads at a glance. Every row's icon has the same colour. */
@Composable
private fun EditorRow(icon: ImageVector, title: String, value: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = UiSize.listRowMinHeight)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {}
            .padding(start = Space.l, end = Space.s, top = Space.m, bottom = Space.m),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.l),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.accent(Accent.ORGANIZE).ink)
        Text(title, style = MaterialTheme.typography.titleMedium)
        // One line, so a long value such as a schedule never makes its row taller than the rest; the page it opens shows it whole.
        Text(
            value, Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Chevron()
    }
}

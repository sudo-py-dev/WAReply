// The small chip on a rule card that says what triggers it.
@file:OptIn(ExperimentalMaterial3Api::class)

package com.wareply.app.ui.home

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import com.wareply.app.R
import com.wareply.app.ui.theme.Space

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
            text, modifier = Modifier.padding(horizontal = Space.s, vertical = Space.xxs),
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

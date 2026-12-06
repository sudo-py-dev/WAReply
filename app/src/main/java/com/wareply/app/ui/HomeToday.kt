// The "Today" card on Home: replies sent today and the last few things that happened, one tap from the full log.
package com.wareply.app.ui

import android.text.format.DateUtils
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.wareply.app.R
import com.wareply.app.rules.LogEntry
import com.wareply.app.rules.Outcome
import com.wareply.app.rules.ReplyLogStore
import com.wareply.app.stats.StatsStore
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** The Today card shows this many log entries. */
internal const val TODAY_ENTRIES = 3

/** Outcomes that mean a message got no reply and the user may want to look at why. */
internal fun needsAttention(outcome: Outcome): Boolean = when (outcome) {
    Outcome.NO_REPLY_BUTTON, Outcome.COOLDOWN, Outcome.RATE_LIMIT, Outcome.PARTIAL_REPLY -> true
    else -> false
}

/** The newest entries first, as the log keeps them. */
internal fun todayEntries(log: List<LogEntry>): List<LogEntry> = log.take(TODAY_ENTRIES)

@Composable
internal fun TodayCard(openLog: () -> Unit) {
    val context = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    var replied by remember { mutableIntStateOf(0) }
    var entries by remember { mutableStateOf(emptyList<LogEntry>()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { tick++ }
    LaunchedEffect(tick) {
        withContext(Dispatchers.IO) {
            val app = context.applicationContext
            replied = StatsStore(app).read().day(LocalDate.now()).replied
            entries = todayEntries(ReplyLogStore(app).read())
        }
    }
    val colors = MaterialTheme.colorScheme
    Surface(shape = MaterialTheme.shapes.extraLarge, color = colors.surfaceContainerHigh) {
        Column(
            Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = openLog).padding(Space.m),
            verticalArrangement = Arrangement.spacedBy(Space.xs),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Today, contentDescription = null, tint = colors.primary)
                Text(stringResource(R.string.today_title), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Text(stringResource(R.string.today_replied, replied), style = MaterialTheme.typography.labelLarge, color = colors.primary)
            }
            if (entries.isEmpty()) {
                Text(stringResource(R.string.today_empty), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
            entries.forEach { entry ->
                val attention = needsAttention(entry.outcome)
                val tint = if (attention) colors.error else colors.onSurfaceVariant
                Row(
                    Modifier.heightIn(min = UiSize.iconL),
                    horizontalArrangement = Arrangement.spacedBy(Space.s),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (attention) {
                        Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = tint, modifier = Modifier.size(UiSize.iconM))
                    }
                    Text(
                        entry.chat.ifBlank { stringResource(R.string.log_unknown_chat) },
                        style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Content),
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                    )
                    Text(
                        stringResource(entry.outcome.label()), style = MaterialTheme.typography.bodySmall, color = tint,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        DateUtils.getRelativeTimeSpanString(entry.at, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString(),
                        style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** Search and filter show from this many rules on. */
internal const val SEARCH_MIN_RULES = 6

internal fun showSearch(ruleCount: Int): Boolean = ruleCount >= SEARCH_MIN_RULES

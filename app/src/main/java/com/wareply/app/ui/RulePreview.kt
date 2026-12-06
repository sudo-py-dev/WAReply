// A live preview of the rule's row on Home, shown at the top of the editor.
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import com.wareply.app.R
import com.wareply.app.rules.Rule
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize

/** The row as Home will draw it, without the switch or the menu, so a change shows at once. */
@Composable
internal fun RulePreview(rule: Rule, modifier: Modifier = Modifier) {
    val trigger = triggerInfo(rule)
    val badges = badgesOf(rule)
    val reply = if (rule.silent) stringResource(R.string.silent_summary) else ReplyMarkup.parse(rule.replies.firstOrNull { it.isNotBlank() }.orEmpty()).text
    Column(modifier.fillMaxWidth().padding(horizontal = Space.l), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
        Text(stringResource(R.string.preview_title), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.padding(Space.m).clearAndSetSemantics { }, verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.size(UiSize.touchTarget)) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(trigger.icon(), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(UiSize.iconL))
                    }
                }
                Spacer(Modifier.width(Space.m))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                    Text(ruleTitle(rule), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        reply, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.xs), verticalAlignment = Alignment.CenterVertically) {
                        TriggerChipView(trigger)
                        badges.forEach { badge ->
                            Icon(
                                badge.icon(), contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(BADGE_SIZE),
                            )
                        }
                    }
                }
            }
        }
    }
}

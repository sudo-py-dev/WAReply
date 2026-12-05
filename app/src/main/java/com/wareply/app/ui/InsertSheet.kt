// The sheet that inserts a placeholder such as {name} into a reply, grouped by where the value comes from.
package com.wareply.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextDirection
import com.wareply.app.R
import com.wareply.app.rules.Rule
import com.wareply.app.rules.RuleEngine
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize

private class Placeholder(val token: String, val label: Int, val icon: ImageVector)

private class PlaceholderGroup(val title: Int, val items: List<Placeholder>)

// Same order as RuleEngine.PLACEHOLDERS; InsertSheetTest keeps the two in step.
private val GROUPS = listOf(
    PlaceholderGroup(
        R.string.insert_section_sender,
        listOf(
            Placeholder("{name}", R.string.ph_name, Icons.Outlined.Person),
            Placeholder("{first_name}", R.string.ph_first_name, Icons.Outlined.PersonOutline),
            Placeholder("{last_name}", R.string.ph_last_name, Icons.Outlined.Badge),
            Placeholder("{group}", R.string.ph_group, Icons.Outlined.Groups),
        ),
    ),
    PlaceholderGroup(
        R.string.insert_section_message,
        listOf(
            Placeholder("{message}", R.string.ph_message, Icons.Outlined.ChatBubbleOutline),
        ),
    ),
    PlaceholderGroup(
        R.string.insert_section_time,
        listOf(
            Placeholder("{greeting}", R.string.ph_greeting, Icons.Outlined.WbSunny),
            Placeholder("{time}", R.string.ph_time, Icons.Outlined.Schedule),
            Placeholder("{hour}", R.string.ph_hour, Icons.Outlined.AccessTime),
            Placeholder("{minute}", R.string.ph_minute, Icons.Outlined.Timer),
            Placeholder("{date}", R.string.ph_date, Icons.Outlined.Event),
            Placeholder("{day}", R.string.ph_day, Icons.Outlined.Today),
            Placeholder("{day_of_month}", R.string.ph_day_of_month, Icons.Outlined.CalendarMonth),
            Placeholder("{month}", R.string.ph_month, Icons.Outlined.DateRange),
            Placeholder("{year}", R.string.ph_year, Icons.Outlined.CalendarToday),
        ),
    ),
)

/** Every token the sheet offers, in order, for the test that keeps it in step with the engine. */
internal val insertSheetTokens: List<String> get() = GROUPS.flatMap { group -> group.items.map { it.token } }

/** [text] with [token] added after a space, or null when the reply would grow past its limit. */
internal fun insertToken(text: String, token: String): String? {
    val joined = if (text.isEmpty() || text.endsWith(' ') || text.endsWith('\n')) text + token else "$text $token"
    return joined.takeIf { it.length <= Rule.MAX_REPLY }
}

/** Placeholders grouped by source, each with an icon, its name and the token it inserts. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InsertSheet(captures: Boolean, onDismiss: () -> Unit, onInsert: (String) -> Unit) {
    val sheet = rememberBottomSheetState(initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))
    val groups =
        GROUPS.map { group -> stringResource(group.title) to group.items.map { Triple(it.token, stringResource(it.label), it.icon) } } +
            if (captures) {
                listOf(
                    stringResource(R.string.insert_section_captures) to RuleEngine.CAPTURE_PLACEHOLDERS.mapIndexed { index, token ->
                        Triple(token, stringResource(R.string.ph_capture, index + 1), Icons.Outlined.Tag)
                    },
                )
            } else {
                emptyList()
            }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet) {
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = Space.l)) {
            Text(
                stringResource(R.string.insert_title), Modifier.padding(horizontal = Space.xl, vertical = Space.s).semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
            )
            groups.forEachIndexed { index, (title, items) ->
                if (index > 0) {
                    HorizontalDivider(
                        Modifier.padding(horizontal = Space.l, vertical = Space.s),
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                }
                Text(
                    title, Modifier.padding(horizontal = Space.xl, vertical = Space.xs).semantics { heading() },
                    style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
                )
                items.forEach { (token, label, icon) -> InsertRow(icon, label, token) { onInsert(token) } }
            }
        }
    }
}

@Composable
private fun InsertRow(icon: ImageVector, label: String, token: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = UiSize.touchTarget).clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = Space.xl, vertical = Space.s),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.l),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(UiSize.iconL))
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        // The token is what lands in the reply, so show it as written; tokens are Latin, so always left to right.
        Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Text(
                token,
                Modifier.padding(horizontal = Space.s, vertical = Space.xxs),
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace, textDirection = TextDirection.Ltr),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

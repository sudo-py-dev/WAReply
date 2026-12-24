// The rule's less common options: answering only some messages, a priority alert, a label, and which chat apps.
package com.wareply.app.ui.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Casino
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.wareply.app.R
import com.wareply.app.rules.Rule
import com.wareply.app.ui.components.ChatSlider
import com.wareply.app.ui.components.ChatTextField
import com.wareply.app.ui.components.Hint
import com.wareply.app.ui.components.SectionCard
import com.wareply.app.ui.components.SwitchRow
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
import kotlin.math.roundToInt

@Composable
fun MoreOptionsScreen(rule: Rule, change: ((Rule) -> Rule) -> Unit, onDone: () -> Unit) {
    ConditionPage(stringResource(R.string.more_options), onDone) {
        SectionCard(stringResource(R.string.more_conditions)) {
            val sometimes = rule.chance < Rule.MAX_CHANCE
            SwitchRow(
                Icons.Outlined.Casino,
                stringResource(R.string.chance_title),
                if (sometimes) stringResource(R.string.chance_value, rule.chance) else null,
                sometimes,
                horizontalPadding = 0.dp,
            ) { on -> change { it.copy(chance = if (on) 50 else Rule.MAX_CHANCE) } }
            if (sometimes) {
                val label = stringResource(R.string.chance_value, rule.chance)
                val slider = rememberSliderState(rule.chance.toFloat(), steps = 18, trackRange = 5f..95f)
                LaunchedEffect(rule.chance) { slider.value = rule.chance.toFloat() }
                ChatSlider(
                    state = slider,
                    onValueChange = { value ->
                        slider.value = value
                        change { it.copy(chance = value.roundToInt()) }
                    },
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
                )
            }
            Hint(stringResource(R.string.chance_help))
            SwitchRow(
                Icons.Outlined.NotificationsActive,
                stringResource(R.string.alert_title),
                stringResource(R.string.alert_info),
                rule.notify,
                horizontalPadding = 0.dp,
            ) { on -> change { it.copy(notify = on) } }
        }
        SectionCard(stringResource(R.string.apps_title)) {
            listOf(
                "WHATSAPP" to R.string.chat_apps_whatsapp,
                "BUSINESS" to R.string.chat_apps_business,
                "CLONE" to R.string.chat_apps_clones,
            ).forEach { (kind, name) ->
                val on = kind in rule.apps
                Row(
                    Modifier.fillMaxWidth().heightIn(min = UiSize.touchTarget)
                        .toggleable(value = on, role = Role.Checkbox) { change { it.copy(apps = if (on) it.apps - kind else it.apps + kind) } },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Space.m),
                ) {
                    Checkbox(checked = on, onCheckedChange = null)
                    Text(stringResource(name), style = MaterialTheme.typography.bodyLarge)
                }
            }
            Hint(stringResource(R.string.apps_info))
        }
        SectionCard(stringResource(R.string.label_title)) {
            ChatTextField(
                value = rule.label,
                onValueChange = { text -> if (text.length <= Rule.MAX_LABEL) change { it.copy(label = text) } },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text(stringResource(R.string.label_title)) },
            )
            Hint(stringResource(R.string.label_hint))
        }
    }
}

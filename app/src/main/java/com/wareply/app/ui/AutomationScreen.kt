// Settings for sending commands to WAReply and receiving reply events.
package com.wareply.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextDirection
import com.wareply.app.AppPrefs
import com.wareply.app.R
import com.wareply.app.automation.Automation
import com.wareply.app.automation.EventTarget
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize

@Composable
fun AutomationScreen(vm: AppViewModel) {
    val context = LocalContext.current
    val prefs = remember { AppPrefs(context.applicationContext) }
    var on by remember { mutableStateOf(prefs.automationOn) }
    var events by remember { mutableStateOf(prefs.automationEvents) }
    SubPage(stringResource(R.string.automation_title), vm::back, spacing = Space.m) {
        CardSurface {
            SwitchRow(
                Icons.Outlined.Link,
                stringResource(R.string.automation_switch),
                stringResource(R.string.automation_switch_info),
                on,
            ) {
                on = it
                prefs.automationOn = it
            }
        }

        SectionCard(stringResource(R.string.automation_events_title)) {
            Hint(stringResource(R.string.automation_events_info))
            Segmented(
                listOf(
                    EventTarget.OFF to stringResource(R.string.automation_events_off),
                    EventTarget.TASKER to "Tasker",
                    EventTarget.MACRODROID to "MacroDroid",
                ),
                events,
            ) { target ->
                events = target
                prefs.automationEvents = target
            }
        }

        AutomationSetup(prefs)
    }
}

@Composable
private fun AutomationSetup(prefs: AppPrefs) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val expandState = stringResource(if (expanded) R.string.section_expanded else R.string.section_collapsed)
    CardSurface {
        Column {
            SettingRow(
                Icons.Outlined.Build,
                stringResource(R.string.automation_setup),
                onClick = { expanded = !expanded },
                stateDescription = expandState,
            ) { DisclosureIcon(expanded) }
            if (expanded) {
                HorizontalDivider()
                Column(
                    Modifier.fillMaxWidth().padding(Space.m),
                    verticalArrangement = Arrangement.spacedBy(Space.s),
                ) {
                    AutomationCommands(prefs)
                    HorizontalDivider(Modifier.padding(vertical = Space.s))
                    Text(
                        stringResource(R.string.automation_events_title),
                        Modifier.semantics { heading() },
                        style = MaterialTheme.typography.titleMedium,
                    )
                    TechnicalText(Automation.EVENT_REPLIED)
                    Hint(
                        stringResource(
                            R.string.automation_event_extras,
                            ltr(Automation.EXTRA_RULE),
                            ltr(Automation.EXTRA_GROUP),
                            ltr(Automation.EXTRA_TIME),
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun AutomationCommands(prefs: AppPrefs) {
    var token by remember { mutableStateOf(prefs.automationToken) }
    var replacing by rememberSaveable { mutableStateOf(false) }
    Text(
        stringResource(R.string.automation_token),
        Modifier.semantics { heading() },
        style = MaterialTheme.typography.titleMedium,
    )
    TechnicalText(token)
    TextButton(
        contentPadding = UiSize.buttonPadding,
        onClick = { replacing = true },
    ) { Text(stringResource(R.string.automation_new_token)) }

    Hint(stringResource(R.string.automation_howto, ltr(Automation.EXTRA_TOKEN)))
    TechnicalText(
        listOf(Automation.ACTION_ENABLE, Automation.ACTION_DISABLE, Automation.ACTION_TOGGLE).joinToString("\n"),
    )

    if (replacing) {
        AlertDialog(
            shape = MaterialTheme.shapes.medium,
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            onDismissRequest = { replacing = false },
            title = { Text(stringResource(R.string.automation_new_token)) },
            text = { Text(stringResource(R.string.automation_replace_info)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        token = prefs.newToken()
                        replacing = false
                    },
                ) { Text(stringResource(R.string.automation_new_token)) }
            },
            dismissButton = {
                TextButton(onClick = { replacing = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

@Composable
private fun TechnicalText(text: String) {
    SelectionContainer {
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = FontFamily.Monospace,
                textDirection = TextDirection.Ltr,
            ),
        )
    }
}

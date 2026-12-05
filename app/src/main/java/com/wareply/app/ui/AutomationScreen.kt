// Settings page for automation apps: the on/off switch, the secret code and how to use it.
package com.wareply.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.wareply.app.AppPrefs
import com.wareply.app.R
import com.wareply.app.automation.EventTarget
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AutomationScreen(vm: AppViewModel) {
    val prefs = AppPrefs(LocalContext.current)
    var on by remember { mutableStateOf(prefs.automationOn) }
    var token by remember { mutableStateOf(prefs.automationToken) }
    var events by remember { mutableStateOf(prefs.automationEvents) }
    SubPage(stringResource(R.string.automation_title), vm::back) {
        SwitchRow(
            Icons.Outlined.Link,
            stringResource(R.string.automation_switch),
            stringResource(R.string.automation_switch_info),
            on,
        ) {
            on = it
            prefs.automationOn = it
        }
        SettingRow(Icons.Outlined.Lock, stringResource(R.string.automation_token), token)
        OutlinedButton(
            contentPadding = UiSize.buttonPadding,
            onClick = { token = prefs.newToken() },
        ) { Text(stringResource(R.string.automation_new_token)) }
        Hint(stringResource(R.string.automation_howto), Modifier.padding(top = Space.s))
        SectionHeader(stringResource(R.string.automation_events_title))
        Hint(stringResource(R.string.automation_events_info))
        FlowRow(Modifier.fillMaxWidth().padding(horizontal = Space.l), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            EventTarget.entries.forEach { choice ->
                FilterChip(
                    selected = events == choice,
                    onClick = { events = choice; prefs.automationEvents = choice },
                    label = {
                        Text(
                            when (choice) {
                                EventTarget.OFF -> stringResource(R.string.automation_events_off)
                                EventTarget.TASKER -> "Tasker"
                                EventTarget.MACRODROID -> "MacroDroid"
                            },
                        )
                    },
                )
            }
        }
    }
}

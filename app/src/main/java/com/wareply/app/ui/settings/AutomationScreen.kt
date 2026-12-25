// Automation apps: a short overview that opens two pages, one to control WAReply and one to hear about replies.
package com.wareply.app.ui.settings

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import com.wareply.app.R
import com.wareply.app.automation.Automation
import com.wareply.app.automation.AutomationPrefs
import com.wareply.app.automation.EventTarget
import com.wareply.app.ui.AppViewModel
import com.wareply.app.ui.Page
import com.wareply.app.ui.components.CardSurface
import com.wareply.app.ui.components.ChatDialog
import com.wareply.app.ui.components.Hint
import com.wareply.app.ui.components.RowGroup
import com.wareply.app.ui.components.SectionCard
import com.wareply.app.ui.components.Segmented
import com.wareply.app.ui.components.SettingRow
import com.wareply.app.ui.components.SubPage
import com.wareply.app.ui.components.SwitchRow
import com.wareply.app.ui.components.ltr
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize

@Composable
fun AutomationScreen(vm: AppViewModel) {
    val context = LocalContext.current
    val prefs = remember { AutomationPrefs(context.applicationContext) }
    var on by remember { mutableStateOf(prefs.automationOn) }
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
        SectionCard(stringResource(R.string.automation_need_title)) { Hint(stringResource(R.string.automation_need_info)) }
        RowGroup(
            listOf(
                {
                    SettingRow(
                        Icons.Outlined.Tune, stringResource(R.string.automation_control_title),
                        stringResource(R.string.automation_control_sub),
                        onClick = { vm.openScreen(Page.AUTOMATION_CONTROL) },
                    )
                },
                {
                    SettingRow(
                        Icons.Outlined.Notifications, stringResource(R.string.automation_events_page),
                        stringResource(R.string.automation_events_sub),
                        onClick = { vm.openScreen(Page.AUTOMATION_EVENTS) },
                    )
                },
            ),
        )
    }
}

/** Which app the steps are written for. */
private enum class Guide { TASKER, MACRODROID }

@Composable
fun AutomationControlScreen(vm: AppViewModel) {
    val context = LocalContext.current
    val prefs = remember { AutomationPrefs(context.applicationContext) }
    var token by remember { mutableStateOf(prefs.automationToken) }
    var replacing by rememberSaveable { mutableStateOf(false) }
    var guide by rememberSaveable { mutableStateOf(Guide.TASKER) }
    SubPage(stringResource(R.string.automation_control_title), vm::back, spacing = Space.m) {
        SectionCard(stringResource(R.string.automation_can_do)) {
            CopyRow(Automation.ACTION_ENABLE, stringResource(R.string.automation_cmd_enable))
            CopyRow(Automation.ACTION_DISABLE, stringResource(R.string.automation_cmd_disable))
            CopyRow(Automation.ACTION_TOGGLE, stringResource(R.string.automation_cmd_toggle))
        }
        SectionCard(stringResource(R.string.automation_token)) {
            CopyRow(token, stringResource(R.string.automation_token_hint), secret = true)
            TextButton(contentPadding = UiSize.buttonPadding, onClick = { replacing = true }) {
                Text(stringResource(R.string.automation_new_token))
            }
        }
        SectionCard(stringResource(R.string.automation_steps_title)) {
            Segmented(listOf(Guide.TASKER to "Tasker", Guide.MACRODROID to "MacroDroid"), guide) { guide = it }
            val first = if (guide == Guide.TASKER) R.string.automation_step_tasker_send else R.string.automation_step_macro_send
            Steps(
                listOf(
                    stringResource(first),
                    stringResource(R.string.automation_step_action),
                    if (guide == Guide.TASKER) {
                        stringResource(R.string.automation_step_extra_tasker)
                    } else {
                        stringResource(R.string.automation_step_extra_macro, ltr(Automation.EXTRA_TOKEN))
                    },
                    stringResource(R.string.automation_step_target, ltr(context.packageName)),
                ),
            )
            if (guide == Guide.TASKER) CopyRow("${Automation.EXTRA_TOKEN}:$token", stringResource(R.string.automation_copy_extra), secret = true)
            Hint(stringResource(R.string.automation_menus_note))
        }
    }
    if (replacing) {
        ChatDialog(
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
            dismissButton = { TextButton(onClick = { replacing = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
fun AutomationEventsScreen(vm: AppViewModel) {
    val context = LocalContext.current
    val prefs = remember { AutomationPrefs(context.applicationContext) }
    var events by remember { mutableStateOf(prefs.automationEvents) }
    var guide by rememberSaveable { mutableStateOf(Guide.TASKER) }
    SubPage(stringResource(R.string.automation_events_page), vm::back, spacing = Space.m) {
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
        SectionCard(stringResource(R.string.automation_sent_title)) {
            CopyRow(Automation.EVENT_REPLIED, stringResource(R.string.automation_sent_action))
            CopyRow(Automation.EXTRA_RULE, stringResource(R.string.automation_extra_rule))
            CopyRow(Automation.EXTRA_GROUP, stringResource(R.string.automation_extra_group))
            CopyRow(Automation.EXTRA_TIME, stringResource(R.string.automation_extra_time))
            Hint(stringResource(R.string.automation_events_private))
        }
        SectionCard(stringResource(R.string.automation_steps_title)) {
            Segmented(listOf(Guide.TASKER to "Tasker", Guide.MACRODROID to "MacroDroid"), guide) { guide = it }
            Steps(
                listOf(
                    stringResource(if (guide == Guide.TASKER) R.string.automation_step_tasker_event else R.string.automation_step_macro_event),
                    stringResource(R.string.automation_step_event_action),
                    stringResource(R.string.automation_step_event_extras),
                ),
            )
            Hint(stringResource(R.string.automation_menus_note))
        }
    }
}

/** Numbered steps, each a short sentence. */
@Composable
private fun Steps(steps: List<String>) {
    Column(verticalArrangement = Arrangement.spacedBy(Space.s)) {
        steps.forEachIndexed { index, text ->
            Row(horizontalArrangement = Arrangement.spacedBy(Space.m), verticalAlignment = Alignment.Top) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(UiSize.iconL)) {
                    Text(
                        "${index + 1}",
                        Modifier.padding(top = Space.xs),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                Text(text, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/** A value shown as written, with a button that copies it, and a plain line saying what it is. */
@Composable
private fun CopyRow(value: String, description: String, secret: Boolean = false) {
    val context = LocalContext.current
    var copied by remember(value) { mutableStateOf(false) }
    val label = stringResource(R.string.automation_copy)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
            Text(
                value,
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace, textDirection = TextDirection.Ltr),
                color = MaterialTheme.colorScheme.primary,
            )
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(
            onClick = { copied = copyText(context, label, value, secret) },
            modifier = Modifier.semantics { contentDescription = "$label: $description" },
        ) { Icon(if (copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy, contentDescription = null) }
    }
}

/** Puts [text] on the clipboard. A [secret] is marked sensitive so Android hides it in the paste preview. True when it was copied. */
private fun copyText(context: Context, label: String, text: String, secret: Boolean): Boolean {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return false
    val clip = ClipData.newPlainText(label, text)
    if (secret && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        clip.description.extras = PersistableBundle().apply { putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true) }
    }
    return try {
        clipboard.setPrimaryClip(clip)
        true
    } catch (_: SecurityException) {
        false
    }
}

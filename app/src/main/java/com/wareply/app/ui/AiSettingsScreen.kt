// Settings page for AI replies: the user's own key, model and address. Github build only.
package com.wareply.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.vector.ImageVector
import com.wareply.app.web.AiProvider
import com.wareply.app.web.SafeWorker
import com.wareply.app.web.WebClient
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.maxLengthReject
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material3.Text
import com.wareply.app.AppPrefs
import com.wareply.app.R
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
import com.wareply.app.web.AiReply
import com.wareply.app.web.WebReply

private sealed interface AiTest {
    data object Idle : AiTest
    data object Running : AiTest
    data class Done(val problem: AiReply.Problem?) : AiTest
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiSettingsScreen(vm: AppViewModel) {
    val prefs = AppPrefs(LocalContext.current)
    var key by remember { mutableStateOf(prefs.aiKey) }
    val keyState = rememberTextFieldState(key)
    var model by remember { mutableStateOf(prefs.aiModel) }
    var endpoint by remember { mutableStateOf(prefs.aiEndpoint) }
    var provider by remember { mutableStateOf(AiProvider.detect(prefs.aiEndpoint)) }
    var showKey by remember { mutableStateOf(false) }
    var info by remember { mutableStateOf<InfoTopic?>(null) }
    var test by remember { mutableStateOf<AiTest>(AiTest.Idle) }
    val worker = remember { SafeWorker() }
    LaunchedEffect(keyState) {
        snapshotFlow { keyState.text.toString() }.collect { text ->
            if (text != key) {
                key = text
                prefs.aiKey = text
                test = AiTest.Idle
            }
        }
    }
    SubPage(stringResource(R.string.ai_title), vm::back) {
        SectionCard(stringResource(R.string.ai_how_title)) {
            InfoRow(Icons.Outlined.Hub, stringResource(R.string.ai_how_provider))
            InfoRow(Icons.Outlined.Key, stringResource(R.string.ai_how_key))
            InfoRow(Icons.Outlined.EditNote, stringResource(R.string.ai_how_rule))
            InfoRow(Icons.Outlined.Lock, stringResource(R.string.ai_privacy))
        }
        SectionHeader(stringResource(R.string.ai_provider))
        FlowRow(
            Modifier.fillMaxWidth().padding(horizontal = Space.l),
            horizontalArrangement = Arrangement.spacedBy(Space.s),
        ) {
            AiProvider.choices.forEach { choice ->
                FilterChip(
                    selected = provider == choice,
                    onClick = {
                        provider = choice
                        test = AiTest.Idle
                        if (choice != AiProvider.CUSTOM) {
                            endpoint = choice.endpoint
                            prefs.aiEndpoint = choice.endpoint
                            // A key is kept only for the host it was entered for.
                            key = prefs.aiKey.also { keyState.setTextAndPlaceCursorAtEnd(it) }
                            if (choice.model.isNotEmpty()) {
                                model = choice.model
                                prefs.aiModel = choice.model
                            }
                        }
                    },
                    label = { Text(choice.title.ifEmpty { stringResource(R.string.ai_custom) }) },
                )
            }
        }
        OutlinedSecureTextField(
            state = keyState,
            modifier = Modifier.fillMaxWidth().padding(top = Space.s),
            label = { Text(stringResource(R.string.ai_key)) },
            leadingIcon = { Icon(Icons.Outlined.Key, contentDescription = null) },
            trailingIcon = {
                Row {
                    InfoButton { info = InfoTopic.AI_KEY }
                    IconButton(onClick = { showKey = !showKey }) {
                        Icon(
                            if (showKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = stringResource(if (showKey) R.string.ai_hide_key else R.string.ai_show_key),
                        )
                    }
                }
            },
            inputTransformation = InputTransformation.maxLengthReject(AiReply.MAX_KEY),
            textObfuscationMode = if (showKey) TextObfuscationMode.Visible else TextObfuscationMode.RevealLastTyped,
            supportingText = { Text(stringResource(R.string.ai_key_hint)) },
        )
        OutlinedTextField(
            value = model,
            onValueChange = { if (it.length <= AiReply.MAX_MODEL) { model = it; prefs.aiModel = it; test = AiTest.Idle } },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.ai_model)) },
            leadingIcon = { Icon(Icons.Outlined.Memory, contentDescription = null) },
            trailingIcon = { InfoButton { info = InfoTopic.AI_MODEL } },
            singleLine = true,
            supportingText = { Text(stringResource(R.string.ai_model_hint)) },
        )
        if (provider == AiProvider.CUSTOM) {
            val bad = !WebReply.validUrl(endpoint)
            OutlinedTextField(
                value = endpoint,
                onValueChange = {
                    if (it.length <= WebReply.MAX_URL) {
                        endpoint = it
                        test = AiTest.Idle
                        if (WebReply.validUrl(it)) { prefs.aiEndpoint = it; key = prefs.aiKey.also { keyState.setTextAndPlaceCursorAtEnd(it) } }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.ai_endpoint)) },
                leadingIcon = { Icon(Icons.Outlined.Link, contentDescription = null) },
                placeholder = { Text("https://") },
                singleLine = true,
                isError = bad,
                supportingText = { Text(stringResource(if (bad) R.string.web_reply_bad else R.string.ai_endpoint_hint)) },
            )
        }
        val canTest = key.isNotBlank() && model.isNotBlank() && WebReply.validUrl(endpoint) && test != AiTest.Running
        FilledTonalButton(
            onClick = {
                test = AiTest.Running
                val address = endpoint
                val secret = key
                val body = AiReply.requestBody(model, "Answer with the word OK.", "ping", address)
                worker.run(AiTest.Done(AiReply.Problem.OFFLINE), { AiTest.Done(AiReply.problem(WebClient.probe(address, secret, body))) }) { test = it }
            },
            enabled = canTest,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Outlined.Bolt, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
            Spacer(Modifier.width(ButtonDefaults.IconSpacing))
            Text(stringResource(R.string.ai_test))
        }
        when (val result = test) {
            AiTest.Idle -> Unit
            AiTest.Running -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                CircularProgressIndicator(Modifier.size(UiSize.iconM), strokeWidth = UiSize.progressStroke)
                Text(stringResource(R.string.ai_testing), style = MaterialTheme.typography.bodyMedium)
            }
            is AiTest.Done -> {
                val ok = result.problem == null
                Row(
                    Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Space.s),
                ) {
                    Icon(
                        if (ok) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
                        contentDescription = null,
                        tint = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    )
                    Text(stringResource(problemText(result.problem)), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        var logUrl by remember { mutableStateOf(prefs.logUrl) }
        SectionHeader(stringResource(R.string.log_webhook_title))
        Hint(stringResource(R.string.log_webhook_info))
        val badLog = logUrl.isNotBlank() && !WebReply.validUrl(logUrl)
        OutlinedTextField(
            value = logUrl,
            onValueChange = { text ->
                if (text.length <= WebReply.MAX_URL) {
                    logUrl = text
                    // Save only a usable address, or clear it, so a half-typed one is never used.
                    if (text.isBlank() || WebReply.validUrl(text)) prefs.logUrl = text
                }
            },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.log_webhook_label)) },
            placeholder = { Text("https://") },
            singleLine = true,
            isError = badLog,
            supportingText = if (badLog) { { Text(stringResource(R.string.web_reply_bad)) } } else null,
        )
    }
    info?.let { InfoTopicSheet(it, onDismiss = { info = null }, provider = provider) }
}

@Composable
private fun InfoRow(icon: ImageVector, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(Space.m), verticalAlignment = Alignment.Top) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(UiSize.iconM))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun problemText(problem: AiReply.Problem?): Int = when (problem) {
    null -> R.string.ai_test_ok
    AiReply.Problem.KEY -> R.string.ai_test_key
    AiReply.Problem.MODEL_OR_ADDRESS -> R.string.ai_test_model
    AiReply.Problem.LIMIT -> R.string.ai_test_limit
    AiReply.Problem.SERVER -> R.string.ai_test_server
    AiReply.Problem.OFFLINE -> R.string.ai_test_offline
    AiReply.Problem.ANSWER -> R.string.ai_test_answer
}

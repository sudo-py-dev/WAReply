// Settings page for AI replies: the user's own key, model and address. Github build only.
package com.wareply.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.maxLengthReject
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Edit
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
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SecureTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import com.wareply.app.R
import com.wareply.app.rules.Rule
import com.wareply.app.service.ReplyPrefs
import com.wareply.app.ui.AppViewModel
import com.wareply.app.ui.components.ChatTextField
import com.wareply.app.ui.components.ConnectionTest
import com.wareply.app.ui.components.Hint
import com.wareply.app.ui.components.InfoButton
import com.wareply.app.ui.components.InfoRow
import com.wareply.app.ui.components.InfoTopic
import com.wareply.app.ui.components.InfoTopicSheet
import com.wareply.app.ui.components.SectionCard
import com.wareply.app.ui.components.SectionHeader
import com.wareply.app.ui.components.SubPage
import com.wareply.app.ui.components.TestButton
import com.wareply.app.ui.components.TestFinding
import com.wareply.app.ui.components.TestStatus
import com.wareply.app.ui.components.chatFieldColors
import com.wareply.app.ui.components.chatFieldShape
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
import com.wareply.app.web.AiModels
import com.wareply.app.web.AiPrefs
import com.wareply.app.web.AiProvider
import com.wareply.app.web.AiReply
import com.wareply.app.web.SafeWorker
import com.wareply.app.web.WebClient
import com.wareply.app.web.WebReply
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** What the model lookup is doing: nothing to ask yet, asking, or an answer (empty names mean it could not list them). */
internal sealed interface ModelLookup {
    data object Idle : ModelLookup
    data object Running : ModelLookup
    data class Done(val models: List<String>) : ModelLookup
}

@Composable
fun AiSettingsScreen(vm: AppViewModel) {
    val prefs = AiPrefs(LocalContext.current)
    val replyPrefs = ReplyPrefs(LocalContext.current)
    var key by remember { mutableStateOf(prefs.aiKey) }
    val keyState = rememberTextFieldState(key)
    var model by remember { mutableStateOf(prefs.aiModel) }
    var endpoint by remember { mutableStateOf(prefs.aiEndpoint) }
    var provider by remember { mutableStateOf(AiProvider.detect(prefs.aiEndpoint)) }
    var showKey by remember { mutableStateOf(false) }
    var logUrl by remember { mutableStateOf(replyPrefs.logUrl) }
    var hasSavedEdit by remember { mutableStateOf(false) }
    var keySaved by remember { mutableStateOf(true) }
    val badEndpoint = provider == AiProvider.CUSTOM && !WebReply.validUrl(endpoint)
    val badLog = logUrl.isNotBlank() && !WebReply.validUrl(logUrl)
    // The key field reaches preferences through snapshotFlow, so it can be one edit ahead.
    val showSaved = hasSavedEdit && keySaved && keyState.text.toString() == key && !badEndpoint && !badLog
    var info by remember { mutableStateOf<InfoTopic?>(null) }
    var test by remember { mutableStateOf<ConnectionTest<AiReply.Problem?>>(ConnectionTest.Idle) }
    val worker = remember { SafeWorker() }
    var lookup by remember { mutableStateOf<ModelLookup>(ModelLookup.Idle) }
    // Once a key and address are in place, ask the provider which models the key can use. A
    // remembered list shows at once and a fresh one is used without asking again; a new key or
    // address cancels the lookup before it.
    LaunchedEffect(key, endpoint) {
        if (!AiReply.validKey(key) || AiProvider.modelsUrl(endpoint) == null) {
            lookup = ModelLookup.Idle
            return@LaunchedEffect
        }
        val cache = prefs.aiModelsCache
        val cached = cache.models(endpoint, key)
        if (cached != null) {
            lookup = ModelLookup.Done(cached.models)
            // A blank model takes the first suggestion, so the page works right after the key is added.
            if (model.isBlank() && cached.models.isNotEmpty()) {
                model = cached.models.first()
                prefs.aiModel = model
            }
            if (cache.isFresh(cached)) return@LaunchedEffect
        } else {
            lookup = ModelLookup.Running
            // The short wait lets typing or pasting finish first.
            delay(LOOKUP_DELAY_MS)
        }
        val listing = withContext(Dispatchers.IO) { AiModels.list(endpoint, key) }
        if (listing.models.isNotEmpty()) cache.remember(endpoint, key, listing.models)
        // A failed lookup keeps the remembered list instead of dropping it.
        val models = listing.models.ifEmpty { cached?.models.orEmpty() }
        lookup = ModelLookup.Done(models)
        if (model.isBlank() && models.isNotEmpty()) {
            model = models.first()
            prefs.aiModel = model
        }
    }
    LaunchedEffect(keyState) {
        snapshotFlow { keyState.text.toString() }.collect { text ->
            if (text != key) {
                key = text
                keySaved = prefs.saveAiKey(text)
                if (keySaved) hasSavedEdit = true
                test = ConnectionTest.Idle
            }
        }
    }
    SubPage(
        stringResource(R.string.ai_title),
        vm::back,
        actions = {
            if (showSaved) {
                Row(
                    Modifier.padding(end = Space.m).semantics { liveRegion = LiveRegionMode.Polite },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Space.xs),
                ) {
                    Icon(
                        Icons.Outlined.Check,
                        contentDescription = null,
                        modifier = Modifier.size(UiSize.iconS),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(stringResource(R.string.ai_settings_saved), style = MaterialTheme.typography.labelMedium)
                }
            }
        },
    ) {
        SectionCard(stringResource(R.string.ai_how_title)) {
            InfoRow(Icons.Outlined.Hub, stringResource(R.string.ai_how_provider))
            InfoRow(Icons.Outlined.Key, stringResource(R.string.ai_how_key))
            InfoRow(Icons.Outlined.EditNote, stringResource(R.string.ai_how_rule))
            InfoRow(Icons.Outlined.Lock, stringResource(R.string.ai_privacy))
        }
        ProviderPicker(provider) { choice ->
            provider = choice
            test = ConnectionTest.Idle
            if (choice == AiProvider.CUSTOM) {
                // Other opens the address field; it does not save a provider by itself.
                hasSavedEdit = false
            } else {
                endpoint = choice.endpoint
                prefs.aiEndpoint = choice.endpoint
                // A key is kept only for the host it was entered for.
                key = prefs.aiKey.also { keyState.setTextAndPlaceCursorAtEnd(it) }
                keySaved = true
                hasSavedEdit = true
                if (choice.model.isNotEmpty()) {
                    model = choice.model
                    prefs.aiModel = choice.model
                }
            }
        }
        SecureTextField(
            state = keyState,
            shape = chatFieldShape,
            colors = chatFieldColors(),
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
            textObfuscationMode = if (showKey) TextObfuscationMode.Visible else TextObfuscationMode.Hidden,
            supportingText = { Text(stringResource(R.string.ai_key_hint)) },
        )
        val saveModel: (String) -> Unit = {
            if (it.length <= AiReply.MAX_MODEL) {
                model = it
                prefs.aiModel = it
                hasSavedEdit = true
                test = ConnectionTest.Idle
            }
        }
        ModelField(
            model = model,
            lookup = lookup,
            onType = saveModel,
            onPick = saveModel,
            onInfo = { info = InfoTopic.AI_MODEL },
        )
        if (provider == AiProvider.CUSTOM) {
            ChatTextField(
                value = endpoint,
                onValueChange = {
                    if (it.length <= Rule.MAX_URL) {
                        endpoint = it
                        test = ConnectionTest.Idle
                        if (WebReply.validUrl(it)) {
                            prefs.aiEndpoint = it
                            key = prefs.aiKey.also { keyState.setTextAndPlaceCursorAtEnd(it) }
                            keySaved = true
                            hasSavedEdit = true
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.ai_endpoint)) },
                leadingIcon = { Icon(Icons.Outlined.Link, contentDescription = null) },
                placeholder = { Text("https://") },
                singleLine = true,
                isError = badEndpoint,
                supportingText = { Text(stringResource(if (badEndpoint) R.string.web_reply_bad else R.string.ai_endpoint_hint)) },
            )
        }
        val canTest = key.isNotBlank() && model.isNotBlank() && WebReply.validUrl(endpoint) && test != ConnectionTest.Running
        TestButton(stringResource(R.string.ai_test), canTest) {
            test = ConnectionTest.Running
            val address = endpoint
            val secret = key
            val body = AiReply.requestBody(model, "Answer with the word OK.", "ping", address)
            worker.run<AiReply.Problem?>(AiReply.Problem.OFFLINE, { AiReply.problem(WebClient.probe(address, secret, body)) }) {
                test = ConnectionTest.Done(it)
            }
        }
        TestStatus(test) { problem -> TestFinding(problem == null, stringResource(problemText(problem))) }

        SectionHeader(stringResource(R.string.log_webhook_title))
        Hint(stringResource(R.string.log_webhook_info))
        ChatTextField(
            value = logUrl,
            onValueChange = { text ->
                if (text.length <= Rule.MAX_URL) {
                    logUrl = text
                    // Save only a usable address, or clear it, so a half-typed one is never used.
                    if (text.isBlank() || WebReply.validUrl(text)) {
                        replyPrefs.logUrl = text
                        hasSavedEdit = true
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.log_webhook_label)) },
            leadingIcon = { Icon(Icons.Outlined.Link, contentDescription = null) },
            placeholder = { Text("https://") },
            singleLine = true,
            isError = badLog,
            supportingText = if (badLog) { { Text(stringResource(R.string.web_reply_bad)) } } else null,
        )
    }
    info?.let { InfoTopicSheet(it, onDismiss = { info = null }, provider = provider) }
}

private const val LOOKUP_DELAY_MS = 800L

private fun problemText(problem: AiReply.Problem?): Int = when (problem) {
    null -> R.string.ai_test_ok
    AiReply.Problem.KEY -> R.string.ai_test_key
    AiReply.Problem.MODEL_OR_ADDRESS -> R.string.ai_test_model
    AiReply.Problem.LIMIT -> R.string.ai_test_limit
    AiReply.Problem.SERVER -> R.string.ai_test_server
    AiReply.Problem.OFFLINE -> R.string.ai_test_offline
    AiReply.Problem.ANSWER -> R.string.ai_test_answer
}

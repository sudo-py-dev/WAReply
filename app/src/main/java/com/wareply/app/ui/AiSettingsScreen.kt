// Settings page for AI replies: the user's own key, model and address. Github build only.
package com.wareply.app.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.material3.Text
import com.wareply.app.AppPrefs
import com.wareply.app.R
import com.wareply.app.ui.theme.Space
import com.wareply.app.web.AiReply
import com.wareply.app.web.WebReply

@Composable
fun AiSettingsScreen(vm: AppViewModel) {
    val prefs = AppPrefs(LocalContext.current)
    var key by remember { mutableStateOf(prefs.aiKey) }
    var model by remember { mutableStateOf(prefs.aiModel) }
    var endpoint by remember { mutableStateOf(prefs.aiEndpoint) }
    SubPage(stringResource(R.string.ai_title), vm::back) {
        Hint(stringResource(R.string.ai_privacy))
        OutlinedTextField(
            value = key,
            onValueChange = { if (it.length <= AiReply.MAX_KEY) { key = it; prefs.aiKey = it } },
            modifier = Modifier.fillMaxWidth().padding(top = Space.s),
            label = { Text(stringResource(R.string.ai_key)) },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        )
        OutlinedTextField(
            value = model,
            onValueChange = { if (it.length <= AiReply.MAX_MODEL) { model = it; prefs.aiModel = it } },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.ai_model)) },
            singleLine = true,
        )
        val bad = !WebReply.validUrl(endpoint)
        OutlinedTextField(
            value = endpoint,
            onValueChange = { if (it.length <= WebReply.MAX_URL) { endpoint = it; if (WebReply.validUrl(it)) prefs.aiEndpoint = it } },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.ai_endpoint)) },
            placeholder = { Text("https://") },
            singleLine = true,
            isError = bad,
            supportingText = { Text(stringResource(if (bad) R.string.web_reply_bad else R.string.ai_endpoint_hint)) },
        )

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
}

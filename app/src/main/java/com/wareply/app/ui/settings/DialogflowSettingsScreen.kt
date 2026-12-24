// Settings page for Dialogflow ES replies: the user's own service account key, kept encrypted on
// the phone, and the language of the questions. Github build only.
package com.wareply.app.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.maxLengthReject
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.wareply.app.R
import com.wareply.app.ui.AppViewModel
import com.wareply.app.ui.components.ChatTextField
import com.wareply.app.ui.components.ConnectionTest
import com.wareply.app.ui.components.Hint
import com.wareply.app.ui.components.InfoRow
import com.wareply.app.ui.components.SectionCard
import com.wareply.app.ui.components.SubPage
import com.wareply.app.ui.components.TestButton
import com.wareply.app.ui.components.TestFinding
import com.wareply.app.ui.components.TestStatus
import com.wareply.app.ui.components.chatFieldColors
import com.wareply.app.ui.components.chatFieldShape
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
import com.wareply.app.web.Dialogflow
import com.wareply.app.web.DialogflowClient
import com.wareply.app.web.DialogflowConfig
import com.wareply.app.web.DialogflowPrefs
import com.wareply.app.web.HttpCore
import com.wareply.app.web.SafeWorker

private sealed interface FileState {
    data object Idle : FileState
    data object Bad : FileState
    data object NoVault : FileState
}

@Composable
fun DialogflowSettingsScreen(vm: AppViewModel) {
    val context = LocalContext.current
    val prefs = DialogflowPrefs(context)
    var account by remember { mutableStateOf(prefs.dialogflowAccount) }
    var language by remember { mutableStateOf(prefs.dialogflowLanguage) }
    var fileState by remember { mutableStateOf<FileState>(FileState.Idle) }
    var test by remember { mutableStateOf<ConnectionTest<Dialogflow.Problem?>>(ConnectionTest.Idle) }
    val worker = remember { SafeWorker() }
    val paste = rememberTextFieldState()

    // Saves a key file's text. The text itself is never kept: only the account is, sealed.
    fun save(text: String) {
        val parsed = Dialogflow.parseAccount(text)
        if (parsed == null) {
            fileState = FileState.Bad
            return
        }
        prefs.dialogflowAccount = parsed
        account = prefs.dialogflowAccount
        fileState = if (account == null) FileState.NoVault else FileState.Idle
        test = ConnectionTest.Idle
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        worker.run<String?>(null, {
            context.contentResolver.openInputStream(uri)?.use { HttpCore.readBounded(it, Dialogflow.MAX_FILE + 1) }?.toString(Charsets.UTF_8)
        }) { text -> if (text == null) fileState = FileState.Bad else save(text) }
    }
    LaunchedEffect(paste) {
        snapshotFlow { paste.text.toString() }.collect { text ->
            if (text.isNotBlank() && Dialogflow.parseAccount(text) != null) {
                save(text)
                paste.edit { replace(0, length, "") }
            }
        }
    }
    SubPage(stringResource(R.string.dialogflow_title), vm::back) {
        SectionCard(stringResource(R.string.ai_how_title)) {
            InfoRow(Icons.Outlined.Hub, stringResource(R.string.dialogflow_how_agent))
            InfoRow(Icons.Outlined.Key, stringResource(R.string.dialogflow_how_key))
            InfoRow(Icons.Outlined.EditNote, stringResource(R.string.dialogflow_how_rule))
            InfoRow(Icons.Outlined.Lock, stringResource(R.string.dialogflow_privacy))
        }
        val saved = account
        Hint(
            if (saved == null) {
                stringResource(R.string.dialogflow_none)
            } else {
                stringResource(R.string.dialogflow_connected, saved.projectId, saved.email)
            },
            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        when (fileState) {
            FileState.Idle -> Unit
            FileState.Bad -> Hint(stringResource(R.string.dialogflow_bad_file))
            FileState.NoVault -> Hint(stringResource(R.string.dialogflow_no_vault))
        }
        TextButton(onClick = { picker.launch(arrayOf("application/json", "text/*")) }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Outlined.FolderOpen, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
            Spacer(Modifier.width(ButtonDefaults.IconSpacing))
            Text(stringResource(R.string.dialogflow_pick_file))
        }
        SecureTextField(
            state = paste,
            shape = chatFieldShape,
            colors = chatFieldColors(),
            modifier = Modifier.fillMaxWidth().padding(top = Space.s),
            label = { Text(stringResource(R.string.dialogflow_paste)) },
            leadingIcon = { Icon(Icons.Outlined.Key, contentDescription = null) },
            inputTransformation = InputTransformation.maxLengthReject(Dialogflow.MAX_FILE),
            supportingText = { Text(stringResource(R.string.dialogflow_paste_hint)) },
        )
        val badLanguage = !Dialogflow.validLanguage(language)
        ChatTextField(
            value = language,
            onValueChange = {
                if (it.length <= MAX_LANGUAGE) {
                    language = it
                    test = ConnectionTest.Idle
                    // Only a usable code is saved, so a half-typed one is never sent.
                    if (Dialogflow.validLanguage(it)) prefs.dialogflowLanguage = it
                }
            },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.dialogflow_language)) },
            leadingIcon = { Icon(Icons.Outlined.Language, contentDescription = null) },
            singleLine = true,
            isError = badLanguage,
            supportingText = { Text(stringResource(R.string.dialogflow_language_hint)) },
        )
        TestButton(stringResource(R.string.ai_test), enabled = saved != null && !badLanguage && test != ConnectionTest.Running) {
            val config = DialogflowConfig(saved ?: return@TestButton, language.trim())
            test = ConnectionTest.Running
            worker.run<Dialogflow.Problem?>(Dialogflow.Problem.OFFLINE, {
                Dialogflow.problem(DialogflowClient.probe(config, "test", "hello") { config.matches(prefs.dialogflowConfig()) })
            }) { test = ConnectionTest.Done(it) }
        }
        TestStatus(test) { problem -> TestFinding(problem == null, stringResource(problemText(problem))) }
        if (saved != null) {
            TextButton(
                onClick = {
                    prefs.dialogflowAccount = null
                    account = null
                    test = ConnectionTest.Idle
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Outlined.Delete, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                Text(stringResource(R.string.dialogflow_remove))
            }
        }
    }
}

private const val MAX_LANGUAGE = 16

private fun problemText(problem: Dialogflow.Problem?): Int = when (problem) {
    null -> R.string.dialogflow_test_ok
    Dialogflow.Problem.FILE -> R.string.dialogflow_test_file
    Dialogflow.Problem.ACCESS -> R.string.dialogflow_test_access
    Dialogflow.Problem.AGENT -> R.string.dialogflow_test_agent
    Dialogflow.Problem.LIMIT -> R.string.ai_test_limit
    Dialogflow.Problem.SERVER -> R.string.ai_test_server
    Dialogflow.Problem.OFFLINE -> R.string.ai_test_offline
    Dialogflow.Problem.ANSWER -> R.string.dialogflow_test_answer
}

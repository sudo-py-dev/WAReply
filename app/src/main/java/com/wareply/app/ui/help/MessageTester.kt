// Try a message: which rule would answer it, and why not.
package com.wareply.app.ui.help

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import com.wareply.app.R
import com.wareply.app.rules.AppFilter
import com.wareply.app.rules.AppFilters
import com.wareply.app.rules.ChatMatcher
import com.wareply.app.rules.Conversation
import com.wareply.app.rules.HistoryStore
import com.wareply.app.rules.ReplyBuilder
import com.wareply.app.rules.Rule
import com.wareply.app.rules.RuleEngine
import com.wareply.app.rules.Verdict
import com.wareply.app.service.ReplyPrefs
import com.wareply.app.ui.UiState
import com.wareply.app.ui.components.ChatTextField
import com.wareply.app.ui.components.Hint
import com.wareply.app.ui.components.SectionHeader
import com.wareply.app.ui.components.ruleTitle
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
import java.time.LocalDateTime

/** Runs a typed message through the real rules and shows each rule's verdict. */
@Composable
internal fun MessageTester(state: UiState) {
    val context = LocalContext.current
    val locales = LocalConfiguration.current.locales
    val locale = if (locales.isEmpty) java.util.Locale.ENGLISH else locales[0]
    var message by rememberSaveable { mutableStateOf("") }
    var sender by rememberSaveable { mutableStateOf("") }
    var group by rememberSaveable { mutableStateOf(false) }
    var result by remember { mutableStateOf<List<Pair<Rule, Verdict>>?>(null) }
    var ranChat by remember { mutableStateOf<Conversation?>(null) }
    SectionHeader(stringResource(R.string.test_title))
    Hint(stringResource(R.string.test_info))
    ChatTextField(
        value = message,
        onValueChange = { message = it.take(Rule.MAX_MESSAGE); result = null },
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.test_message)) },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
    )
    ChatTextField(
        value = sender,
        onValueChange = { sender = it.take(Rule.MAX_NAME_ENTRY); result = null },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        label = { Text(stringResource(R.string.test_sender)) },
    )
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s)) {
        Checkbox(checked = group, onCheckedChange = { group = it; result = null })
        Text(stringResource(R.string.test_group))
    }
    Button(
        contentPadding = UiSize.buttonPadding,
        enabled = message.isNotBlank(),
        onClick = {
            val name = sender.trim().ifEmpty { null }
            val chat = Conversation(
                group = group,
                title = if (group) "Test" else null,
                sender = name ?: "Test",
                number = name?.let(ChatMatcher::phoneNumber),
            )
            ranChat = chat
            result = RuleEngine.explain(
                state.settings.rules, chat, message, LocalDateTime.now(), System.currentTimeMillis(),
                HistoryStore(context.applicationContext),
                com.wareply.app.service.DeviceState.read(context),
            )
        },
    ) { Text(stringResource(R.string.test_run)) }
    result?.let { explained ->
        val winner = explained.firstOrNull { it.second == Verdict.MATCH }?.first
        Text(
            when {
                state.settings.rules.isEmpty() -> stringResource(R.string.test_no_rules)
                winner != null && winner.silent -> stringResource(R.string.test_exception, ruleTitle(winner))
                winner != null -> stringResource(R.string.test_reply, ruleTitle(winner))
                else -> stringResource(R.string.test_no_reply)
            },
            style = MaterialTheme.typography.titleMedium,
        )
        val appPrefs = remember { ReplyPrefs(context.applicationContext) }
        AppFilters.check(appPrefs.neverReply, appPrefs.optOutWord, appPrefs.optInWord, message)?.let { filter ->
            Hint(
                stringResource(
                    when (filter) {
                        AppFilter.NEVER_REPLY -> R.string.test_never_reply
                        AppFilter.STOP -> R.string.test_opt_out_stop
                        AppFilter.RESUME -> R.string.test_opt_out_resume
                    },
                ),
            )
        }
        val preview = winner?.takeIf { !it.silent }?.let { won ->
            ranChat?.let { ReplyBuilder.plan(won, it, message, LocalDateTime.now(), locale, kotlin.random.Random.Default) }
        }
        if (preview != null) {
            SectionHeader(stringResource(R.string.test_preview))
            preview.texts.filter {
                it.isNotBlank()
            }.forEach { Text(it, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(vertical = Space.xs)) }
            if (preview.delaySeconds > 0) Hint(pluralStringResource(R.plurals.seconds, preview.delaySeconds, preview.delaySeconds))
        }
        if (explained.isNotEmpty()) {
            SectionHeader(stringResource(R.string.test_rules))
            explained.forEach { (rule, verdict) ->
                Column(Modifier.fillMaxWidth().padding(vertical = Space.xs)) {
                    Text(ruleTitle(rule), style = MaterialTheme.typography.titleSmall)
                    Hint(stringResource(verdict.label()))
                }
            }
        }
    }
}

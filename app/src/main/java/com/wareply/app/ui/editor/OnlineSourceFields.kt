// The field and the Test button of each online reply source.
@file:OptIn(ExperimentalMaterial3Api::class)

package com.wareply.app.ui.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ShortText
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.DataObject
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.FormatItalic
import androidx.compose.material.icons.outlined.FormatStrikethrough
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.TextFormat
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import com.wareply.app.R
import com.wareply.app.rules.MatchType
import com.wareply.app.rules.ReplyMode
import com.wareply.app.rules.Rule
import com.wareply.app.rules.RuleProblem
import com.wareply.app.rules.TriggerKind
import com.wareply.app.ui.components.ChatTextField
import com.wareply.app.ui.components.ConnectionTest
import com.wareply.app.ui.components.Hint
import com.wareply.app.ui.components.InfoButton
import com.wareply.app.ui.components.InfoTopic
import com.wareply.app.ui.components.InfoTopicSheet
import com.wareply.app.ui.components.TestButton
import com.wareply.app.ui.components.TestFinding
import com.wareply.app.ui.components.TestStatus
import com.wareply.app.ui.theme.Accent
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
import com.wareply.app.web.AiReply
import com.wareply.app.web.SafeWorker
import com.wareply.app.web.SheetReply
import com.wareply.app.web.WebClient
import com.wareply.app.web.WebReply

/** Online replies: pick one source, fill one field, press Test. Sources the rule already uses show first. */
private data class WebResult(val check: WebReply.Check, val sample: String = "")

private data class SheetResult(val check: SheetReply.SheetCheck, val rows: Int = 0)

/** The settings of the online source the rule answers with. Written replies follow as the fallback. */
@Composable
internal fun OnlineSourceFields(rule: Rule, source: WebReply.Source, change: ((Rule) -> Rule) -> Unit) {
    var info by remember { mutableStateOf<InfoTopic?>(null) }
    info?.let { InfoTopicSheet(it, onDismiss = { info = null }) }
    when (source) {
        WebReply.Source.WEB -> WebSourceFields(rule, change)

        WebReply.Source.AI -> ChatTextField(
            value = rule.aiPrompt,
            onValueChange = { text -> if (text.length <= Rule.MAX_AI_PROMPT) change { it.copy(aiPrompt = text) } },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.ai_reply_label)) },
            trailingIcon = { InfoButton { info = InfoTopic.AI_PROMPT } },
            placeholder = { Text(stringResource(R.string.ai_reply_example)) },
            supportingText = { Text(stringResource(R.string.ai_reply_hint)) },
            maxLines = 8,
        )

        WebReply.Source.DIALOGFLOW -> Hint(stringResource(R.string.dialogflow_reply_hint))

        WebReply.Source.SHEET -> SheetSourceFields(rule, change) { info = InfoTopic.SHEET }
    }
}

/** The sheet link field with its Test button: the link is required, and the test reads the sheet. */
@Composable
private fun SheetSourceFields(rule: Rule, change: ((Rule) -> Rule) -> Unit, onInfo: () -> Unit) {
    val worker = remember { SafeWorker() }
    var test by remember(rule.id, rule.sheetUrl) { mutableStateOf<ConnectionTest<SheetResult>>(ConnectionTest.Idle) }
    val missingSheet = rule.sheetUrl.isBlank()
    val badSheet = !missingSheet && !SheetReply.validUrl(rule.sheetUrl)
    ChatTextField(
        value = rule.sheetUrl,
        onValueChange = { text -> if (text.length <= Rule.MAX_URL) change { it.copy(sheetUrl = text) } },
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.sheet_reply_label)) },
        leadingIcon = { Icon(Icons.Outlined.TableChart, contentDescription = null) },
        trailingIcon = { InfoButton(onInfo) },
        placeholder = { Text("https://docs.google.com/spreadsheets/") },
        singleLine = true,
        isError = missingSheet || badSheet,
        supportingText = {
            Text(
                stringResource(
                    when {
                        missingSheet -> R.string.sheet_required
                        badSheet -> R.string.sheet_reply_bad
                        else -> R.string.sheet_reply_hint
                    },
                ),
            )
        },
    )
    if (rule.kind == TriggerKind.ANY) Hint(stringResource(R.string.sheet_matches_info))
    TestButton(stringResource(R.string.web_test), enabled = rule.sheetUrl.isNotBlank() && test != ConnectionTest.Running) {
        if (!SheetReply.validUrl(rule.sheetUrl)) {
            test = ConnectionTest.Done(SheetResult(SheetReply.SheetCheck.BAD_LINK))
        } else {
            test = ConnectionTest.Running
            val url = rule.sheetUrl
            worker.run(SheetResult(SheetReply.SheetCheck.UNREACHABLE), {
                val answer = WebClient.downloadSheet(url)
                val (check, rows) = SheetReply.diagnose(answer.code, answer.body)
                SheetResult(check, rows)
            }) { test = ConnectionTest.Done(it) }
        }
    }
    TestStatus(test) { (check, rows) ->
        TestFinding(
            ok = check == SheetReply.SheetCheck.OK,
            text = when (check) {
                SheetReply.SheetCheck.OK -> pluralStringResource(R.plurals.sheet_test_ok, rows, rows)
                SheetReply.SheetCheck.BAD_LINK -> stringResource(R.string.sheet_reply_bad)
                SheetReply.SheetCheck.UNREACHABLE -> stringResource(R.string.sheet_test_unreachable)
                SheetReply.SheetCheck.NO_ROWS -> stringResource(R.string.sheet_test_no_rows)
            },
        )
    }
}

@Composable
private fun WebSourceFields(rule: Rule, change: ((Rule) -> Rule) -> Unit) {
    val worker = remember { SafeWorker() }
    var test by remember(rule.id, rule.webUrl, rule.webHeaders) { mutableStateOf<ConnectionTest<WebResult>>(ConnectionTest.Idle) }
    val badUrl = rule.webUrl.isNotBlank() && !WebReply.validUrl(rule.webUrl)
    ChatTextField(
        value = rule.webUrl,
        onValueChange = { text ->
            if (text.length <= Rule.MAX_URL) {
                change { it.copy(webUrl = text) }
            }
        },
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.web_reply_label)) },
        leadingIcon = { Icon(Icons.Outlined.Link, contentDescription = null) },
        placeholder = { Text("https://") },
        singleLine = true,
        isError = badUrl,
        supportingText = { Text(stringResource(if (badUrl) R.string.web_reply_bad else R.string.web_reply_hint)) },
    )
    if (rule.webUrl.isNotBlank() || rule.webHeaders.isNotBlank()) {
        val badHeaders = WebReply.headers(rule.webHeaders) == null
        ChatTextField(
            value = rule.webHeaders,
            onValueChange = { text ->
                if (text.length <= Rule.MAX_WEB_HEADERS) {
                    change { it.copy(webHeaders = text) }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.web_headers_label)) },
            placeholder = { Text("Authorization: Bearer …") },
            isError = badHeaders,
            supportingText = { Text(stringResource(if (badHeaders) R.string.web_headers_bad else R.string.web_headers_hint)) },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None),
            minLines = 1,
        )
    }
    val sampleMessage = stringResource(R.string.web_test_message)
    TestButton(stringResource(R.string.web_test), enabled = rule.webUrl.isNotBlank() && test != ConnectionTest.Running) {
        val early = WebReply.precheck(rule.webUrl, rule.webHeaders)
        if (early != null) {
            test = ConnectionTest.Done(WebResult(early))
        } else {
            test = ConnectionTest.Running
            val url = rule.webUrl
            val headers = WebReply.headers(rule.webHeaders).orEmpty()
            val payload = WebReply.payload(sampleMessage, null, null, null, System.currentTimeMillis(), rule.name)
            worker.run(WebResult(WebReply.Check.NO_ANSWER), {
                val answer = WebClient.fetchAnswer(url, payload, headers)
                WebResult(WebReply.diagnose(answer.code, answer.replies), answer.replies.firstOrNull().orEmpty())
            }) { test = ConnectionTest.Done(it) }
        }
    }
    TestStatus(test) { (check, sample) ->
        val ok = check == WebReply.Check.OK
        TestFinding(ok, stringResource(check.label()), sample.takeIf { ok })
    }
}

internal fun WebReply.Check.label(): Int = when (this) {
    WebReply.Check.OK -> R.string.web_test_ok
    WebReply.Check.BAD_ADDRESS -> R.string.web_reply_bad
    WebReply.Check.BAD_HEADERS -> R.string.web_headers_bad
    WebReply.Check.NO_ANSWER -> R.string.web_test_none
    WebReply.Check.OFFLINE -> R.string.web_test_offline
    WebReply.Check.REJECTED -> R.string.web_test_rejected
    WebReply.Check.NOT_FOUND -> R.string.web_test_notfound
    WebReply.Check.LIMIT -> R.string.web_test_limit
    WebReply.Check.SERVER -> R.string.web_test_server
}

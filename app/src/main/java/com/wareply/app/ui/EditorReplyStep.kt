// The reply half of the rule editor: reply texts and the online sources.
@file:OptIn(ExperimentalMaterial3Api::class)

package com.wareply.app.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.LastPage
import androidx.compose.material.icons.automirrored.outlined.ShortText
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Adjust
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DataObject
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FindInPage
import androidx.compose.material.icons.outlined.Functions
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.PauseCircle
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Spellcheck
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wareply.app.R
import com.wareply.app.rules.MatchResult
import com.wareply.app.rules.MatchType
import com.wareply.app.rules.ReplyMode
import com.wareply.app.rules.Rule
import com.wareply.app.rules.RuleEngine
import com.wareply.app.rules.RuleProblem
import com.wareply.app.rules.TriggerKind
import com.wareply.app.ui.theme.Accent
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
import com.wareply.app.web.AiReply
import com.wareply.app.web.SafeWorker
import com.wareply.app.web.SheetReply
import com.wareply.app.web.WebClient
import com.wareply.app.web.WebReply
import kotlin.math.roundToInt

/** Online replies: pick one source, fill one field, press Test. Sources the rule already uses show first. */
private sealed interface WebTest {
    data object Idle : WebTest
    data object Running : WebTest
    data class Done(val check: WebReply.Check, val sample: String) : WebTest
}

@Composable
internal fun ReplyStep(rule: Rule, problems: List<RuleProblem>, change: ((Rule) -> Rule) -> Unit) {
    // Which reply the insert sheet writes into: the one whose { } icon was tapped.
    var target by rememberSaveable { mutableIntStateOf(0) }
    var inserting by rememberSaveable { mutableStateOf(false) }
    EditorStep(
        2, stringResource(R.string.step_reply), accent = Accent.ORGANIZE,
        action = { ReplyTypePill(rule.silent) { silent -> change { it.copy(silent = silent) } } },
    ) {
        if (rule.silent) {
            Hint(stringResource(R.string.silent_info))
        } else {
            rule.replies.forEachIndexed { index, reply ->
                OutlinedTextField(
                    value = reply,
                    onValueChange = { text ->
                        if (text.length <= Rule.MAX_REPLY) {
                            change { it.copy(replies = it.replies.toMutableList().apply { set(index, text) }) }
                        }
                    },
                    // The insert button below writes into the reply that was typed in last.
                    modifier = Modifier.fillMaxWidth().onFocusChanged { if (it.isFocused) target = index },
                    label = {
                        Text(
                            if (rule.replies.size >
                                1
                            ) {
                                stringResource(R.string.reply_number, index + 1)
                            } else {
                                stringResource(R.string.reply)
                            },
                        )
                    },
                    placeholder = { Text(stringResource(R.string.reply_example)) },
                    // Starts as tall as every other field and grows with the text, up to a scrollable limit.
                    maxLines = 8,
                    isError = RuleProblem.REPLY_REQUIRED in problems && reply.isBlank(),
                    supportingText = if (RuleProblem.REPLY_REQUIRED in problems && index == 0) {
                        { Text(stringResource(R.string.reply_required)) }
                    } else {
                        null
                    },
                    trailingIcon = if (rule.replies.size > 1) {
                        {
                            FieldIconButton(Icons.Outlined.Close, stringResource(R.string.remove_reply, index + 1)) {
                                change { it.copy(replies = it.replies.filterIndexed { i, _ -> i != index }) }
                            }
                        }
                    } else {
                        null
                    },
                )
            }
            ReplyTools(
                canAdd = rule.replies.size < Rule.MAX_REPLIES,
                onInsert = { inserting = true },
                onAdd = { change { it.copy(replies = it.replies + "") } },
            )
            if (rule.replies.size > 1) {
                Segmented(
                    listOf(ReplyMode.ALL to stringResource(R.string.send_all), ReplyMode.RANDOM to stringResource(R.string.send_random)),
                    rule.replyMode,
                ) { mode -> change { it.copy(replyMode = mode) } }
            }
            OnlineReplyOptions(rule, change)
        }
    }
    if (inserting) {
        InsertSheet(
            captures = rule.kind == TriggerKind.TEXT && rule.matchType == MatchType.REGEX,
            onDismiss = { inserting = false },
        ) { token ->
            val reply = target.coerceIn(0, rule.replies.lastIndex)
            change { current ->
                insertToken(current.replies[reply], token)
                    ?.let { current.copy(replies = current.replies.toMutableList().apply { set(reply, it) }) } ?: current
            }
            inserting = false
        }
    }
}

/** Chooses between sending a reply and staying silent, from the end of the step heading. */
@Composable
private fun ReplyTypePill(silent: Boolean, onSilent: (Boolean) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val label = stringResource(if (silent) R.string.silent_title else R.string.reply_type_text)
    Box {
        StepPill(label, stringResource(R.string.reply_type, label)) { open = true }
        DropdownMenu(shape = MaterialTheme.shapes.small, expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.reply_type_text)) },
                leadingIcon = { Icon(Icons.AutoMirrored.Outlined.ShortText, contentDescription = null) },
                trailingIcon = { if (!silent) Icon(Icons.Outlined.Check, contentDescription = null) },
                onClick = { open = false; onSilent(false) },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.silent_title)) },
                leadingIcon = { Icon(Icons.Outlined.Block, contentDescription = null) },
                trailingIcon = { if (silent) Icon(Icons.Outlined.Check, contentDescription = null) },
                onClick = { open = false; onSilent(true) },
            )
        }
    }
}

/** The quiet actions under the reply fields: insert a placeholder at the start, add a reply at the end. */
@Composable
private fun ReplyTools(canAdd: Boolean, onInsert: () -> Unit, onAdd: () -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(onClick = onInsert, contentPadding = ButtonDefaults.TextButtonWithIconContentPadding) {
            Icon(Icons.Outlined.DataObject, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
            Spacer(Modifier.width(ButtonDefaults.IconSpacing))
            Text(stringResource(R.string.insert_placeholder))
        }
        if (canAdd) {
            TextButton(onClick = onAdd, contentPadding = ButtonDefaults.TextButtonWithIconContentPadding) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                Text(stringResource(R.string.add_reply))
            }
        }
    }
}

@Composable
private fun OnlineReplyOptions(rule: Rule, change: ((Rule) -> Rule) -> Unit) {
    val configured = WebReply.Source.entries.filter { it.hasSettings(rule) }
    var expanded by rememberSaveable(rule.id) { mutableStateOf(configured.isNotEmpty()) }
    var source by rememberSaveable(rule.id) { mutableStateOf(WebReply.firstSource(rule)) }
    var resetting by rememberSaveable(rule.id) { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val actionSize = Modifier.fillMaxWidth().heightIn(min = UiSize.touchTarget)
    OutlinedButton(
        contentPadding = UiSize.buttonPadding,
        onClick = { expanded = !expanded }, modifier = actionSize,
    ) {
        Text(
            stringResource(if (expanded) R.string.hide_online_replies else R.string.show_online_replies),
            Modifier.weight(1f).padding(end = Space.s),
        )
        DisclosureIcon(expanded)
    }
    if (!expanded) return
    var info by remember { mutableStateOf<InfoTopic?>(null) }
    info?.let { InfoTopicSheet(it, onDismiss = { info = null }) }
    Hint(stringResource(if (configured.isEmpty()) R.string.online_written_status else R.string.online_reply_order))
    val options = listOf(
        WebReply.Source.WEB to stringResource(R.string.online_web),
        WebReply.Source.AI to stringResource(R.string.online_ai),
        WebReply.Source.SHEET to stringResource(R.string.online_sheet),
    )
    Segmented(
        options,
        source,
    ) { source = it }
    when (source) {
        WebReply.Source.WEB -> WebSourceFields(rule, change)

        WebReply.Source.AI -> OutlinedTextField(
            value = rule.aiPrompt,
            onValueChange = { text -> if (text.length <= AiReply.MAX_PROMPT) change { it.copy(aiPrompt = text) } },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.ai_reply_label)) },
            trailingIcon = { InfoButton { info = InfoTopic.AI_PROMPT } },
            placeholder = { Text(stringResource(R.string.ai_reply_example)) },
            supportingText = { Text(stringResource(R.string.ai_reply_hint)) },
            maxLines = 8,
        )

        WebReply.Source.SHEET -> {
            val badSheet = rule.sheetUrl.isNotBlank() && !SheetReply.validUrl(rule.sheetUrl)
            OutlinedTextField(
                value = rule.sheetUrl,
                onValueChange = { text -> if (text.length <= WebReply.MAX_URL) change { it.copy(sheetUrl = text) } },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.sheet_reply_label)) },
                leadingIcon = { Icon(Icons.Outlined.TableChart, contentDescription = null) },
                trailingIcon = { InfoButton { info = InfoTopic.SHEET } },
                placeholder = { Text("https://docs.google.com/spreadsheets/") },
                singleLine = true,
                isError = badSheet,
                supportingText = { Text(stringResource(if (badSheet) R.string.sheet_reply_bad else R.string.sheet_reply_hint)) },
            )
        }
    }
    if (configured.size > 1 && source in configured) {
        val label = options.first { it.first == source }.second
        TextButton(
            onClick = {
                focus.clearFocus()
                change(source::removeFrom)
            },
            modifier = actionSize,
            contentPadding = UiSize.buttonPadding,
        ) { Text(stringResource(R.string.remove_name, label), textAlign = TextAlign.Center) }
    }
    if (configured.isNotEmpty()) {
        OutlinedButton(
            onClick = {
                focus.clearFocus()
                resetting = true
            },
            modifier = actionSize,
            contentPadding = UiSize.buttonPadding,
        ) { Text(stringResource(R.string.online_use_written_only), textAlign = TextAlign.Center) }
    }
    if (resetting) {
        AlertDialog(
            onDismissRequest = { resetting = false },
            title = { Text(stringResource(R.string.online_use_written_only)) },
            text = { Text(stringResource(R.string.online_reset_info)) },
            confirmButton = {
                TextButton(onClick = {
                    change(WebReply::writtenOnly)
                    resetting = false
                }) { Text(stringResource(R.string.online_use_written_only)) }
            },
            dismissButton = {
                TextButton(onClick = { resetting = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

@Composable
private fun WebSourceFields(rule: Rule, change: ((Rule) -> Rule) -> Unit) {
    val worker = remember { SafeWorker() }
    var test by remember(rule.id, rule.webUrl, rule.webHeaders) { mutableStateOf<WebTest>(WebTest.Idle) }
    val badUrl = rule.webUrl.isNotBlank() && !WebReply.validUrl(rule.webUrl)
    OutlinedTextField(
        value = rule.webUrl,
        onValueChange = { text ->
            if (text.length <= WebReply.MAX_URL) {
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
        OutlinedTextField(
            value = rule.webHeaders,
            onValueChange = { text ->
                if (text.length <= WebReply.MAX_HEADERS_TEXT) {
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
    FilledTonalButton(
        onClick = {
            val early = WebReply.precheck(rule.webUrl, rule.webHeaders)
            if (early != null) {
                test = WebTest.Done(early, "")
            } else {
                test = WebTest.Running
                val url = rule.webUrl
                val headers = WebReply.headers(rule.webHeaders).orEmpty()
                val payload = WebReply.payload(sampleMessage, null, null, null, System.currentTimeMillis(), rule.name)
                worker.run(WebTest.Done(WebReply.Check.NO_ANSWER, ""), {
                    val answer = WebClient.fetchAnswer(url, payload, headers)
                    WebTest.Done(WebReply.diagnose(answer.code, answer.replies), answer.replies.firstOrNull().orEmpty())
                }) { test = it }
            }
        },
        enabled = rule.webUrl.isNotBlank() && test != WebTest.Running,
        modifier = Modifier.fillMaxWidth().heightIn(min = UiSize.touchTarget),
    ) {
        Icon(Icons.Outlined.Bolt, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
        Spacer(Modifier.width(ButtonDefaults.IconSpacing))
        Text(stringResource(R.string.web_test))
    }
    when (val result = test) {
        WebTest.Idle -> Unit

        WebTest.Running -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            CircularProgressIndicator(Modifier.size(UiSize.iconM), strokeWidth = UiSize.progressStroke)
            Text(stringResource(R.string.ai_testing), style = MaterialTheme.typography.bodyMedium)
        }

        is WebTest.Done -> {
            val ok = result.check == WebReply.Check.OK
            Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }, verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                    Icon(
                        if (ok) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
                        contentDescription = null,
                        tint = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    )
                    Text(
                        stringResource(
                            when (result.check) {
                                WebReply.Check.OK -> R.string.web_test_ok
                                WebReply.Check.BAD_ADDRESS -> R.string.web_reply_bad
                                WebReply.Check.BAD_HEADERS -> R.string.web_headers_bad
                                WebReply.Check.NO_ANSWER -> R.string.web_test_none
                                WebReply.Check.OFFLINE -> R.string.web_test_offline
                                WebReply.Check.REJECTED -> R.string.web_test_rejected
                                WebReply.Check.NOT_FOUND -> R.string.web_test_notfound
                                WebReply.Check.LIMIT -> R.string.web_test_limit
                                WebReply.Check.SERVER -> R.string.web_test_server
                            },
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                if (ok) Text(result.sample, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

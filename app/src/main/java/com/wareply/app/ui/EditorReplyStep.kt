// The reply half of the rule editor: what the rule answers with, its texts and formatting.
@file:OptIn(ExperimentalMaterial3Api::class)

package com.wareply.app.ui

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
import com.wareply.app.ui.theme.Accent
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
import com.wareply.app.web.AiReply
import com.wareply.app.web.SafeWorker
import com.wareply.app.web.SheetReply
import com.wareply.app.web.WebClient
import com.wareply.app.web.WebReply

/** Online replies: pick one source, fill one field, press Test. Sources the rule already uses show first. */
private sealed interface WebTest {
    data object Idle : WebTest
    data object Running : WebTest
    data class Done(val check: WebReply.Check, val sample: String) : WebTest
}

/** The sheet test states: like [WebTest], but a sheet answers keyword rows instead of replies. */
private sealed interface SheetTest {
    data object Idle : SheetTest
    data object Running : SheetTest
    data class Done(val check: SheetReply.SheetCheck, val rows: Int) : SheetTest
}

/** What a rule answers with. Written replies stay as the fallback of every online kind. */
internal enum class ReplyKind { TEXT, AI, SHEET, WEB, DIALOGFLOW, SILENT }

private fun ReplyKind.source(): WebReply.Source? = when (this) {
    ReplyKind.AI -> WebReply.Source.AI
    ReplyKind.SHEET -> WebReply.Source.SHEET
    ReplyKind.WEB -> WebReply.Source.WEB
    ReplyKind.DIALOGFLOW -> WebReply.Source.DIALOGFLOW
    ReplyKind.TEXT, ReplyKind.SILENT -> null
}

/** The kind a saved rule shows as: silent first, then the first online source it uses. */
internal fun replyKind(rule: Rule): ReplyKind = when {
    rule.silent -> ReplyKind.SILENT
    WebReply.Source.WEB.hasSettings(rule) -> ReplyKind.WEB
    WebReply.Source.AI.hasSettings(rule) -> ReplyKind.AI
    WebReply.Source.SHEET.hasSettings(rule) -> ReplyKind.SHEET
    WebReply.Source.DIALOGFLOW.hasSettings(rule) -> ReplyKind.DIALOGFLOW
    else -> ReplyKind.TEXT
}

@Composable
internal fun ReplyStep(rule: Rule, problems: List<RuleProblem>, change: ((Rule) -> Rule) -> Unit) {
    // Which reply the insert and format actions write into: the one typed in last.
    var target by rememberSaveable { mutableIntStateOf(0) }
    var inserting by rememberSaveable { mutableStateOf(false) }
    // An online kind can be chosen before its field is filled, so the choice is kept apart from the rule.
    var kind by rememberSaveable(rule.id) { mutableStateOf(replyKind(rule)) }
    if (rule.silent != (kind == ReplyKind.SILENT)) kind = replyKind(rule)
    // Each reply's field state with its cursor, so placeholders and formatting go where the user is typing.
    val fields = remember(rule.id) { mutableStateMapOf<Int, TextFieldValue>() }
    fun field(index: Int): TextFieldValue {
        val text = rule.replies[index]
        return fields[index]?.takeIf { it.text == text } ?: TextFieldValue(text, TextRange(text.length))
    }
    EditorStep(
        2, stringResource(R.string.step_reply), accent = Accent.ORGANIZE,
        action = { ReplyTypePill(rule, kind, change) { kind = it } },
    ) {
        if (kind == ReplyKind.SILENT) {
            Hint(stringResource(R.string.type_silent_info))
        } else {
            kind.source()?.let { source ->
                OnlineSourceFields(rule, source, change)
                Text(stringResource(R.string.fallback_title), style = MaterialTheme.typography.titleSmall)
            }
            rule.replies.forEachIndexed { index, reply ->
                ChatTextField(
                    value = field(index),
                    onValueChange = { value ->
                        if (value.text.length <= Rule.MAX_REPLY) {
                            fields[index] = value
                            if (value.text != reply) change { it.copy(replies = it.replies.toMutableList().apply { set(index, value.text) }) }
                        }
                    },
                    // The insert and format actions below write into the reply that was typed in last.
                    modifier = Modifier.fillMaxWidth().onFocusChanged { if (it.isFocused) target = index },
                    // One reply needs no label: the card title already says "Reply".
                    label = if (rule.replies.size > 1) {
                        { Text(stringResource(R.string.reply_number, index + 1)) }
                    } else {
                        null
                    },
                    placeholder = { Text(stringResource(R.string.reply_example)) },
                    // Starts as tall as every other field and grows with the text, up to a scrollable limit.
                    maxLines = 8,
                    reply = true,
                    isError = RuleProblem.REPLY_REQUIRED in problems && reply.isBlank(),
                    supportingText = if (RuleProblem.REPLY_REQUIRED in problems && index == 0) {
                        { Text(stringResource(R.string.reply_required)) }
                    } else {
                        null
                    },
                    trailingIcon = if (rule.replies.size > 1) {
                        {
                            FieldIconButton(Icons.Outlined.Close, stringResource(R.string.remove_reply, index + 1)) {
                                fields.clear()
                                change { it.copy(replies = it.replies.filterIndexed { i, _ -> i != index }) }
                            }
                        }
                    } else {
                        null
                    },
                )
            }
            // Applies [edit] to the reply in focus at its cursor, and keeps the new cursor.
            fun edit(edit: (ReplyEdit) -> ReplyEdit?) {
                val index = target.coerceIn(0, rule.replies.lastIndex)
                val current = field(index)
                val result = edit(ReplyEdit(current.text, current.selection.start, current.selection.end)) ?: return
                fields[index] = TextFieldValue(result.text, TextRange(result.start, result.end))
                change { it.copy(replies = it.replies.toMutableList().apply { set(index, result.text) }) }
            }
            ReplyTools(
                canAdd = rule.replies.size < Rule.MAX_REPLIES,
                onInsert = { inserting = true },
                onFormat = { format -> edit { ReplyText.wrap(it, format) } },
                onAdd = { change { it.copy(replies = it.replies + "") } },
            )
            if (rule.replies.size > 1) {
                Segmented(
                    listOf(ReplyMode.ALL to stringResource(R.string.send_all), ReplyMode.RANDOM to stringResource(R.string.send_random)),
                    rule.replyMode,
                ) { mode -> change { it.copy(replyMode = mode) } }
            }
            if (inserting) {
                InsertSheet(
                    captures = rule.kind == TriggerKind.TEXT && rule.matchType == MatchType.REGEX,
                    onDismiss = { inserting = false },
                ) { token ->
                    edit { ReplyText.insert(it, token) }
                    inserting = false
                }
            }
        }
    }
}

@Composable
private fun ReplyKind.title(): String = stringResource(
    when (this) {
        ReplyKind.TEXT -> R.string.reply_type_text
        ReplyKind.AI -> R.string.online_ai
        ReplyKind.SHEET -> R.string.online_sheet
        ReplyKind.WEB -> R.string.online_web
        ReplyKind.DIALOGFLOW -> R.string.online_dialogflow
        ReplyKind.SILENT -> R.string.silent_title
    },
)

internal fun ReplyKind.icon(): ImageVector = when (this) {
    ReplyKind.TEXT -> Icons.AutoMirrored.Outlined.ShortText
    ReplyKind.AI -> Icons.Outlined.AutoAwesome
    ReplyKind.SHEET -> Icons.Outlined.TableChart
    ReplyKind.WEB -> Icons.Outlined.Link
    ReplyKind.DIALOGFLOW -> Icons.Outlined.Forum
    ReplyKind.SILENT -> Icons.Outlined.Block
}

private fun ReplyKind.info(): Int = when (this) {
    ReplyKind.TEXT -> R.string.type_text_info
    ReplyKind.AI -> R.string.type_ai_info
    ReplyKind.SHEET -> R.string.type_sheet_info
    ReplyKind.WEB -> R.string.type_web_info
    ReplyKind.DIALOGFLOW -> R.string.type_dialogflow_info
    ReplyKind.SILENT -> R.string.type_silent_info
}

/**
 * The rule set to [kind]: other online sources removed, so only one ever answers. A sheet rule
 * answers any message, because the sheet's own keyword column does the matching; a text trigger
 * on top of it would only hide rows. A first-message trigger is left alone on purpose.
 */
internal fun Rule.withKind(kind: ReplyKind): Rule {
    val switched = WebReply.Source.entries
        .filter { it != kind.source() }
        .fold(this) { rule, source -> source.removeFrom(rule) }
        .copy(silent = kind == ReplyKind.SILENT, dialogflow = kind == ReplyKind.DIALOGFLOW)
    return if (kind == ReplyKind.SHEET && switched.kind == TriggerKind.TEXT) {
        switched.copy(kind = TriggerKind.ANY)
    } else {
        switched
    }
}

/**
 * Picks what the rule answers with, from the end of the step heading. Switching away from an
 * online source that is already set up asks first, since its settings are removed.
 */
@Composable
private fun ReplyTypePill(rule: Rule, kind: ReplyKind, change: ((Rule) -> Rule) -> Unit, onKind: (ReplyKind) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    var pending by rememberSaveable { mutableStateOf<ReplyKind?>(null) }
    val focus = LocalFocusManager.current
    val label = kind.title()
    StepPill(label, stringResource(R.string.reply_type, label)) { open = true }
    fun apply(next: ReplyKind) {
        focus.clearFocus()
        change { it.withKind(next) }
        onKind(next)
    }
    if (open) {
        OptionSheet(
            title = stringResource(R.string.reply_type_question),
            options = ReplyKind.entries.map { SheetOption(it, it.title(), stringResource(it.info()), it.icon()) },
            selected = kind,
            onDismiss = { open = false },
        ) { next ->
            open = false
            val loses = WebReply.Source.entries.any { it != next.source() && it.hasSettings(rule) }
            if (loses) pending = next else apply(next)
        }
    }
    pending?.let { next ->
        ChatDialog(
            onDismissRequest = { pending = null },
            title = { Text(stringResource(R.string.type_change_title)) },
            text = { Text(stringResource(R.string.online_reset_info)) },
            confirmButton = {
                TextButton(onClick = {
                    pending = null
                    apply(next)
                }) { Text(stringResource(R.string.type_change_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { pending = null }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

/** The quiet actions under the reply fields: insert a placeholder and format at the start, then a row to add a reply. */
@Composable
private fun ReplyTools(canAdd: Boolean, onInsert: () -> Unit, onFormat: (Format) -> Unit, onAdd: () -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onInsert, contentPadding = ButtonDefaults.TextButtonWithIconContentPadding) {
                Icon(Icons.Outlined.DataObject, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                Text(stringResource(R.string.insert_placeholder))
            }
            FormatMenu(onFormat)
        }
        if (canAdd) AddButton(stringResource(R.string.add_reply), onAdd, Modifier.fillMaxWidth())
    }
}

/** WhatsApp's bold, italic, strikethrough and monospace marks, wrapped around the selected text. */
@Composable
private fun FormatMenu(onFormat: (Format) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }, modifier = Modifier.size(UiSize.touchTarget)) {
            Icon(Icons.Outlined.TextFormat, contentDescription = stringResource(R.string.format_text))
        }
        DropdownMenu(shape = MaterialTheme.shapes.small, expanded = open, onDismissRequest = { open = false }) {
            listOf(
                Triple(Format.BOLD, R.string.format_bold, Icons.Outlined.FormatBold),
                Triple(Format.ITALIC, R.string.format_italic, Icons.Outlined.FormatItalic),
                Triple(Format.STRIKE, R.string.format_strike, Icons.Outlined.FormatStrikethrough),
                Triple(Format.MONO, R.string.format_mono, Icons.Outlined.Code),
            ).forEach { (format, name, icon) ->
                DropdownMenuItem(
                    text = { Text(stringResource(name)) },
                    leadingIcon = { Icon(icon, contentDescription = null) },
                    onClick = {
                        open = false
                        onFormat(format)
                    },
                )
            }
        }
    }
}

/** The settings of the online source the rule answers with. Written replies follow as the fallback. */
@Composable
private fun OnlineSourceFields(rule: Rule, source: WebReply.Source, change: ((Rule) -> Rule) -> Unit) {
    var info by remember { mutableStateOf<InfoTopic?>(null) }
    info?.let { InfoTopicSheet(it, onDismiss = { info = null }) }
    when (source) {
        WebReply.Source.WEB -> WebSourceFields(rule, change)

        WebReply.Source.AI -> ChatTextField(
            value = rule.aiPrompt,
            onValueChange = { text -> if (text.length <= AiReply.MAX_PROMPT) change { it.copy(aiPrompt = text) } },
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
    var test by remember(rule.id, rule.sheetUrl) { mutableStateOf<SheetTest>(SheetTest.Idle) }
    val missingSheet = rule.sheetUrl.isBlank()
    val badSheet = !missingSheet && !SheetReply.validUrl(rule.sheetUrl)
    ChatTextField(
        value = rule.sheetUrl,
        onValueChange = { text -> if (text.length <= WebReply.MAX_URL) change { it.copy(sheetUrl = text) } },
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
    TextButton(
        onClick = {
            if (!SheetReply.validUrl(rule.sheetUrl)) {
                test = SheetTest.Done(SheetReply.SheetCheck.BAD_LINK, 0)
            } else {
                test = SheetTest.Running
                val url = rule.sheetUrl
                worker.run(SheetTest.Done(SheetReply.SheetCheck.UNREACHABLE, 0), {
                    val answer = WebClient.downloadSheet(url)
                    val (check, rows) = SheetReply.diagnose(answer.code, answer.body)
                    SheetTest.Done(check, rows)
                }) { test = it }
            }
        },
        enabled = rule.sheetUrl.isNotBlank() && test != SheetTest.Running,
        modifier = Modifier.fillMaxWidth().heightIn(min = UiSize.touchTarget),
    ) {
        Icon(Icons.Outlined.Bolt, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
        Spacer(Modifier.width(ButtonDefaults.IconSpacing))
        Text(stringResource(R.string.web_test))
    }
    when (val result = test) {
        SheetTest.Idle -> Unit

        SheetTest.Running -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            CircularProgressIndicator(Modifier.size(UiSize.iconM), strokeWidth = UiSize.progressStroke)
            Text(stringResource(R.string.ai_testing), style = MaterialTheme.typography.bodyMedium)
        }

        is SheetTest.Done -> {
            val ok = result.check == SheetReply.SheetCheck.OK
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
                Text(
                    when (result.check) {
                        SheetReply.SheetCheck.OK -> pluralStringResource(R.plurals.sheet_test_ok, result.rows, result.rows)
                        SheetReply.SheetCheck.BAD_LINK -> stringResource(R.string.sheet_reply_bad)
                        SheetReply.SheetCheck.UNREACHABLE -> stringResource(R.string.sheet_test_unreachable)
                        SheetReply.SheetCheck.NO_ROWS -> stringResource(R.string.sheet_test_no_rows)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun WebSourceFields(rule: Rule, change: ((Rule) -> Rule) -> Unit) {
    val worker = remember { SafeWorker() }
    var test by remember(rule.id, rule.webUrl, rule.webHeaders) { mutableStateOf<WebTest>(WebTest.Idle) }
    val badUrl = rule.webUrl.isNotBlank() && !WebReply.validUrl(rule.webUrl)
    ChatTextField(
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
        ChatTextField(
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
    TextButton(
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

// Step 2 of the rule editor: the reply texts and their formatting.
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
import com.wareply.app.ui.components.AddButton
import com.wareply.app.ui.components.ChatTextField
import com.wareply.app.ui.components.FieldIconButton
import com.wareply.app.ui.components.Format
import com.wareply.app.ui.components.Hint
import com.wareply.app.ui.components.Segmented
import com.wareply.app.ui.theme.Accent
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
import com.wareply.app.web.AiReply
import com.wareply.app.web.SafeWorker
import com.wareply.app.web.SheetReply
import com.wareply.app.web.WebClient
import com.wareply.app.web.WebReply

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

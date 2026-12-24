// What a rule answers with: written replies or one online source, and the pill that switches.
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
import com.wareply.app.ui.components.ChatDialog
import com.wareply.app.ui.components.OptionSheet
import com.wareply.app.ui.components.SheetOption
import com.wareply.app.ui.theme.Accent
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
import com.wareply.app.web.AiReply
import com.wareply.app.web.SafeWorker
import com.wareply.app.web.SheetReply
import com.wareply.app.web.WebClient
import com.wareply.app.web.WebReply

/** What a rule answers with. Written replies stay as the fallback of every online kind. */
internal enum class ReplyKind { TEXT, AI, SHEET, WEB, DIALOGFLOW, SILENT }

internal fun ReplyKind.source(): WebReply.Source? = when (this) {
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

internal fun ReplyKind.info(): Int = when (this) {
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
internal fun ReplyTypePill(rule: Rule, kind: ReplyKind, change: ((Rule) -> Rule) -> Unit, onKind: (ReplyKind) -> Unit) {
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

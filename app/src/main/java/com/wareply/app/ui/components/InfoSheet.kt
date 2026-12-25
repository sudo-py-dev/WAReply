// A small "what is this?" sheet: a plain description, optional steps and a copyable example, and an optional page to open.
package com.wareply.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextDirection
import com.wareply.app.R
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
import com.wareply.app.web.AiHelp
import com.wareply.app.web.AiProvider

/** An info icon for a field. It opens an [InfoSheet] through [onClick]. */
@Composable
fun InfoButton(onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(Icons.Outlined.Info, contentDescription = stringResource(R.string.info_open))
    }
}

/** A page the sheet can open: its label and its https address. */
data class InfoLink(val label: String, val url: String)

/**
 * [paragraphs] explain in plain words. [example] is shown as written, left to right, such as a sheet
 * layout or a model name. [link] opens a web page, and quietly does nothing when no browser exists.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InfoSheet(
    title: String,
    paragraphs: List<String>,
    onDismiss: () -> Unit,
    example: String? = null,
    link: InfoLink? = null,
) {
    val sheet = rememberBottomSheetState(initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))
    val uriHandler = LocalUriHandler.current
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding()
                .padding(start = Space.xl, end = Space.xl, bottom = Space.xl),
            verticalArrangement = Arrangement.spacedBy(Space.m),
        ) {
            Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
            paragraphs.forEach { Text(it, style = MaterialTheme.typography.bodyLarge) }
            if (example != null) {
                Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                    Text(
                        example,
                        Modifier.padding(Space.m),
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace, textDirection = TextDirection.Ltr),
                    )
                }
            }
            if (link != null) {
                FilledTonalButton(
                    onClick = { try { uriHandler.openUri(link.url) } catch (_: IllegalArgumentException) { } },
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = UiSize.buttonPadding,
                ) {
                    Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                    Text(link.label, Modifier.padding(start = ButtonDefaults.IconSpacing))
                }
            }
        }
    }
}

/** The help topics behind the info icons on the Sheets and AI fields. */
enum class InfoTopic { SHEET, AI_PROMPT, AI_KEY, AI_MODEL }

private const val SHEET_LINK_SHAPE = "https://docs.google.com/spreadsheets/d/e/\u2026/pub?output=csv"

/** The sheet for [topic]. [provider] shapes the key and model help for the company the user picked. */
@Composable
fun InfoTopicSheet(topic: InfoTopic, onDismiss: () -> Unit, provider: AiProvider = AiProvider.OPENAI) {
    when (topic) {
        InfoTopic.SHEET -> InfoSheet(
            stringResource(R.string.info_sheet_title),
            listOf(
                stringResource(R.string.info_sheet_what),
                stringResource(R.string.info_sheet_steps),
                stringResource(R.string.info_sheet_rules),
            ),
            onDismiss,
            example =
            stringResource(R.string.info_sheet_example) + "\n\n" + stringResource(R.string.info_sheet_link_label) + "\n" +
                SHEET_LINK_SHAPE,
        )

        InfoTopic.AI_PROMPT -> InfoSheet(
            stringResource(R.string.info_prompt_title),
            listOf(stringResource(R.string.info_prompt_what), stringResource(R.string.info_prompt_privacy)),
            onDismiss,
            example = stringResource(R.string.info_prompt_example),
        )

        InfoTopic.AI_KEY -> {
            val page = AiHelp.keyPage(provider)
            val url = AiHelp.keyUrl(provider)
            InfoSheet(
                stringResource(R.string.info_key_title),
                listOf(
                    stringResource(R.string.info_key_what),
                    if (page !=
                        null
                    ) {
                        stringResource(R.string.info_key_where, provider.title)
                    } else {
                        stringResource(R.string.info_key_where_other)
                    },
                ),
                onDismiss,
                example = page,
                link = url?.let { InfoLink(stringResource(R.string.info_key_open), it) },
            )
        }

        InfoTopic.AI_MODEL -> InfoSheet(
            stringResource(R.string.info_model_title),
            listOf(
                stringResource(R.string.info_model_what),
                if (provider.model.isNotEmpty()) {
                    stringResource(R.string.info_model_example, provider.title, provider.model)
                } else {
                    stringResource(R.string.info_model_pick)
                },
                stringResource(R.string.info_model_fail),
            ),
            onDismiss,
            example = provider.model.ifEmpty { null },
        )
    }
}

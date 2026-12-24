// Chips that set the tone and language of the replies the AI writes.
package com.wareply.app.ui.draft

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.wareply.app.R
import com.wareply.app.ui.components.ChoiceSheet
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
import com.wareply.app.web.AiDraft
import java.util.Locale

/** The reply style, as a chip that opens a sheet of styles, each with a sample reply under its name. */
@Composable
internal fun ToneChip(tone: AiDraft.Tone, enabled: Boolean, modifier: Modifier, onSelect: (AiDraft.Tone) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    val heading = stringResource(R.string.draft_style)
    StyleChip(heading, stringResource(tone.label()), Icons.Outlined.Palette, enabled, modifier) { open = true }
    if (open && enabled) {
        ChoiceSheet(heading, onDismiss = { open = false }) {
            ChoiceGroup {
                AiDraft.Tone.entries.forEach { option ->
                    ChoiceRow(stringResource(option.label()), chosen = option == tone, detail = stringResource(option.detail()), onClick = {
                        open = false
                        onSelect(option)
                    })
                }
            }
        }
    }
}

/** The language the replies are written in: the description's own, or one from a fixed list, each named in itself. */
@Composable
internal fun LanguageChip(language: String?, enabled: Boolean, modifier: Modifier, onSelect: (String?) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    val heading = stringResource(R.string.draft_language)
    val same = stringResource(R.string.draft_language_same)
    val display = LocalConfiguration.current.locales[0]
    StyleChip(heading, language?.let { languageName(it, display) } ?: same, Icons.Outlined.Translate, enabled, modifier) { open = true }
    if (open && enabled) {
        val choose = { tag: String? ->
            open = false
            onSelect(tag)
        }
        ChoiceSheet(heading, onDismiss = { open = false }) {
            // The description's own language, then the app's three, then the rest, each group apart.
            val groups = listOf(listOf<String?>(null), AiDraft.LANGUAGES.take(APP_LANGUAGES), AiDraft.LANGUAGES.drop(APP_LANGUAGES))
            groups.forEachIndexed { index, group ->
                if (index > 0) HorizontalDivider(Modifier.padding(horizontal = Space.l, vertical = Space.s), color = MaterialTheme.colorScheme.outlineVariant)
                ChoiceGroup {
                    group.forEach { tag ->
                        ChoiceRow(tag?.let { languageName(it, display) } ?: same, chosen = tag == language, onClick = { choose(tag) })
                    }
                }
            }
        }
    }
}

/** A chip in the input bar: the current choice, cut short if long, with a hint that it opens a list. */
@Composable
private fun StyleChip(heading: String, label: String, icon: ImageVector, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    AssistChip(
        onClick = onClick,
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        enabled = enabled,
        modifier = modifier.semantics { contentDescription = "$heading: $label" },
        leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(AssistChipDefaults.IconSize)) },
        trailingIcon = { Icon(Icons.Outlined.ArrowDropDown, contentDescription = null, modifier = Modifier.size(AssistChipDefaults.IconSize)) },
    )
}

@Composable
private fun ChoiceGroup(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().selectableGroup().padding(horizontal = Space.s), content = content)
}

/** One choice: a radio, its name and an optional grey line under it, like a row in the phone's settings. */
@Composable
private fun ChoiceRow(text: String, chosen: Boolean, onClick: () -> Unit, detail: String? = null) {
    Row(
        Modifier.fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .selectable(selected = chosen, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = UiSize.touchTarget + Space.s)
            .padding(horizontal = Space.m, vertical = Space.s),
        horizontalArrangement = Arrangement.spacedBy(Space.l),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = chosen, onClick = null)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.xxs)) {
            Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            detail?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@StringRes
internal fun AiDraft.Tone.label(): Int = when (this) {
    AiDraft.Tone.AUTO -> R.string.draft_tone_auto
    AiDraft.Tone.PROFESSIONAL -> R.string.draft_tone_professional
    AiDraft.Tone.EVERYDAY -> R.string.draft_tone_everyday
    AiDraft.Tone.FRIENDLY -> R.string.draft_tone_friendly
    AiDraft.Tone.BRIEF -> R.string.draft_tone_brief
}

/** The grey line under a style: a sample reply in it, or for matching the description, what that means. */
@StringRes
private fun AiDraft.Tone.detail(): Int = when (this) {
    AiDraft.Tone.AUTO -> R.string.draft_tone_auto_detail
    AiDraft.Tone.PROFESSIONAL -> R.string.draft_tone_professional_sample
    AiDraft.Tone.EVERYDAY -> R.string.draft_tone_everyday_sample
    AiDraft.Tone.FRIENDLY -> R.string.draft_tone_friendly_sample
    AiDraft.Tone.BRIEF -> R.string.draft_tone_brief_sample
}

/** A language as its speakers write it, with the name in the app's language beside it when they differ: "עברית · Hebrew". */
private fun languageName(tag: String, display: Locale): String {
    val locale = Locale.forLanguageTag(tag)
    val own = locale.getDisplayLanguage(locale).replaceFirstChar { it.titlecase(locale) }
    val local = locale.getDisplayLanguage(display).replaceFirstChar { it.titlecase(display) }
    return if (own == local) own else "$own · $local"
}

/** The first [AiDraft.LANGUAGES] are the app's own (English, Hebrew, Arabic), listed apart from the rest. */
private const val APP_LANGUAGES = 3

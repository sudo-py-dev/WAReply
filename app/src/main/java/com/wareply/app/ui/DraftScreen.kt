// Create a rule from plain words: the user describes the replies they want, their own AI provider
// drafts the rules, and nothing is saved until the user reviews them. The description goes only to
// the provider the user set up, under the user's own key. The call itself lives in AppViewModel,
// and one failed answer goes back for a single fix before giving up.
package com.wareply.app.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.automirrored.outlined.Reply
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WavingHand
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import com.wareply.app.AppPrefs
import com.wareply.app.R
import com.wareply.app.rules.MatchType
import com.wareply.app.rules.ReplyMode
import com.wareply.app.rules.Rule
import com.wareply.app.rules.RuleEngine
import com.wareply.app.rules.RuleTree
import com.wareply.app.rules.TriggerKind
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
import com.wareply.app.web.AiDraft
import com.wareply.app.web.AiProvider
import java.util.Locale

@Composable
fun DraftScreen(state: UiState, vm: AppViewModel) {
    val context = LocalContext.current
    val prefs = remember(context) { AppPrefs(context) }
    var description by rememberSaveable { mutableStateOf("") }
    var tone by rememberSaveable { mutableStateOf(AiDraft.Tone.AUTO) }
    var language by rememberSaveable { mutableStateOf<String?>(null) }
    val call = state.draftCall
    val running = call == DraftCall.Running
    val draft = state.pendingDraft
    SubPage(stringResource(R.string.draft_title), vm::back, spacing = Space.m) {
        // Read on every visit: the setup steps send the user to the AI page and back.
        val endpoint = prefs.aiEndpoint
        val model = prefs.aiModel
        if (!AiDraft.ready(prefs.aiKey, endpoint, model)) {
            SetupSteps(vm)
            return@SubPage
        }
        Header(AiProvider.detect(endpoint).title.ifEmpty { endpoint }, model)
        // Locked while the AI works and while its rules wait for review, so what is shown matches what was asked.
        val editable = !running && draft == null
        val dictator = rememberDictator { spoken -> description = Dictation.append(description, spoken, AiDraft.MAX_DESCRIPTION) }
        LaunchedEffect(editable) { if (!editable) dictator.cancel() }
        ChatTextField(
            value = description,
            // A paste over the limit is cut, not ignored.
            onValueChange = { description = it.take(AiDraft.MAX_DESCRIPTION) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.draft_field)) },
            placeholder = { Text(stringResource(R.string.draft_example)) },
            supportingText = { Text(stringResource(R.string.draft_count, description.length, AiDraft.MAX_DESCRIPTION)) },
            textStyle = LocalTextStyle.current.copy(textDirection = TextDirection.Content),
            trailingIcon = if (dictator.available) {
                { MicButton(dictator, enabled = editable) }
            } else {
                null
            },
            minLines = 4,
            enabled = editable,
        )
        DictationStatus(dictator)
        if (editable && description.isBlank() && !dictator.listening) Ideas { description = it.take(AiDraft.MAX_DESCRIPTION) }
        StylePicker(tone, language, editable, onTone = { tone = it }, onLanguage = { language = it })
        when (call) {
            DraftCall.Running -> Column(
                Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
                verticalArrangement = Arrangement.spacedBy(Space.s),
            ) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Text(
                    stringResource(R.string.draft_working),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            is DraftCall.Failed -> Text(
                failureText(call.failure),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )

            DraftCall.Idle -> Unit
        }
        if (draft == null) {
            Button(
                onClick = { vm.generateDraft(description, AiDraft.Style(tone, language)) },
                // Not while listening: the words still being heard would be left out of the request.
                enabled = description.isNotBlank() && !running && !dictator.listening,
                modifier = Modifier.fillMaxWidth().heightIn(min = UiSize.touchTarget + Space.s),
            ) {
                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                Text(stringResource(if (call is DraftCall.Failed) R.string.draft_try_again else R.string.draft_generate))
            }
        } else {
            ReviewList(draft, vm)
        }
    }
}

@Composable
private fun failureText(failure: AiDraft.Failure): String = when (failure) {
    AiDraft.Failure.KEY -> stringResource(R.string.ai_test_key)
    AiDraft.Failure.MODEL_OR_ADDRESS -> stringResource(R.string.ai_test_model)
    AiDraft.Failure.LIMIT -> stringResource(R.string.ai_test_limit)
    AiDraft.Failure.SERVER -> stringResource(R.string.ai_test_server)
    AiDraft.Failure.OFFLINE -> stringResource(R.string.draft_failed_offline)
    AiDraft.Failure.READ -> stringResource(R.string.draft_failed_read)
    AiDraft.Failure.EMPTY -> stringResource(R.string.draft_failed_empty)
    AiDraft.Failure.PROBLEMS -> stringResource(R.string.draft_failed_problems)
    AiDraft.Failure.TOO_MANY -> pluralStringResource(R.plurals.draft_failed_too_many, Rule.MAX_RULES, Rule.MAX_RULES)
}

/** The rules the AI made, for review. Follow-ups sit under their parent; each card can be dropped. */
@Composable
private fun ReviewList(draft: List<Rule>, vm: AppViewModel) {
    val top = RuleTree.children(draft, null)
    Text(
        pluralStringResource(R.plurals.draft_review_title, draft.size, draft.size),
        Modifier.padding(top = Space.s).semantics { heading() },
        style = MaterialTheme.typography.titleMedium,
    )
    Hint(stringResource(R.string.draft_review_note))
    top.forEach { rule -> DraftCard(draft, rule, depth = 0, vm = vm) }
    Button(onClick = vm::saveDraft, modifier = Modifier.fillMaxWidth().padding(top = Space.s)) {
        Text(pluralStringResource(R.plurals.draft_add, draft.size, draft.size))
    }
    TextButton(onClick = vm::dismissDraft, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.draft_discard))
    }
}

/** One drafted rule the way it will behave: trigger, who, when, timing and every reply, then its follow-ups. */
@Composable
private fun DraftCard(draft: List<Rule>, rule: Rule, depth: Int, vm: AppViewModel) {
    val title = ruleTitle(rule)
    Row(Modifier.fillMaxWidth().padding(start = Space.l * depth)) {
        if (depth > 0) {
            Icon(
                Icons.AutoMirrored.Outlined.Reply,
                contentDescription = stringResource(R.string.follow_up),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = Space.l, end = Space.xs).size(UiSize.iconM),
            )
        }
        CardSurface(Modifier.weight(1f)) {
            Column(Modifier.padding(Space.l), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHighest, modifier = Modifier.size(UiSize.avatar)) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                triggerInfo(rule).icon(), contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(UiSize.iconM),
                            )
                        }
                    }
                    Spacer(Modifier.width(Space.m))
                    Text(
                        title,
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    IconButton(onClick = { vm.removeDraftRule(rule.id) }) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = stringResource(R.string.draft_remove_rule, title))
                    }
                }
                if (rule.kind == TriggerKind.TEXT && rule.trigger.isNotBlank()) TriggerLine(rule)
                DraftDetail(Icons.Outlined.Groups, whoSummary(rule))
                DraftDetail(Icons.Outlined.Schedule, ruleWhenSummary(rule))
                if (rule.delayMax > 0) DraftDetail(Icons.Outlined.HourglassEmpty, delaySummary(rule))
                if (rule.once || rule.pauseMinutes > 0 || rule.pauseUntil >= 0) DraftDetail(Icons.Outlined.Timer, rulePauseSummary(rule))
                if (rule.chance < Rule.MAX_CHANCE || rule.notify || rule.label.isNotBlank() || rule.apps.isNotEmpty()) {
                    DraftDetail(Icons.Outlined.Tune, moreSummary(rule))
                }
                Replies(rule)
            }
        }
    }
    RuleTree.children(draft, rule.id).forEach { DraftCard(draft, it, depth = depth + 1, vm = vm) }
}

/** Every reply as a chat bubble, so the user reads exactly what would be sent. */
@Composable
private fun Replies(rule: Rule) {
    if (rule.silent) {
        DraftDetail(Icons.Outlined.NotificationsOff, stringResource(R.string.silent_summary))
        return
    }
    val replies = rule.replies.filter { it.isNotBlank() }
    if (replies.size > 1 && rule.replyMode == ReplyMode.RANDOM) {
        DraftDetail(Icons.Outlined.Shuffle, stringResource(R.string.send_random))
    }
    replies.forEach { reply ->
        Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.secondaryContainer) {
            Text(
                formattedHighlighted(reply, ""),
                Modifier.padding(horizontal = Space.m, vertical = Space.s),
                style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Content),
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
    }
}

/** How a drafted rule matches: the match type the AI chose, then each keyword as a pill, or the pattern as written. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TriggerLine(rule: Rule) {
    Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
        Row(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalAlignment = Alignment.CenterVertically) {
            Icon(rule.matchType.icon(), contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(UiSize.iconS))
            Text(stringResource(rule.matchType.label()), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.tertiary)
        }
        val words = if (rule.matchType == MatchType.REGEX) listOf(rule.trigger) else RuleEngine.keywords(rule.trigger)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.xs), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
            words.take(MAX_PILLS).forEach { word ->
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.tertiaryContainer) {
                    Text(
                        word,
                        Modifier.padding(horizontal = Space.m, vertical = Space.xs),
                        style = MaterialTheme.typography.labelLarge.copy(
                            textDirection = TextDirection.Content,
                            fontFamily = if (rule.matchType == MatchType.REGEX) FontFamily.Monospace else null,
                        ),
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (words.size > MAX_PILLS) {
                Text(
                    pluralStringResource(R.plurals.draft_more_keywords, words.size - MAX_PILLS, words.size - MAX_PILLS),
                    Modifier.padding(horizontal = Space.xs, vertical = Space.xs),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Keywords shown on a review card before the rest are counted. */
private const val MAX_PILLS = 12

/** The page's opening: what it does, which provider and model answer, and what is sent. */
@Composable
private fun Header(provider: String, model: String) {
    Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Space.l), verticalArrangement = Arrangement.spacedBy(Space.m)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.m), verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary, modifier = Modifier.size(UiSize.logo)) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(UiSize.iconL),
                        )
                    }
                }
                Text(
                    stringResource(R.string.draft_intro),
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalAlignment = Alignment.Top) {
                Icon(
                    Icons.Outlined.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(UiSize.iconXs),
                )
                Text(
                    stringResource(R.string.draft_using, provider, model) + " " + stringResource(R.string.draft_privacy),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
    }
}

/** Ready-made descriptions to start from; a tap fills the field, where the user can change it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Ideas(onPick: (String) -> Unit) {
    val ideas = listOf(
        Triple(Icons.Outlined.Bedtime, R.string.draft_idea_away, R.string.draft_idea_away_text),
        Triple(Icons.AutoMirrored.Outlined.List, R.string.draft_idea_menu, R.string.draft_idea_menu_text),
        Triple(Icons.Outlined.LocalShipping, R.string.draft_idea_order, R.string.draft_idea_order_text),
        Triple(Icons.Outlined.WavingHand, R.string.draft_idea_welcome, R.string.draft_idea_welcome_text),
    )
    Text(stringResource(R.string.draft_ideas), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
        ideas.forEach { (icon, label, text) ->
            val full = stringResource(text)
            SuggestionChip(
                onClick = { onPick(full) },
                label = { Text(stringResource(label)) },
                icon = { Icon(icon, contentDescription = null, modifier = Modifier.size(SuggestionChipDefaults.IconSize)) },
            )
        }
    }
}

/** How the replies should sound and which language they are written in, with a sample of the chosen tone. */
@Composable
private fun StylePicker(
    tone: AiDraft.Tone,
    language: String?,
    enabled: Boolean,
    onTone: (AiDraft.Tone) -> Unit,
    onLanguage: (String?) -> Unit,
) {
    SectionCard(stringResource(R.string.draft_style)) {
        val tones = AiDraft.Tone.entries.map { it to stringResource(it.label()) }
        ChipRow(tones, isSelected = { it == tone }, onClick = { if (enabled) onTone(it) })
        if (tone != AiDraft.Tone.AUTO) {
            Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.secondaryContainer) {
                Text(
                    stringResource(tone.sample()),
                    Modifier.padding(horizontal = Space.m, vertical = Space.s),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
        } else {
            Hint(stringResource(R.string.draft_tone_auto_hint))
        }
        LanguagePicker(language, enabled, onLanguage)
        Row(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalAlignment = Alignment.Top) {
            Icon(Icons.Outlined.Psychology, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(UiSize.iconS))
            Hint(stringResource(R.string.draft_matching_note))
        }
    }
}

@StringRes
private fun AiDraft.Tone.label(): Int = when (this) {
    AiDraft.Tone.AUTO -> R.string.draft_tone_auto
    AiDraft.Tone.PROFESSIONAL -> R.string.draft_tone_professional
    AiDraft.Tone.EVERYDAY -> R.string.draft_tone_everyday
    AiDraft.Tone.FRIENDLY -> R.string.draft_tone_friendly
    AiDraft.Tone.BRIEF -> R.string.draft_tone_brief
}

@StringRes
private fun AiDraft.Tone.sample(): Int = when (this) {
    AiDraft.Tone.AUTO, AiDraft.Tone.PROFESSIONAL -> R.string.draft_tone_professional_sample
    AiDraft.Tone.EVERYDAY -> R.string.draft_tone_everyday_sample
    AiDraft.Tone.FRIENDLY -> R.string.draft_tone_friendly_sample
    AiDraft.Tone.BRIEF -> R.string.draft_tone_brief_sample
}

/** The language the replies are written in: the description's own, or one from a fixed list, each named in itself. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LanguagePicker(language: String?, enabled: Boolean, onSelect: (String?) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val same = stringResource(R.string.draft_language_same)
    val display = LocalConfiguration.current.locales[0]
    val options = listOf<String?>(null) + AiDraft.LANGUAGES
    ExposedDropdownMenuBox(expanded = expanded && enabled, onExpandedChange = { expanded = it && enabled }) {
        ChatTextField(
            value = language?.let { languageName(it, display) } ?: same,
            onValueChange = {},
            modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled),
            enabled = enabled,
            readOnly = true,
            singleLine = true,
            label = { Text(stringResource(R.string.draft_language)) },
            leadingIcon = { Icon(Icons.Outlined.Translate, contentDescription = null) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
        )
        ExposedDropdownMenu(expanded = expanded && enabled, onDismissRequest = { expanded = false }) {
            options.forEach { tag ->
                val chosen = tag == language
                DropdownMenuItem(
                    text = { Text(tag?.let { languageName(it, display) } ?: same) },
                    onClick = {
                        expanded = false
                        onSelect(tag)
                    },
                    modifier = Modifier.semantics { selected = chosen },
                    trailingIcon = if (chosen) {
                        { Icon(Icons.Outlined.Check, contentDescription = null) }
                    } else {
                        null
                    },
                    contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                )
            }
        }
    }
}

/** A language as its speakers write it, with the name in the app's language beside it when they differ: "עברית · Hebrew". */
private fun languageName(tag: String, display: Locale): String {
    val locale = Locale.forLanguageTag(tag)
    val own = locale.getDisplayLanguage(locale).replaceFirstChar { it.titlecase(locale) }
    val local = locale.getDisplayLanguage(display).replaceFirstChar { it.titlecase(display) }
    return if (own == local) own else "$own · $local"
}

@Composable
private fun DraftDetail(icon: ImageVector, text: String, label: String? = null) {
    Row(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalAlignment = Alignment.Top) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(UiSize.iconS))
        Column(Modifier.weight(1f)) {
            label?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Content),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** The steps to set up an AI key, shown until one is in place. */
@Composable
private fun SetupSteps(vm: AppViewModel) {
    SectionCard(stringResource(R.string.draft_no_key_title)) {
        Text(stringResource(R.string.draft_no_key_intro), style = MaterialTheme.typography.bodyMedium)
        SetupStep(Icons.Outlined.Language, stringResource(R.string.draft_no_key_step1))
        SetupStep(Icons.Outlined.Key, stringResource(R.string.draft_no_key_step2))
        SetupStep(Icons.Outlined.Memory, stringResource(R.string.draft_no_key_step3))
        Button(onClick = { vm.openScreen(Page.AI) }, modifier = Modifier.fillMaxWidth().padding(top = Space.s)) {
            Text(stringResource(R.string.draft_no_key_open))
        }
    }
    Hint(stringResource(R.string.draft_no_key_note))
}

@Composable
private fun SetupStep(icon: ImageVector, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(Space.m), verticalAlignment = Alignment.Top) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(UiSize.iconM))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

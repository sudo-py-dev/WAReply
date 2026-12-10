// Create a rule from plain words, laid out like a chat: the user types (or says) what the replies
// should do in a message box at the bottom, their own AI provider drafts the rules, and the rules
// open on a results page of their own, shown as the chat they would produce. Nothing is saved until
// the user adds them. The description goes only to the provider the user set up, under the user's
// own key. The call itself lives in AppViewModel, and one failed answer goes back for a single fix.
package com.wareply.app.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.automirrored.outlined.Reply
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WavingHand
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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

/** The describe page: a short note on top, ideas to start from, and a message box with the style at the bottom. */
@Composable
fun DraftScreen(state: UiState, vm: AppViewModel) {
    val context = LocalContext.current
    val prefs = remember(context) { AppPrefs(context) }
    val title = stringResource(R.string.draft_title)
    // Read on every visit: the setup steps send the user to the AI page and back.
    val endpoint = prefs.aiEndpoint
    val model = prefs.aiModel
    if (!AiDraft.ready(prefs.aiKey, endpoint, model)) {
        SubPage(title, vm::back, spacing = Space.m) { SetupSteps(vm) }
        return
    }
    val request = state.draftRequest
    val call = state.draftCall
    // Locked while the AI works, so what is shown matches what was asked.
    val editable = call != DraftCall.Running
    val dictator = rememberDictator { spoken ->
        vm.editDraftRequest { it.copy(description = Dictation.append(it.description, spoken, AiDraft.MAX_DESCRIPTION)) }
    }
    LaunchedEffect(editable) { if (!editable) dictator.cancel() }
    SubPage(
        title,
        vm::back,
        spacing = Space.m,
        bottomBar = {
            Composer(
                request = request,
                editable = editable,
                retry = call is DraftCall.Failed,
                dictator = dictator,
                onEdit = vm::editDraftRequest,
                onSend = vm::generateDraft,
            )
        },
    ) {
        PrivacyNote(AiProvider.detect(endpoint).title.ifEmpty { endpoint }, model)
        AiBubble { BubbleText(stringResource(R.string.draft_intro)) }
        if (editable && request.description.isBlank() && !dictator.listening) {
            Ideas { text -> vm.editDraftRequest { it.copy(description = text.take(AiDraft.MAX_DESCRIPTION)) } }
        }
        when (call) {
            DraftCall.Running -> AiBubble(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
                BubbleText(stringResource(R.string.draft_working))
                LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = Space.s))
            }

            is DraftCall.Failed -> AiBubble(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
                Row(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalAlignment = Alignment.Top) {
                    Icon(
                        Icons.Outlined.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(UiSize.iconM),
                    )
                    Text(failureText(call.failure), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                }
            }

            DraftCall.Idle -> Unit
        }
    }
}

/** The results page: every drafted rule as the chat it would produce, with Add and Change description at the bottom. */
@Composable
fun DraftResultScreen(state: UiState, vm: AppViewModel) {
    // Empty only while this page animates away after the rules were saved or dropped.
    val draft = state.pendingDraft.orEmpty()
    val failure = (state.draftCall as? DraftCall.Failed)?.failure
    SubPage(
        pluralStringResource(R.plurals.draft_review_title, draft.size, draft.size),
        vm::back,
        spacing = Space.m,
        bottomBar = {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = Space.l, vertical = Space.s),
                horizontalArrangement = Arrangement.spacedBy(Space.s),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(onClick = vm::back, modifier = Modifier.weight(1f).heightIn(min = UiSize.touchTarget)) {
                    Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                    Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                    Text(stringResource(R.string.draft_change), textAlign = TextAlign.Center)
                }
                Button(
                    onClick = vm::saveDraft,
                    enabled = draft.isNotEmpty(),
                    modifier = Modifier.weight(1f).heightIn(min = UiSize.touchTarget),
                ) {
                    Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                    Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                    Text(pluralStringResource(R.plurals.draft_add, draft.size, draft.size), textAlign = TextAlign.Center)
                }
            }
        },
    ) {
        Hint(stringResource(R.string.draft_review_note))
        if (failure != null) {
            Text(
                failureText(failure),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        CompositionLocalProvider(LocalTonalCards provides true) {
            RuleTree.children(draft, null).forEach { rule -> DraftCard(draft, rule, depth = 0, vm = vm) }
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

/** Where the description goes, as a small centered note at the top of the chat. */
@Composable
private fun PrivacyNote(provider: String, model: String) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Row(
                Modifier.padding(horizontal = Space.m, vertical = Space.s),
                horizontalArrangement = Arrangement.spacedBy(Space.s),
                verticalAlignment = Alignment.Top,
            ) {
                Icon(Icons.Outlined.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(UiSize.iconXs))
                Text(
                    stringResource(R.string.draft_using, provider, model) + " " + stringResource(R.string.draft_privacy),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** A message from the AI: its avatar and a bubble on the start side. */
@Composable
private fun AiBubble(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Row(modifier.fillMaxWidth().padding(end = BUBBLE_INSET), horizontalArrangement = Arrangement.spacedBy(Space.s), verticalAlignment = Alignment.Top) {
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(UiSize.avatar)) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(UiSize.iconS),
                )
            }
        }
        Surface(shape = incomingShape, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(Modifier.padding(horizontal = Space.m, vertical = Space.s), content = content)
        }
    }
}

@Composable
private fun BubbleText(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Content))
}

/** The bottom bar: reply style and language, then the description box with a microphone and the send button. */
@Composable
private fun Composer(
    request: DraftRequest,
    editable: Boolean,
    retry: Boolean,
    dictator: Dictator,
    onEdit: ((DraftRequest) -> DraftRequest) -> Unit,
    onSend: () -> Unit,
) {
    val description = request.description
    Column(Modifier.fillMaxWidth().padding(horizontal = Space.s, vertical = Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
        DictationStatus(dictator)
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = Space.xs), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            ToneChip(request.style.tone, editable) { tone -> onEdit { it.copy(style = it.style.copy(tone = tone)) } }
            LanguageChip(request.style.language, editable) { language -> onEdit { it.copy(style = it.style.copy(language = language)) } }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalAlignment = Alignment.Bottom) {
            TextField(
                value = description,
                // A paste over the limit is cut, not ignored.
                onValueChange = { text -> onEdit { it.copy(description = text.take(AiDraft.MAX_DESCRIPTION)) } },
                modifier = Modifier.weight(1f),
                enabled = editable,
                placeholder = { Text(stringResource(R.string.draft_field)) },
                textStyle = LocalTextStyle.current.copy(textDirection = TextDirection.Content),
                trailingIcon = if (dictator.available) {
                    { MicButton(dictator, enabled = editable) }
                } else {
                    null
                },
                maxLines = COMPOSER_MAX_LINES,
                shape = MaterialTheme.shapes.extraLarge,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    disabledIndicatorColor = Color.Transparent,
                ),
            )
            FilledIconButton(
                onClick = onSend,
                // Not while listening: the words still being heard would be left out of the request.
                enabled = editable && description.isNotBlank() && !dictator.listening,
                modifier = Modifier.size(UiSize.touchTarget + Space.s),
            ) {
                Icon(
                    Icons.Outlined.AutoAwesome,
                    contentDescription = stringResource(if (retry) R.string.draft_try_again else R.string.draft_generate),
                )
            }
        }
        if (description.length > AiDraft.MAX_DESCRIPTION * COUNT_FROM / 100) {
            Text(
                stringResource(R.string.draft_count, description.length, AiDraft.MAX_DESCRIPTION),
                Modifier.fillMaxWidth().padding(horizontal = Space.l),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
            )
        }
    }
}

/** The reply style, as a chip that opens the styles with a sample reply under each. */
@Composable
private fun ToneChip(tone: AiDraft.Tone, enabled: Boolean, onSelect: (AiDraft.Tone) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val heading = stringResource(R.string.draft_style)
    val label = stringResource(tone.label())
    Box {
        AssistChip(
            onClick = { expanded = true },
            label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            enabled = enabled,
            modifier = Modifier.semantics { contentDescription = "$heading: $label" },
            leadingIcon = { Icon(Icons.Outlined.Palette, contentDescription = null, modifier = Modifier.size(AssistChipDefaults.IconSize)) },
            trailingIcon = { Icon(Icons.Outlined.ArrowDropDown, contentDescription = null, modifier = Modifier.size(AssistChipDefaults.IconSize)) },
        )
        DropdownMenu(expanded = expanded && enabled, onDismissRequest = { expanded = false }) {
            MenuHeading(heading)
            AiDraft.Tone.entries.forEach { option ->
                val sample = option.sample()
                ChoiceItem(
                    chosen = option == tone,
                    text = stringResource(option.label()),
                    supporting = sample?.let { stringResource(it) },
                ) {
                    expanded = false
                    onSelect(option)
                }
            }
        }
    }
}

/** The language the replies are written in: the description's own, or one from a fixed list, each named in itself. */
@Composable
private fun LanguageChip(language: String?, enabled: Boolean, onSelect: (String?) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val heading = stringResource(R.string.draft_language)
    val same = stringResource(R.string.draft_language_same)
    val display = LocalConfiguration.current.locales[0]
    val label = language?.let { languageName(it, display) } ?: same
    Box {
        AssistChip(
            onClick = { expanded = true },
            label = { Text(label, Modifier.widthIn(max = CHIP_MAX_WIDTH), maxLines = 1, overflow = TextOverflow.Ellipsis) },
            enabled = enabled,
            modifier = Modifier.semantics { contentDescription = "$heading: $label" },
            leadingIcon = { Icon(Icons.Outlined.Translate, contentDescription = null, modifier = Modifier.size(AssistChipDefaults.IconSize)) },
            trailingIcon = { Icon(Icons.Outlined.ArrowDropDown, contentDescription = null, modifier = Modifier.size(AssistChipDefaults.IconSize)) },
        )
        DropdownMenu(expanded = expanded && enabled, onDismissRequest = { expanded = false }) {
            MenuHeading(heading)
            (listOf<String?>(null) + AiDraft.LANGUAGES).forEach { tag ->
                ChoiceItem(chosen = tag == language, text = tag?.let { languageName(it, display) } ?: same, supporting = null) {
                    expanded = false
                    onSelect(tag)
                }
            }
        }
    }
}

@Composable
private fun MenuHeading(text: String) {
    Text(
        text,
        Modifier.padding(horizontal = Space.l, vertical = Space.s).semantics { heading() },
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun ChoiceItem(chosen: Boolean, text: String, supporting: String?, onClick: () -> Unit) {
    DropdownMenuItem(
        text = {
            Column(Modifier.widthIn(max = MENU_TEXT_MAX_WIDTH)) {
                Text(text)
                supporting?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        },
        onClick = onClick,
        modifier = Modifier.semantics { selected = chosen },
        trailingIcon = if (chosen) {
            { Icon(Icons.Outlined.Check, contentDescription = null) }
        } else {
            null
        },
    )
}

@StringRes
private fun AiDraft.Tone.label(): Int = when (this) {
    AiDraft.Tone.AUTO -> R.string.draft_tone_auto
    AiDraft.Tone.PROFESSIONAL -> R.string.draft_tone_professional
    AiDraft.Tone.EVERYDAY -> R.string.draft_tone_everyday
    AiDraft.Tone.FRIENDLY -> R.string.draft_tone_friendly
    AiDraft.Tone.BRIEF -> R.string.draft_tone_brief
}

/** A sample reply in this tone; none for matching the description, which has no fixed sound. */
@StringRes
private fun AiDraft.Tone.sample(): Int? = when (this) {
    AiDraft.Tone.AUTO -> null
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

/** Ready-made descriptions to start from; a tap fills the message box, where the user can change it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Ideas(onPick: (String) -> Unit) {
    val ideas = listOf(
        Triple(Icons.Outlined.Bedtime, R.string.draft_idea_away, R.string.draft_idea_away_text),
        Triple(Icons.AutoMirrored.Outlined.List, R.string.draft_idea_menu, R.string.draft_idea_menu_text),
        Triple(Icons.Outlined.LocalShipping, R.string.draft_idea_order, R.string.draft_idea_order_text),
        Triple(Icons.Outlined.WavingHand, R.string.draft_idea_welcome, R.string.draft_idea_welcome_text),
    )
    Column(Modifier.padding(start = UiSize.avatar + Space.s), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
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
}

/** One drafted rule as it will behave: what the person sends, what goes back, then who, when and timing, and its follow-ups. */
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
                    Text(
                        title,
                        Modifier.weight(1f).semantics { heading() },
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    IconButton(onClick = { vm.removeDraftRule(rule.id) }) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = stringResource(R.string.draft_remove_rule, title))
                    }
                }
                Incoming(rule)
                Replies(rule)
                DraftDetail(Icons.Outlined.Groups, whoSummary(rule))
                DraftDetail(Icons.Outlined.Schedule, ruleWhenSummary(rule))
                if (rule.delayMax > 0) DraftDetail(Icons.Outlined.HourglassEmpty, delaySummary(rule))
                if (rule.once || rule.pauseMinutes > 0 || rule.pauseUntil >= 0) DraftDetail(Icons.Outlined.Timer, rulePauseSummary(rule))
                if (rule.chance < Rule.MAX_CHANCE || rule.notify || rule.label.isNotBlank() || rule.apps.isNotEmpty()) {
                    DraftDetail(Icons.Outlined.Tune, moreSummary(rule))
                }
            }
        }
    }
    RuleTree.children(draft, rule.id).forEach { DraftCard(draft, it, depth = depth + 1, vm = vm) }
}

/** What the person sends, as an incoming bubble: the keywords or pattern, or which messages for the other triggers. */
@Composable
private fun Incoming(rule: Rule) {
    Row(Modifier.fillMaxWidth().padding(end = BUBBLE_INSET)) {
        Surface(shape = incomingShape, color = MaterialTheme.colorScheme.surfaceContainerHighest) {
            Box(Modifier.padding(horizontal = Space.m, vertical = Space.s)) {
                when {
                    rule.kind == TriggerKind.FIRST_MESSAGE -> BubbleText(stringResource(R.string.trigger_first))
                    rule.kind == TriggerKind.TEXT && rule.trigger.isNotBlank() -> TriggerLine(rule)
                    else -> BubbleText(stringResource(R.string.trigger_any))
                }
            }
        }
    }
}

/** Every reply as an outgoing chat bubble, so the user reads exactly what would be sent. */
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
        Row(Modifier.fillMaxWidth().padding(start = BUBBLE_INSET), horizontalArrangement = Arrangement.End) {
            Surface(shape = outgoingShape, color = MaterialTheme.colorScheme.primaryContainer) {
                Text(
                    formattedHighlighted(reply, ""),
                    Modifier.padding(horizontal = Space.m, vertical = Space.s),
                    style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Content),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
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

@Composable
private fun DraftDetail(icon: ImageVector, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalAlignment = Alignment.Top) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(UiSize.iconS))
        Text(
            text,
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Content),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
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

/** Chat bubble corners: the corner nearest the sender is sharp, as in a chat app. Start and end follow the layout direction. */
private val incomingShape = RoundedCornerShape(topStart = 4.dp, topEnd = 16.dp, bottomEnd = 16.dp, bottomStart = 16.dp)
private val outgoingShape = RoundedCornerShape(topStart = 16.dp, topEnd = 4.dp, bottomEnd = 16.dp, bottomStart = 16.dp)

/** The free space on the far side of a bubble, so incoming and outgoing bubbles read apart. */
private val BUBBLE_INSET = 48.dp

/** Keywords shown on a review card before the rest are counted. */
private const val MAX_PILLS = 12

/** The message box grows to this many lines, then scrolls. */
private const val COMPOSER_MAX_LINES = 6

/** The character count shows from this share of the limit, in percent. */
private const val COUNT_FROM = 80

private val CHIP_MAX_WIDTH = 200.dp
private val MENU_TEXT_MAX_WIDTH = 280.dp

// Step 1 of the rule editor: which messages the rule answers, with a place to try one.
@file:OptIn(ExperimentalMaterial3Api::class)

package com.wareply.app.ui.editor

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.LastPage
import androidx.compose.material.icons.automirrored.outlined.ShortText
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Adjust
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FindInPage
import androidx.compose.material.icons.outlined.Functions
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.PauseCircle
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Spellcheck
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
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
import com.wareply.app.rules.Rule
import com.wareply.app.rules.RuleEngine
import com.wareply.app.rules.RuleProblem
import com.wareply.app.rules.TriggerKind
import com.wareply.app.ui.components.ChatSlider
import com.wareply.app.ui.components.ChatTextField
import com.wareply.app.ui.components.FieldIconButton
import com.wareply.app.ui.components.Hint
import com.wareply.app.ui.components.HintRow
import com.wareply.app.ui.components.MatchTypeSheet
import com.wareply.app.ui.components.PhraseDialog
import com.wareply.app.ui.components.PhraseList
import com.wareply.app.ui.components.Segmented
import com.wareply.app.ui.components.description
import com.wareply.app.ui.components.label
import com.wareply.app.ui.theme.Accent
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
import kotlin.math.roundToInt

@Composable
private fun SimilarityControl(rule: Rule, change: ((Rule) -> Rule) -> Unit) {
    val similarityLabel = stringResource(R.string.similarity_value, rule.similarity)
    Text(similarityLabel, style = MaterialTheme.typography.titleSmall)
    val slider = rememberSliderState(
        rule.similarity.toFloat(),
        steps = (Rule.MAX_SIMILARITY - Rule.MIN_SIMILARITY) / 5 - 1,
        trackRange = Rule.MIN_SIMILARITY.toFloat()..Rule.MAX_SIMILARITY.toFloat(),
    )
    LaunchedEffect(rule.similarity) { slider.value = rule.similarity.toFloat() }
    ChatSlider(
        state = slider,
        onValueChange = { value ->
            slider.value = value
            change { it.copy(similarity = value.roundToInt()) }
        },
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = similarityLabel },
    )
    Hint(stringResource(R.string.similarity_info))
}

@Composable
private fun RegexField(rule: Rule, error: Int?, change: ((Rule) -> Rule) -> Unit) {
    ChatTextField(
        value = rule.trigger,
        onValueChange = { text -> if (text.length <= Rule.MAX_TRIGGER) change { it.copy(trigger = text) } },
        modifier = Modifier.fillMaxWidth(),
        placeholder = { Text(stringResource(R.string.trigger_regex_example)) },
        label = { Text(stringResource(R.string.pattern)) },
        isError = error != null,
        supportingText = { Text(stringResource(error ?: rule.matchType.description())) },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None),
        singleLine = true,
    )
}

@Composable
internal fun TriggerStep(rule: Rule, problems: List<RuleProblem>, change: ((Rule) -> Rule) -> Unit) {
    var picking by rememberSaveable { mutableStateOf(false) }
    var testing by rememberSaveable { mutableStateOf(false) }
    var sample by rememberSaveable { mutableStateOf("") }
    val testFocus = remember { FocusRequester() }
    val matchLabel = stringResource(rule.matchType.label())
    val matchDescription = stringResource(R.string.match_mode, matchLabel)
    EditorStep(
        1, stringResource(R.string.step_trigger),
        action = { if (rule.kind == TriggerKind.TEXT) StepPill(matchLabel, matchDescription) { picking = true } },
    ) {
        Segmented(
            buildList {
                add(TriggerKind.ANY to stringResource(R.string.trigger_any))
                add(TriggerKind.TEXT to stringResource(R.string.trigger_text))
                // A follow-up always answers an ongoing chat, so "first message" never applies.
                if (!rule.isFollowUp) add(TriggerKind.FIRST_MESSAGE to stringResource(R.string.trigger_first))
            },
            rule.kind,
        ) { kind -> change { it.copy(kind = kind) } }
        val stepTitle = stringResource(R.string.step_trigger)
        when (rule.kind) {
            TriggerKind.ANY -> HintRow(stringResource(R.string.trigger_any_info), stepTitle, stringResource(R.string.trigger_any_help))

            TriggerKind.FIRST_MESSAGE -> HintRow(stringResource(R.string.trigger_first_info), stepTitle, stringResource(R.string.trigger_first_help))

            TriggerKind.TEXT -> {
                val error = when {
                    RuleProblem.TRIGGER_REQUIRED in problems -> R.string.trigger_required
                    RuleProblem.TRIGGER_INVALID in problems -> R.string.trigger_invalid
                    else -> null
                }
                if (rule.matchType == MatchType.REGEX) {
                    RegexField(rule, error, change)
                } else {
                    HintRow(stringResource(rule.matchType.description()), stepTitle, stringResource(R.string.trigger_text_help))
                    RulePhraseList(rule.trigger) { trigger -> change { it.copy(trigger = trigger) } }
                    if (error != null) {
                        Text(stringResource(error), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                if (rule.trigger.isNotBlank() && !testing) {
                    TextButton(onClick = { testing = true }) {
                        Icon(Icons.Outlined.Science, contentDescription = null, modifier = Modifier.size(UiSize.iconS))
                        Spacer(Modifier.width(Space.s))
                        Text(stringResource(R.string.test_title))
                    }
                }
                if (testing) {
                    LaunchedEffect(Unit) { testFocus.requestFocus() }
                    TriggerTest(rule, sample, { if (it.length <= Rule.MAX_MESSAGE) sample = it }, Modifier.focusRequester(testFocus)) {
                        testing = false
                        sample = ""
                    }
                }
                if (rule.matchType == MatchType.SIMILAR) SimilarityControl(rule, change)
            }
        }
    }
    if (picking) {
        MatchTypeSheet(rule.matchType, onDismiss = { picking = false }) { type ->
            change { it.copy(matchType = type) }
            picking = false
        }
    }
}

@Composable
private fun RulePhraseList(trigger: String, onChange: (String) -> Unit) {
    val entries = remember(trigger) { RuleEngine.keywords(trigger) }
    var editing by rememberSaveable { mutableStateOf<Int?>(null) }
    PhraseList(
        entries, R.string.rule_phrases_empty, canAdd = true,
        onAdd = { editing = entries.size },
        onEdit = { editing = it },
        onRemove = { index -> onChange(entries.filterIndexed { position, _ -> position != index }.joinToString("\n")) },
    )
    editing?.let { index ->
        fun updated(phrase: String): String = entries.toMutableList().apply {
            if (index in indices) set(index, phrase) else add(phrase)
        }.joinToString("\n")
        PhraseDialog(
            entries.getOrNull(index).orEmpty(), Rule.MAX_TRIGGER, onDismiss = { editing = null },
            errorFor = { phrase ->
                when {
                    ',' in phrase -> R.string.rule_phrase_comma
                    RuleEngine.normalize(phrase).isBlank() -> R.string.phrase_required
                    updated(phrase).length > Rule.MAX_TRIGGER -> R.string.rule_phrases_limit
                    else -> null
                }
            },
            onSave = { phrase ->
                onChange(updated(phrase))
                editing = null
            },
        )
    }
}

/** A scratch message checked live against the rule's keywords; nothing typed here is saved. */
@Composable
private fun TriggerTest(rule: Rule, sample: String, onSample: (String) -> Unit, modifier: Modifier, onClose: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val result = if (sample.isBlank()) null else RuleEngine.matchesText(rule, sample)
    val score = if (sample.isBlank()) null else RuleEngine.closestSimilarity(rule, sample)
    ChatTextField(
        value = sample,
        onValueChange = onSample,
        modifier = modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.try_message)) },
        placeholder = { Text(stringResource(R.string.try_message_placeholder)) },
        singleLine = true,
        leadingIcon = { Icon(Icons.Outlined.Science, contentDescription = null) },
        trailingIcon = { FieldIconButton(Icons.Outlined.Close, stringResource(R.string.close_test), onClick = onClose) },
        isError = result == MatchResult.INVALID,
        supportingText = result?.let {
            {
                val matched = it == MatchResult.MATCH
                Row(
                    Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Space.xs),
                ) {
                    Icon(
                        if (matched) Icons.Outlined.CheckCircle else Icons.Outlined.Cancel,
                        contentDescription = null,
                        modifier = Modifier.size(UiSize.iconXs),
                        tint = if (matched) colors.primary else LocalContentColor.current,
                    )
                    Text(
                        stringResource(
                            when (it) {
                                MatchResult.MATCH -> R.string.matched
                                MatchResult.NO_MATCH -> R.string.no_match
                                MatchResult.INVALID -> R.string.trigger_invalid
                            },
                        ),
                        color = if (matched) colors.primary else Color.Unspecified,
                    )
                    if (score != null) {
                        val needed = rule.similarity.coerceIn(Rule.MIN_SIMILARITY, Rule.MAX_SIMILARITY)
                        Text(stringResource(R.string.similarity_score, score, needed))
                    }
                }
            }
        },
    )
}

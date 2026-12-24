// Create a rule from plain words, laid out like a chat: the user types (or says) what the replies
// should do in a message box at the bottom, their own AI provider drafts the rules, and the rules
// open on a results page of their own, shown as the chat they would produce. Nothing is saved until
// the user adds them. The description goes only to the provider the user set up, under the user's
// own key. The call itself lives in AppViewModel, and one failed answer goes back for a single fix.
package com.wareply.app.ui.draft

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.delete
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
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
import androidx.compose.material.icons.outlined.Mic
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.wareply.app.R
import com.wareply.app.rules.MatchType
import com.wareply.app.rules.ReplyMode
import com.wareply.app.rules.Rule
import com.wareply.app.rules.RuleEngine
import com.wareply.app.rules.RuleTree
import com.wareply.app.rules.TriggerKind
import com.wareply.app.ui.AppViewModel
import com.wareply.app.ui.DraftCall
import com.wareply.app.ui.Page
import com.wareply.app.ui.UiState
import com.wareply.app.ui.components.Hint
import com.wareply.app.ui.components.InfoRow
import com.wareply.app.ui.components.SectionCard
import com.wareply.app.ui.components.SubPage
import com.wareply.app.ui.theme.BubbleShape
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
import com.wareply.app.web.AiDraft
import com.wareply.app.web.AiPrefs
import com.wareply.app.web.AiProvider
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

/** The describe page: a short note on top, ideas to start from, and a message box with the style at the bottom. */
@Composable
fun DraftScreen(state: UiState, vm: AppViewModel) {
    val context = LocalContext.current
    val prefs = remember(context) { AiPrefs(context) }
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
    // The message box's own text is the one source while the page is open: typing, an idea and dictation all
    // change it, and the page state follows. Never the other way round, so a fast typist never loses a letter.
    val field = key(request.history) { rememberTextFieldState(request.description) }
    LaunchedEffect(field) { snapshotFlow { field.text.toString() }.collect { text -> vm.editDraftRequest { it.copy(description = text) } } }
    val dictator = rememberDictator { spoken ->
        field.setTextAndPlaceCursorAtEnd(Dictation.append(field.text.toString(), spoken, AiDraft.MAX_DESCRIPTION))
    }
    LaunchedEffect(editable) { if (!editable) dictator.cancel() }
    val description = field.text.toString()
    val latestMessage = remember { BringIntoViewRequester() }
    SubPage(
        title,
        vm::back,
        spacing = Space.m,
        bottomBar = {
            Composer(
                field = field,
                style = request.style,
                editable = editable,
                retry = call is DraftCall.Failed,
                answering = request.history.isNotEmpty(),
                dictator = dictator,
                onStyle = { style -> vm.editDraftRequest { it.copy(style = style) } },
                onSend = {
                    // The page state follows the box a frame later; a tap right after typing sends what is in the box.
                    vm.editDraftRequest { it.copy(description = field.text.toString()) }
                    vm.generateDraft()
                },
            )
        },
    ) {
        PrivacyNote(AiProvider.detect(endpoint).title.ifEmpty { endpoint }, model)
        AiBubble { BubbleText(stringResource(R.string.draft_intro)) }
        // Slides open and shut, so the chat below does not jump when the box is filled or cleared.
        AnimatedVisibility(
            visible = request.history.isEmpty() && editable && description.isBlank() && !dictator.listening,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            Ideas { text -> field.setTextAndPlaceCursorAtEnd(text.take(AiDraft.MAX_DESCRIPTION)) }
        }
        request.history.forEach { exchange ->
            OutgoingBubble(AnnotatedString(exchange.message))
            AiBubble(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) { BubbleText(exchange.question) }
        }
        if (request.history.isNotEmpty() && editable) {
            TextButton(onClick = vm::editOriginalDraftDescription) {
                Text(stringResource(R.string.draft_edit_description))
            }
        }
        when (call) {
            DraftCall.Running -> {
                // What was sent, as the user's own message; the box below is locked until the answer comes.
                OutgoingBubble(AnnotatedString(description))
                // The AI "typing", as in a chat app, with how long it may take in small text under the bubble.
                val working = stringResource(R.string.draft_working)
                Column(
                    Modifier.clearAndSetSemantics {
                        contentDescription = working
                        liveRegion = LiveRegionMode.Polite
                    },
                    verticalArrangement = Arrangement.spacedBy(Space.xs),
                ) {
                    AiBubble { TypingDots() }
                    Text(
                        working,
                        Modifier.padding(start = UiSize.avatar + Space.s),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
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
        Spacer(Modifier.height(UiSize.hairline).bringIntoViewRequester(latestMessage))
        LaunchedEffect(call, request.history) {
            if (call != DraftCall.Idle || request.history.isNotEmpty()) latestMessage.bringIntoView()
        }
    }
}

@Composable
internal fun failureText(failure: AiDraft.Failure): String = when (failure) {
    AiDraft.Failure.KEY -> stringResource(R.string.ai_test_key)
    AiDraft.Failure.MODEL_OR_ADDRESS -> stringResource(R.string.ai_test_model)
    AiDraft.Failure.LIMIT -> stringResource(R.string.ai_test_limit)
    AiDraft.Failure.SERVER -> stringResource(R.string.ai_test_server)
    AiDraft.Failure.OFFLINE -> stringResource(R.string.draft_failed_offline)
    AiDraft.Failure.READ -> stringResource(R.string.draft_failed_read)
    AiDraft.Failure.EMPTY -> stringResource(R.string.draft_failed_empty)
    AiDraft.Failure.PROBLEMS -> stringResource(R.string.draft_failed_problems)
    AiDraft.Failure.INCOMPLETE_MENU -> stringResource(R.string.draft_incomplete_menu)
    AiDraft.Failure.TOO_MANY -> pluralStringResource(R.plurals.draft_failed_too_many, Rule.MAX_RULES, Rule.MAX_RULES)
}

/** Where the description goes: a small, quiet note centered at the top of the chat, set apart from the bubbles. */
@Composable
private fun PrivacyNote(provider: String, model: String) {
    Box(Modifier.fillMaxWidth().padding(horizontal = Space.xl), contentAlignment = Alignment.Center) {
        Surface(
            shape = MaterialTheme.shapes.small,
            color = Color.Transparent,
            border = BorderStroke(Dp.Hairline, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Row(
                Modifier.padding(horizontal = Space.m, vertical = Space.xs),
                horizontalArrangement = Arrangement.spacedBy(Space.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(UiSize.iconXs))
                Text(
                    stringResource(R.string.draft_using, provider, model) + " " + stringResource(R.string.draft_privacy),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** The steps to set up an AI key, shown until one is in place. */
@Composable
private fun SetupSteps(vm: AppViewModel) {
    SectionCard(stringResource(R.string.draft_no_key_title)) {
        Text(stringResource(R.string.draft_no_key_intro), style = MaterialTheme.typography.bodyMedium)
        InfoRow(Icons.Outlined.Language, stringResource(R.string.draft_no_key_step1))
        InfoRow(Icons.Outlined.Key, stringResource(R.string.draft_no_key_step2))
        InfoRow(Icons.Outlined.Memory, stringResource(R.string.draft_no_key_step3))
        Button(onClick = { vm.openScreen(Page.AI) }, modifier = Modifier.fillMaxWidth().padding(top = Space.s)) {
            Text(stringResource(R.string.draft_no_key_open))
        }
    }
    Hint(stringResource(R.string.draft_no_key_note))
}

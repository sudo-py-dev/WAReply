// Create a rule from plain words, laid out like a chat: the user types (or says) what the replies
// should do in a message box at the bottom, their own AI provider drafts the rules, and the rules
// open on a results page of their own, shown as the chat they would produce. Nothing is saved until
// the user adds them. The description goes only to the provider the user set up, under the user's
// own key. The call itself lives in AppViewModel, and one failed answer goes back for a single fix.
package com.wareply.app.ui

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
import kotlin.math.PI
import kotlin.math.sin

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
        Spacer(Modifier.height(1.dp).bringIntoViewRequester(latestMessage))
        LaunchedEffect(call, request.history) {
            if (call != DraftCall.Idle || request.history.isNotEmpty()) latestMessage.bringIntoView()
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
            BottomStrip {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = Space.s),
                    horizontalArrangement = Arrangement.spacedBy(Space.s),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Same height side by side: the plain action beside the main one.
                    val height = Modifier.heightIn(min = UiSize.touchTarget + Space.s)
                    OutlinedButton(onClick = vm::back, modifier = Modifier.weight(1f).then(height)) {
                        Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                        Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                        Text(stringResource(R.string.draft_change), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Button(onClick = vm::saveDraft, enabled = draft.isNotEmpty(), modifier = Modifier.weight(1f).then(height)) {
                        Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                        Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                        Text(pluralStringResource(R.plurals.draft_add, draft.size, draft.size), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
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

/** A sent message, the user's description or a reply a rule would send, on the end side with free space before it. */
@Composable
internal fun OutgoingBubble(text: AnnotatedString) {
    Row(Modifier.fillMaxWidth().padding(start = BUBBLE_INSET), horizontalArrangement = Arrangement.End) {
        Surface(shape = outgoingShape, color = MaterialTheme.colorScheme.primaryContainer) {
            Text(
                text,
                Modifier.padding(horizontal = Space.m, vertical = Space.s),
                style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Content),
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

/** A bar pinned under the page, set apart like a chat's input bar: its own tone and a thin line on top. Used by the AI pages and the rule wizard. */
@Composable
internal fun BottomStrip(content: @Composable ColumnScope.() -> Unit) {
    // The tone reaches the screen's bottom edge, under the gesture bar; the controls stay above it and the keyboard.
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Column(
                Modifier.windowInsetsPadding(BarInsets).widthIn(max = UiSize.contentMaxWidth).fillMaxWidth().padding(Space.s),
                verticalArrangement = Arrangement.spacedBy(Space.s),
                content = content,
            )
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

/** Three dots that rise and fade in turn, like the "typing" bubble in a chat app. */
@Composable
private fun TypingDots() {
    val time by rememberInfiniteTransition(label = "typing").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(TYPING_CYCLE_MILLIS, easing = LinearEasing)),
        label = "typing cycle",
    )
    val lift = with(LocalDensity.current) { TYPING_LIFT.toPx() }
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier.height(TYPING_HEIGHT).padding(horizontal = Space.xxs),
        horizontalArrangement = Arrangement.spacedBy(TYPING_GAP),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(TYPING_DOTS) { index ->
            val bounce = typingBounce(time, index)
            Box(
                Modifier.size(TYPING_DOT)
                    .graphicsLayer {
                        translationY = -lift * bounce
                        alpha = TYPING_REST_ALPHA + (1f - TYPING_REST_ALPHA) * bounce
                    }
                    .background(color, CircleShape),
            )
        }
    }
}

/** How high dot [index] is at [time] (0 to 1 through a cycle): 0 at rest, 1 at the top. Each dot starts a little later. */
internal fun typingBounce(time: Float, index: Int): Float {
    val phase = ((time - index * TYPING_STAGGER) % 1f + 1f) % 1f
    return if (phase < TYPING_RISE) sin(phase / TYPING_RISE * PI.toFloat()) else 0f
}

private const val TYPING_DOTS = 3
private const val TYPING_CYCLE_MILLIS = 1200
private const val TYPING_STAGGER = 0.15f
private const val TYPING_RISE = 0.5f
private const val TYPING_REST_ALPHA = 0.4f
private val TYPING_DOT = 8.dp
private val TYPING_GAP = 5.dp
private val TYPING_LIFT = 4.dp
private val TYPING_HEIGHT = 24.dp

@Composable
private fun BubbleText(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Content))
}

/** The bottom bar: reply style and language, then the message box and its round button, as in a chat app. */
@Composable
private fun Composer(
    field: TextFieldState,
    style: AiDraft.Style,
    editable: Boolean,
    retry: Boolean,
    answering: Boolean,
    dictator: Dictator,
    onStyle: (AiDraft.Style) -> Unit,
    onSend: () -> Unit,
) {
    val description = field.text.toString()
    BottomStrip {
        DictationProblem(dictator)
        if (dictator.listening) ListeningNote()
        // The two choices share the row, so neither is cut off at the edge.
        Row(Modifier.fillMaxWidth().padding(horizontal = Space.xs), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            ToneChip(style.tone, editable, Modifier.weight(1f)) { onStyle(style.copy(tone = it)) }
            LanguageChip(style.language, editable, Modifier.weight(1f)) { onStyle(style.copy(language = it)) }
        }
        val listen = rememberListen(dictator)
        // A round box for the message and one round button beside it, both on the bottom line as the box grows.
        Row(horizontalArrangement = Arrangement.spacedBy(Space.xs), verticalAlignment = Alignment.Bottom) {
            Surface(
                shape = RoundedCornerShape(BAR_HEIGHT / 2),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier.weight(1f).heightIn(min = BAR_HEIGHT),
            ) {
                if (dictator.listening) {
                    ListeningBar(dictator, Modifier.heightIn(min = BAR_HEIGHT))
                } else {
                    // Once there is text, the microphone moves into the box, to add more by voice.
                    MessageField(field, editable, answering, onMic = if (dictator.available && description.isNotBlank()) listen else null)
                }
            }
            val action = barAction(running = !editable, listening = dictator.listening, empty = description.isBlank(), canListen = dictator.available)
            ActionButton(action, retry, answering, enabled = action != BarAction.SEND || description.isNotBlank()) {
                when (action) {
                    BarAction.LISTEN -> listen()
                    BarAction.STOP -> dictator.stop()
                    BarAction.SEND -> onSend()
                    BarAction.WAIT -> Unit
                }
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

/** What the round button beside the message box does. */
internal enum class BarAction { LISTEN, STOP, SEND, WAIT }

/**
 * The round button follows a chat app: a microphone while the box is empty, send once there is text,
 * stop while listening (what was heard is kept), and a dimmed send while the AI works.
 */
internal fun barAction(running: Boolean, listening: Boolean, empty: Boolean, canListen: Boolean): BarAction = when {
    running -> BarAction.WAIT
    listening -> BarAction.STOP
    empty && canListen -> BarAction.LISTEN
    else -> BarAction.SEND
}

/** The text inside the round message box, with a hint while empty and an optional microphone at the end. */
@Composable
private fun MessageField(state: TextFieldState, editable: Boolean, answering: Boolean, onMic: (() -> Unit)?) {
    val colors = MaterialTheme.colorScheme
    val hint = stringResource(if (answering) R.string.draft_answer_field else R.string.draft_field)
    Row(Modifier.padding(start = Space.l), verticalAlignment = Alignment.Bottom) {
        BasicTextField(
            state = state,
            modifier = Modifier.weight(1f).padding(vertical = Space.m, horizontal = Space.xxs).semantics { contentDescription = hint },
            enabled = editable,
            // A paste over the limit is cut, not ignored.
            inputTransformation = InputTransformation { if (length > AiDraft.MAX_DESCRIPTION) delete(AiDraft.MAX_DESCRIPTION, length) },
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                color = if (editable) colors.onSurface else colors.onSurfaceVariant,
                textDirection = TextDirection.Content,
            ),
            lineLimits = TextFieldLineLimits.MultiLine(maxHeightInLines = COMPOSER_MAX_LINES),
            cursorBrush = SolidColor(colors.primary),
            decorator = { inner ->
                Box {
                    if (state.text.isEmpty()) {
                        Text(hint, style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    inner()
                }
            },
        )
        if (onMic != null) {
            IconButton(onClick = onMic, enabled = editable) {
                Icon(Icons.Outlined.Mic, contentDescription = stringResource(R.string.voice_start), tint = colors.onSurfaceVariant)
            }
        } else {
            Spacer(Modifier.width(Space.l))
        }
    }
}

/** The round button beside the message box; its icon turns from one job to the next like a chat app's. */
@Composable
private fun ActionButton(action: BarAction, retry: Boolean, answering: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val active = enabled && action != BarAction.WAIT
    val label = stringResource(
        when {
            action == BarAction.LISTEN -> R.string.voice_start
            action == BarAction.STOP -> R.string.voice_stop
            retry -> R.string.draft_try_again
            answering -> R.string.draft_send_answer
            else -> R.string.draft_generate
        },
    )
    Surface(
        onClick = onClick,
        enabled = active,
        shape = CircleShape,
        color = if (active) colors.primary else colors.surfaceContainerHighest,
        contentColor = if (active) colors.onPrimary else colors.onSurfaceVariant,
        modifier = Modifier.size(BAR_HEIGHT).semantics { contentDescription = label },
    ) {
        // While the AI writes, the typing bubble shows the wait, so the button only dims its send icon.
        val icon = when (action) {
            BarAction.LISTEN -> Icons.Outlined.Mic
            BarAction.STOP -> Icons.Outlined.Check
            BarAction.SEND, BarAction.WAIT -> Icons.AutoMirrored.Filled.Send
        }
        AnimatedContent(
            targetState = icon,
            transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.6f)) togetherWith (fadeOut() + scaleOut(targetScale = 0.6f)) },
            contentAlignment = Alignment.Center,
            label = "bar action",
        ) { shown ->
            Box(contentAlignment = Alignment.Center) { Icon(shown, contentDescription = null) }
        }
    }
}

/** The reply style, as a chip that opens a sheet of styles, each with a sample reply under its name. */
@Composable
private fun ToneChip(tone: AiDraft.Tone, enabled: Boolean, modifier: Modifier, onSelect: (AiDraft.Tone) -> Unit) {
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
private fun LanguageChip(language: String?, enabled: Boolean, modifier: Modifier, onSelect: (String?) -> Unit) {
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

/** A bottom sheet of choices, laid out like the app's other option sheets. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChoiceSheet(title: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val sheet = rememberBottomSheetState(initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet) {
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = Space.l)) {
            Text(
                title,
                Modifier.padding(horizontal = Space.xl, vertical = Space.s).semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
            )
            content()
        }
    }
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
private fun AiDraft.Tone.label(): Int = when (this) {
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

/**
 * Ready-made descriptions to start from, as a grid of equal tiles two to a row, lined up with the AI's
 * bubble above. A tap fills the message box, where the user can change it.
 */
@Composable
private fun Ideas(onPick: (String) -> Unit) {
    val ideas = listOf(
        Triple(Icons.Outlined.Bedtime, R.string.draft_idea_away, R.string.draft_idea_away_text),
        Triple(Icons.AutoMirrored.Outlined.List, R.string.draft_idea_menu, R.string.draft_idea_menu_text),
        Triple(Icons.Outlined.LocalShipping, R.string.draft_idea_order, R.string.draft_idea_order_text),
        Triple(Icons.Outlined.WavingHand, R.string.draft_idea_welcome, R.string.draft_idea_welcome_text),
    )
    Column(Modifier.fillMaxWidth().padding(start = UiSize.avatar + Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
        Text(
            stringResource(R.string.draft_ideas),
            Modifier.padding(top = Space.xs).semantics { heading() },
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ideas.chunked(IDEAS_PER_ROW).forEach { row ->
            // Tiles in a row share its height, so a label on two lines does not leave its neighbour short.
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                row.forEach { (icon, label, text) ->
                    val full = stringResource(text)
                    IdeaTile(icon, stringResource(label), Modifier.weight(1f).fillMaxHeight()) { onPick(full) }
                }
                // A last row with one idea keeps its tile at half width, in line with the others.
                repeat(IDEAS_PER_ROW - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun IdeaTile(icon: ImageVector, label: String, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = UiSize.touchTarget + Space.s),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(Dp.Hairline, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            Modifier.padding(horizontal = Space.m, vertical = Space.s),
            horizontalArrangement = Arrangement.spacedBy(Space.s),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(UiSize.avatar)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(UiSize.iconS))
                }
            }
            Text(
                label,
                Modifier.weight(1f),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Idea tiles in one row of the grid. */
private const val IDEAS_PER_ROW = 2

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
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    IconButton(onClick = { vm.removeDraftRule(rule.id) }) {
                        Icon(
                            Icons.Outlined.DeleteOutline,
                            contentDescription = stringResource(R.string.draft_remove_rule, title),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                // The conversation on its own darker panel, so it reads apart from the settings under it.
                Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLowest, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                        Incoming(rule)
                        Replies(rule)
                    }
                }
                HorizontalDivider(Modifier.padding(vertical = Space.xs), color = MaterialTheme.colorScheme.outlineVariant)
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
    replies.forEach { reply -> OutgoingBubble(formattedHighlighted(reply, "")) }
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

/** The message box grows to this many lines, then scrolls, so it never pushes the chat off the screen. */
private const val COMPOSER_MAX_LINES = 4

/** The character count shows from this share of the limit, in percent. */
private const val COUNT_FROM = 80

/** The first [AiDraft.LANGUAGES] are the app's own (English, Hebrew, Arabic), listed apart from the rest. */
private const val APP_LANGUAGES = 3

/** The message box and its round button: one line of text, as in a chat app. */
private val BAR_HEIGHT = 48.dp

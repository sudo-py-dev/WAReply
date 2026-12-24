// The message bar of the describe-a-rule page, with its one round button.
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
import com.wareply.app.ui.components.BarInsets
import com.wareply.app.ui.theme.BubbleShape
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
import com.wareply.app.web.AiDraft
import com.wareply.app.web.AiPrefs
import com.wareply.app.web.AiProvider
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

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

/** The bottom bar: reply style and language, then the message box and its round button, as in a chat app. */
@Composable
internal fun Composer(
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
                shape = RoundedCornerShape(UiSize.touchTarget / 2),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier.weight(1f).heightIn(min = UiSize.touchTarget),
            ) {
                if (dictator.listening) {
                    ListeningBar(dictator, Modifier.heightIn(min = UiSize.touchTarget))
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
        modifier = Modifier.size(UiSize.touchTarget).semantics { contentDescription = label },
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

/** The message box grows to this many lines, then scrolls, so it never pushes the chat off the screen. */
private const val COMPOSER_MAX_LINES = 4

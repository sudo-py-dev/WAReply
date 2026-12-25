// The message bar of the describe-a-rule page, with its one round button.
package com.wareply.app.ui.draft

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import com.wareply.app.R
import com.wareply.app.ui.components.BarInsets
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
import com.wareply.app.web.AiDraft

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

// The text field of the message bar.
package com.wareply.app.ui.draft

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.delete
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import com.wareply.app.R
import com.wareply.app.ui.theme.Space
import com.wareply.app.web.AiDraft

/** The text inside the round message box, with a hint while empty and an optional microphone at the end. */
@Composable
internal fun MessageField(state: TextFieldState, editable: Boolean, answering: Boolean, onMic: (() -> Unit)?) {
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

/** The message box grows to this many lines, then scrolls, so it never pushes the chat off the screen. */
private const val COMPOSER_MAX_LINES = 4

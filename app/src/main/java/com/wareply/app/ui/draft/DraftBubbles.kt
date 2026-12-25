// The chat bubbles of the describe-a-rule page.
package com.wareply.app.ui.draft

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextDirection
import com.wareply.app.ui.theme.BubbleShape
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
import kotlin.math.PI
import kotlin.math.sin

/** A sent message, the user's description or a reply a rule would send, on the end side with free space before it. */
@Composable
internal fun OutgoingBubble(text: AnnotatedString) {
    Row(Modifier.fillMaxWidth().padding(start = UiSize.bubbleInset), horizontalArrangement = Arrangement.End) {
        Surface(shape = BubbleShape.sent, color = MaterialTheme.colorScheme.primaryContainer) {
            Text(
                text,
                Modifier.padding(horizontal = Space.m, vertical = Space.s),
                style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Content),
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

/** A message from the AI: its avatar and a bubble on the start side. */
@Composable
internal fun AiBubble(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Row(modifier.fillMaxWidth().padding(end = UiSize.bubbleInset), horizontalArrangement = Arrangement.spacedBy(Space.s), verticalAlignment = Alignment.Top) {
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
        Surface(shape = BubbleShape.received, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(Modifier.padding(horizontal = Space.m, vertical = Space.s), content = content)
        }
    }
}

/** Three dots that rise and fade in turn, like the "typing" bubble in a chat app. */
@Composable
internal fun TypingDots() {
    val time by rememberInfiniteTransition(label = "typing").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(TYPING_CYCLE_MILLIS, easing = LinearEasing)),
        label = "typing cycle",
    )
    val lift = with(LocalDensity.current) { Space.xs.toPx() }
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier.height(UiSize.iconL).padding(horizontal = Space.xxs),
        horizontalArrangement = Arrangement.spacedBy(UiSize.typingGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(TYPING_DOTS) { index ->
            val bounce = typingBounce(time, index)
            Box(
                Modifier.size(Space.s)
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

@Composable
internal fun BubbleText(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Content))
}

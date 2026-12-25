// One numbered step of the rule editor: its badge, heading and choice pill.
@file:OptIn(ExperimentalMaterial3Api::class)

package com.wareply.app.ui.editor

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.wareply.app.ui.components.CardSurface
import com.wareply.app.ui.theme.Accent
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
import com.wareply.app.ui.theme.accent

/** One numbered step of the editor on its own card, with an optional control at the end of the heading. */
@Composable
internal fun EditorStep(
    number: Int,
    title: String,
    accent: Accent = Accent.ACTION,
    action: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    CardSurface(Modifier.fillMaxWidth().padding(horizontal = Space.l)) {
        Column(
            Modifier.fillMaxWidth()
                .animateContentSize(
                    animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                    alignment = Alignment.TopStart,
                )
                .padding(horizontal = Space.l, vertical = Space.m),
            verticalArrangement = Arrangement.spacedBy(Space.s),
        ) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = UiSize.touchTarget),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.m),
            ) {
                Row(
                    Modifier.weight(1f).semantics(mergeDescendants = true) { heading() },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Space.m),
                ) {
                    StepBadge(number, accent)
                    Text(title, style = MaterialTheme.typography.titleLarge)
                }
                action()
            }
            content()
        }
    }
}

@Composable
private fun StepBadge(number: Int, accent: Accent) {
    val colors = MaterialTheme.colorScheme.accent(accent)
    Surface(shape = CircleShape, color = colors.container, contentColor = colors.onContainer) {
        Box(Modifier.size(UiSize.avatar), contentAlignment = Alignment.Center) {
            Text(number.toString(), style = MaterialTheme.typography.titleSmall)
        }
    }
}

/** A compact outlined choice for a step heading, like "Contains" or "Text", that opens its options. */
@Composable
internal fun StepPill(label: String, description: String, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
        modifier = Modifier.heightIn(min = UiSize.touchTarget).semantics { contentDescription = description },
    ) {
        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.width(ButtonDefaults.IconSpacing))
        Icon(Icons.Outlined.ExpandMore, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
    }
}

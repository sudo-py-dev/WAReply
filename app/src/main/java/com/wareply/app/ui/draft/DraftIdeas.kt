// Ready-made descriptions to start from.
package com.wareply.app.ui.draft

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.WavingHand
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import com.wareply.app.R
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize

/**
 * Ready-made descriptions to start from, as a grid of equal tiles two to a row, lined up with the AI's
 * bubble above. A tap fills the message box, where the user can change it.
 */
@Composable
internal fun Ideas(onPick: (String) -> Unit) {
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

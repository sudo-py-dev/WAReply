// Cards and the headings, icons and buttons that belong to them.
@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.wareply.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.RangeSliderState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.wareply.app.R
import com.wareply.app.ui.theme.Accent
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
import com.wareply.app.ui.theme.accent
import kotlinx.coroutines.delay

/** A prominent panel using the Material primary container and its paired foreground. */
@Composable
internal fun TonalPanel(content: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = colors.primaryContainer,
        contentColor = colors.onPrimaryContainer,
        content = content,
    )
}

/** A plain outline icon in grey, like a chat app's settings list; amber for things that need attention. */
@Composable
internal fun AccentIcon(icon: ImageVector, role: Accent) {
    val colors = MaterialTheme.colorScheme
    val tint = if (role == Accent.HIGHLIGHT) colors.tertiary else colors.onSurfaceVariant
    Box(Modifier.size(UiSize.listIconSize), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(UiSize.iconL))
    }
}

/** A numbered heading that lines up with the content below it. */
@Composable
internal fun StepHeading(number: Int, title: String, accent: Accent, action: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) { heading() },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.s),
    ) {
        Text(
            stringResource(R.string.step_number, number),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.accent(accent).ink,
        )
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
        action()
    }
}

@Composable
internal fun DisclosureIcon(expanded: Boolean) {
    val angle by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "disclosure chevron",
    )
    Icon(Icons.Filled.ExpandMore, contentDescription = null, modifier = Modifier.rotate(angle))
}

/** The one card surface: every grouped block of content sits on this shape and tone. */
@Composable
internal fun CardSurface(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    // Flat, like a chat list: the rows sit straight on the screen and thin dividers separate them.
    // The rule editor and its pages set LocalTonalCards, so there each card is a solid, clearly separated block.
    val tone = if (LocalTonalCards.current) MaterialTheme.colorScheme.surfaceContainerHigh else Color.Transparent
    // Text on a card is full strength; only hints and values ask for the softer grey themselves.
    Surface(modifier, shape = MaterialTheme.shapes.extraLarge, color = tone, contentColor = MaterialTheme.colorScheme.onSurface, content = content)
}

/** True where cards are drawn as solid tonal blocks (the rule editor and its pages) instead of flat. */
internal val LocalTonalCards = compositionLocalOf { false }

/** A "+ something" button with Material's 18dp button icon; [prominent] for an empty screen's main action. */
@Composable
internal fun AddButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    prominent: Boolean = false,
) {
    val content: @Composable RowScope.() -> Unit = {
        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
        Spacer(Modifier.width(ButtonDefaults.IconSpacing))
        Text(label)
    }
    val padding = ButtonDefaults.ButtonWithIconContentPadding
    if (prominent) {
        Button(onClick, modifier, enabled, contentPadding = padding, content = content)
    } else {
        TextButton(onClick, modifier, enabled, contentPadding = padding, content = content)
    }
}

/** A numbered card, used where the content benefits from a separate surface. */
@Composable
fun StepCard(
    number: Int,
    title: String,
    modifier: Modifier = Modifier,
    accent: Accent = Accent.ACTION,
    action: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    CardSurface(modifier) {
        Column(Modifier.fillMaxWidth().padding(Space.m), verticalArrangement = Arrangement.spacedBy(Space.s)) {
            StepHeading(number, title, accent, action)
            content()
        }
    }
}

/** A card on a condition page, with an optional title. */
@Composable
fun SectionCard(title: String?, content: @Composable ColumnScope.() -> Unit) {
    CardSurface {
        val inset = if (LocalTonalCards.current) Space.l else 0.dp
        Column(Modifier.fillMaxWidth().padding(horizontal = inset, vertical = Space.m), verticalArrangement = Arrangement.spacedBy(Space.s)) {
            // No title where the page or section heading above already names the card.
            title?.let { Text(it, Modifier.semantics { heading() }, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleSmall) }
            content()
        }
    }
}

/**
 * Lets a row spread over the page margin the screen puts around its content, so its tap area and highlight run edge to edge
 * while the icon and text keep the row's own 16dp inset.
 */
internal fun Modifier.fullBleed(margin: Dp = Space.l): Modifier = layout { measurable, constraints ->
    val extra = margin.roundToPx()
    if (!constraints.hasBoundedWidth) {
        val placeable = measurable.measure(constraints)
        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    } else {
        val width = constraints.maxWidth + 2 * extra
        val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
        layout(constraints.maxWidth, placeable.height) { placeable.place(-extra, 0) }
    }
}

/** Rows grouped on one rounded surface, separated by thin dividers. */
@Composable
fun RowGroup(rows: List<@Composable () -> Unit>, modifier: Modifier = Modifier, dividerInset: Dp = UiSize.listTextInset) {
    val tonal = LocalTonalCards.current
    CardSurface(if (tonal) modifier else modifier.fullBleed()) {
        Column {
            rows.forEachIndexed { index, row ->
                if (index > 0) {
                    // No visible line between rows, like a chat app's settings; the gap still separates them.
                    HorizontalDivider(
                        Modifier.padding(start = dividerInset, end = Space.l),
                        color = if (tonal) MaterialTheme.colorScheme.outlineVariant else Color.Transparent,
                    )
                }
                row()
            }
        }
    }
}

// Shared building blocks: step cards, section cards, condition rows and option sheets.
@file:OptIn(ExperimentalMaterial3Api::class)

package com.wareply.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import com.wareply.app.R
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
import com.wareply.app.ui.theme.Accent
import com.wareply.app.ui.theme.accent
import com.wareply.app.ui.theme.brandGradientStops
import androidx.compose.ui.unit.dp

/** A shared gradient with a neutral foreground that stays readable across both stops. */
@Composable
internal fun BrandPanel(content: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val brush = remember(colors) { Brush.horizontalGradient(colors.brandGradientStops()) }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = colors.surface,
        contentColor = colors.onSurface,
    ) {
        Box(Modifier.background(brush)) { content() }
    }
}

@Composable
internal fun AccentIcon(icon: ImageVector, role: Accent) {
    val colors = MaterialTheme.colorScheme.accent(role)
    Surface(shape = MaterialTheme.shapes.medium, color = colors.container, contentColor = colors.onContainer) {
        Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
        }
    }
}

/** A labeled icon action for the trailing slot of a text field. */
@Composable
internal fun FieldIconButton(icon: ImageVector, label: String, enabled: Boolean = true, onClick: () -> Unit) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = { PlainTooltip { Text(label) } },
        state = rememberTooltipState(),
    ) {
        IconButton(onClick = onClick, enabled = enabled) {
            Icon(icon, contentDescription = label)
        }
    }
}

/** A numbered section with an optional action or icon beside its heading. */
@Composable
fun StepCard(
    number: Int,
    title: String,
    accent: Accent = Accent.ACTION,
    action: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val numberStyle = MaterialTheme.typography.titleMedium
    val markerSize = with(LocalDensity.current) { numberStyle.lineHeight.toDp() } + Space.s
    val marker = MaterialTheme.colorScheme.accent(accent)
    Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.fillMaxWidth().padding(Space.m), verticalArrangement = Arrangement.spacedBy(Space.s)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.m)) {
                Surface(shape = MaterialTheme.shapes.small, color = marker.container, modifier = Modifier.size(markerSize)) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(stringResource(R.string.step_number, number), style = numberStyle,
                            color = marker.onContainer)
                    }
                }
                Text(title, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
                action()
            }
            content()
        }
    }
}

/** A titled card on a condition page. */
@Composable
fun SectionCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.fillMaxWidth().padding(Space.m), verticalArrangement = Arrangement.spacedBy(Space.s)) {
            Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

/** A tappable row that shows a condition and its current value. */
@Composable
fun ConditionRow(icon: ImageVector, title: String, value: String, accent: Accent = Accent.ORGANIZE, onClick: () -> Unit) {
    ListItem(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        leadingContent = { AccentIcon(icon, accent) },
        trailingContent = { Chevron() },
        supportingContent = { Text(value) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent, contentColor = MaterialTheme.colorScheme.onSurface),
    ) { Text(title, style = MaterialTheme.typography.titleMedium) }
}

/** Rows grouped on one rounded surface, separated by thin dividers. */
@Composable
fun RowGroup(rows: List<@Composable () -> Unit>) {
    Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column {
            rows.forEachIndexed { index, row ->
                if (index > 0) HorizontalDivider(Modifier.padding(horizontal = Space.l), color = MaterialTheme.colorScheme.outlineVariant)
                row()
            }
        }
    }
}

/** Equal-width segmented choice, for two to three short options. */
@Composable
fun <T> Segmented(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelLarge
    val padding = SegmentedButtonDefaults.ContentPadding
    val direction = LocalLayoutDirection.current
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val labelWidth = with(LocalDensity.current) {
            (maxWidth / options.size - padding.calculateLeftPadding(direction) - padding.calculateRightPadding(direction)).roundToPx()
        }
        val needsRows = options.any { (_, label) ->
            label.split(' ').any { word -> measurer.measure(word, style = style, maxLines = 1).size.width > labelWidth }
        }
        if (needsRows) {
            Column(Modifier.fillMaxWidth().selectableGroup()) {
                options.forEach { (value, label) ->
                    Choice(selected = value == selected, label = label) { onSelect(value) }
                }
            }
        } else {
            // Match segment heights when a multiword label wraps.
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                options.forEachIndexed { index, (value, label) ->
                    SegmentedButton(
                        selected = value == selected,
                        onClick = { onSelect(value) },
                        shape = SegmentedButtonDefaults.itemShape(index, options.size, MaterialTheme.shapes.small),
                        icon = {},
                        modifier = Modifier.fillMaxHeight(),
                        label = { Text(label, style = style, textAlign = TextAlign.Center) },
                    )
                }
            }
        }
    }
}

/** One choice in an [OptionSheet]: a title and a short line on what it does. */
data class SheetOption<T>(val value: T, val title: String, val description: String)

/** A bottom sheet that asks one question and explains each answer. */
@Composable
fun <T> OptionSheet(title: String, options: List<SheetOption<T>>, selected: T?, onDismiss: () -> Unit, onSelect: (T) -> Unit) {
    val sheet = rememberBottomSheetState(initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet) {
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = Space.l)) {
            Text(title, Modifier.padding(horizontal = Space.xl, vertical = Space.s).semantics { heading() },
                style = MaterialTheme.typography.titleLarge)
            Column(if (selected == null) Modifier else Modifier.selectableGroup()) {
                options.forEach { option ->
                    val choose = { onSelect(option.value) }
                    val action = if (selected == null) Modifier.clickable(role = Role.Button, onClick = choose)
                        else Modifier.selectable(selected = option.value == selected, role = Role.RadioButton, onClick = choose)
                    Row(
                        Modifier.fillMaxWidth()
                            .heightIn(min = UiSize.touchTarget).then(action)
                            .padding(horizontal = Space.l, vertical = Space.s),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Space.l),
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.xxs)) {
                            Text(option.title, style = MaterialTheme.typography.titleMedium)
                            Text(option.description, style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (selected != null) RadioButton(selected = option.value == selected, onClick = null)
                    }
                }
            }
        }
    }
}

/** A short explanation under a control. */
@Composable
fun Hint(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

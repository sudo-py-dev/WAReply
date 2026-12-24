// Shared building blocks: step cards, section cards, condition rows and option sheets.
@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.wareply.app.ui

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

/**
 * A labeled icon action for the trailing slot of a text field. With [active] it works as a
 * toggle and gets a tonal background while on, like the search filter button.
 */
@Composable
internal fun FieldIconButton(
    icon: ImageVector,
    label: String,
    enabled: Boolean = true,
    active: Boolean? = null,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val on = active == true
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = { PlainTooltip { Text(label) } },
        state = rememberTooltipState(),
    ) {
        // 16dp, not a circle: the field's 24dp corner minus the 8dp the button sits in from its edge.
        IconButton(
            onClick = onClick,
            enabled = enabled,
            shape = MaterialTheme.shapes.medium,
            colors = IconButtonDefaults.iconButtonColors(
                containerColor = if (on) colors.secondaryContainer else Color.Transparent,
                contentColor = if (on) colors.onSecondaryContainer else LocalContentColor.current,
            ),
            modifier = if (active == null) Modifier else Modifier.semantics { selected = on },
        ) {
            Icon(icon, contentDescription = label)
        }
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

/** Every dialog in the app: the same shape and surface, so they all look alike. */
@Composable
fun ChatDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: @Composable (() -> Unit)? = null,
    icon: @Composable (() -> Unit)? = null,
    title: @Composable (() -> Unit)? = null,
    text: @Composable (() -> Unit)? = null,
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = confirmButton,
        modifier = modifier,
        dismissButton = dismissButton,
        icon = icon,
        title = title,
        text = text,
        shape = MaterialTheme.shapes.medium,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    )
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

/** A short choice as plain radio rows, the way a chat app lists options; each option may carry its own icon. */
@Composable
fun <T> Segmented(
    options: List<Pair<T, String>>,
    selected: T,
    icons: Map<T, ImageVector> = emptyMap(),
    onSelect: (T) -> Unit,
) {
    Column(Modifier.fillMaxWidth().selectableGroup()) {
        options.forEach { (value, label) ->
            Choice(selected = value == selected, label = label, icon = icons[value]) { onSelect(value) }
        }
    }
}

/** One choice in an [OptionSheet]: a title and a short line on what it does. */
data class SheetOption<T>(val value: T, val title: String, val description: String, val icon: ImageVector)

/** A bottom sheet that asks one question and explains each answer. */
@Composable
fun <T> OptionSheet(title: String, options: List<SheetOption<T>>, selected: T?, onDismiss: () -> Unit, onSelect: (T) -> Unit) {
    ChoiceSheet(title, onDismiss) {
        Column(if (selected == null) Modifier else Modifier.selectableGroup()) {
            options.forEach { option ->
                val choose = { onSelect(option.value) }
                val action = if (selected == null) {
                    Modifier.clickable(role = Role.Button, onClick = choose)
                } else {
                    Modifier.selectable(selected = option.value == selected, role = Role.RadioButton, onClick = choose)
                }
                Row(
                    Modifier.fillMaxWidth()
                        .heightIn(min = UiSize.touchTarget).then(action)
                        .padding(horizontal = Space.l, vertical = Space.s),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Space.l),
                ) {
                    Icon(option.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.xxs)) {
                        Text(option.title, style = MaterialTheme.typography.titleMedium)
                        Text(
                            option.description, style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (selected != null) RadioButton(selected = option.value == selected, onClick = null)
                }
            }
        }
    }
}

/** A bottom sheet of choices, laid out under one question. */
@Composable
internal fun ChoiceSheet(title: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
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

/** A short fact beside its icon, such as one step of how something works. */
@Composable
internal fun InfoRow(icon: ImageVector, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(Space.m), verticalAlignment = Alignment.Top) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(UiSize.iconM))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** A short explanation under a control. */
@Composable
fun Hint(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** A short explanation that ends in a "More" link, which opens a longer one titled [title]. The link is part of the line. */
@Composable
fun HintRow(text: String, title: String, help: String, modifier: Modifier = Modifier) {
    var open by rememberSaveable { mutableStateOf(false) }
    val more = stringResource(R.string.hint_more)
    val link = SpanStyle(color = MaterialTheme.colorScheme.primary, textDecoration = TextDecoration.Underline)
    Text(
        buildAnnotatedString {
            append(text)
            append(" ")
            withStyle(link) { append(more) }
        },
        modifier.fillMaxWidth().clickable(onClickLabel = more, role = Role.Button) { open = true },
        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (open) InfoSheet(title, listOf(help), onDismiss = { open = false })
}

/** Exactly one choice from a list, as plain radio rows. */
@Composable
fun <T> ChoiceChips(options: List<Pair<T, String>>, selected: T?, onSelect: (T) -> Unit) {
    Column(Modifier.fillMaxWidth().selectableGroup()) {
        options.forEach { (value, label) -> Choice(selected = value == selected, label = label) { onSelect(value) } }
    }
}

/** Short options as chips that wrap onto as many lines as they need. Each chip is on or off; the caller decides what that means. */
@Composable
fun <T> ChipRow(options: List<Pair<T, String>>, isSelected: (T) -> Boolean, onClick: (T) -> Unit) {
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
        options.forEach { (value, label) ->
            FilterChip(selected = isSelected(value), onClick = { onClick(value) }, label = { Text(label) })
        }
    }
}

/** A quiet empty state inside a list screen: an icon next to a short explanation. */
@Composable
fun EmptyNote(icon: ImageVector, text: String, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().padding(vertical = Space.s),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.m),
    ) {
        AccentIcon(icon, Accent.ORGANIZE)
        Hint(text, Modifier.weight(1f))
    }
}

/** Soft, pill-like corners for text inputs. */
internal val chatFieldShape = RoundedCornerShape(0.dp)

/** A reply box: a rounded, filled box like a chat app's message box, with no underline. */
@Composable
internal fun replyFieldColors(): TextFieldColors {
    val colors = MaterialTheme.colorScheme
    val box = colors.surfaceContainerHighest
    return TextFieldDefaults.colors(
        focusedContainerColor = box,
        unfocusedContainerColor = box,
        disabledContainerColor = box,
        errorContainerColor = box,
        focusedIndicatorColor = Color.Transparent,
        unfocusedIndicatorColor = Color.Transparent,
        disabledIndicatorColor = Color.Transparent,
        errorIndicatorColor = Color.Transparent,
        cursorColor = colors.primary,
    )
}

/** A field on the plain background with a thin underline (green while typing) and a green cursor. */
@Composable
internal fun chatFieldColors(): TextFieldColors {
    val colors = MaterialTheme.colorScheme
    return TextFieldDefaults.colors(
        focusedContainerColor = Color.Transparent,
        unfocusedContainerColor = Color.Transparent,
        disabledContainerColor = Color.Transparent,
        errorContainerColor = Color.Transparent,
        focusedIndicatorColor = colors.primary,
        unfocusedIndicatorColor = colors.outlineVariant,
        disabledIndicatorColor = colors.outlineVariant,
        errorIndicatorColor = colors.error,
        cursorColor = colors.primary,
    )
}

/** The app's text input: underlined, with the label floating above the text. [reply] draws it as a filled, rounded message box. */
@Composable
internal fun ChatTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    textStyle: TextStyle = LocalTextStyle.current,
    label: @Composable (() -> Unit)? = null,
    placeholder: @Composable (() -> Unit)? = null,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    supportingText: @Composable (() -> Unit)? = null,
    isError: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    singleLine: Boolean = false,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    minLines: Int = 1,
    reply: Boolean = false,
) {
    TextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.heightIn(min = UiSize.textField),
        enabled = enabled,
        readOnly = readOnly,
        textStyle = textStyle,
        label = label,
        placeholder = placeholder,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        supportingText = supportingText,
        isError = isError,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        singleLine = singleLine,
        maxLines = maxLines,
        minLines = minLines,
        shape = if (reply) MaterialTheme.shapes.large else chatFieldShape,
        colors = if (reply) replyFieldColors() else chatFieldColors(),
    )
}

/** [ChatTextField] for text with a selection, for fields that insert at the cursor. */
@Composable
internal fun ChatTextField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    modifier: Modifier = Modifier,
    label: @Composable (() -> Unit)? = null,
    placeholder: @Composable (() -> Unit)? = null,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    supportingText: @Composable (() -> Unit)? = null,
    isError: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    minLines: Int = 1,
    maxLines: Int = Int.MAX_VALUE,
    reply: Boolean = false,
) {
    TextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.heightIn(min = UiSize.textField),
        label = label,
        placeholder = placeholder,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        supportingText = supportingText,
        isError = isError,
        keyboardOptions = keyboardOptions,
        minLines = minLines,
        maxLines = maxLines,
        shape = if (reply) MaterialTheme.shapes.large else chatFieldShape,
        colors = if (reply) replyFieldColors() else chatFieldColors(),
    )
}

/** A switch with a check in the thumb while on and a green track, driven by the row around it. */
@Composable
fun ChatSwitch(checked: Boolean, modifier: Modifier = Modifier, enabled: Boolean = true, onChange: ((Boolean) -> Unit)? = null) {
    Switch(
        checked = checked,
        onCheckedChange = onChange,
        modifier = modifier,
        enabled = enabled,
        colors = SwitchDefaults.colors(
            checkedTrackColor = MaterialTheme.colorScheme.primary,
            checkedThumbColor = MaterialTheme.colorScheme.background,
            checkedIconColor = MaterialTheme.colorScheme.primary,
            checkedBorderColor = Color.Transparent,
        ),
        thumbContent = if (checked) {
            { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(SwitchDefaults.IconSize)) }
        } else {
            null
        },
    )
}

private val SLIDER_THUMB = DpSize(UiSize.iconM, UiSize.iconM)
private val SLIDER_TRACK = Space.xs

/** A plain thin track with one small round thumb, no tick dots and no end markers. */
@Composable
fun ChatSlider(state: SliderState, onValueChange: (Float) -> Unit, modifier: Modifier = Modifier) {
    val source = remember { MutableInteractionSource() }
    Slider(
        state = state,
        onValueChange = onValueChange,
        modifier = modifier,
        interactionSource = source,
        thumb = { SliderDefaults.Thumb(source, thumbSize = SLIDER_THUMB) },
        track = {
            SliderDefaults.Track(
                it, Modifier.height(SLIDER_TRACK), drawStopIndicator = null, drawTick = { _, _ -> },
                thumbTrackGapSize = 0.dp, trackInsideCornerSize = 0.dp,
            )
        },
    )
}

/** [ChatSlider] with two thumbs for a range. */
@Composable
fun ChatRangeSlider(state: RangeSliderState, onValueChange: (ClosedFloatingPointRange<Float>) -> Unit, modifier: Modifier = Modifier) {
    val start = remember { MutableInteractionSource() }
    val end = remember { MutableInteractionSource() }
    RangeSlider(
        state = state,
        onValueChange = onValueChange,
        modifier = modifier,
        startThumbInteractionSource = start,
        endThumbInteractionSource = end,
        startThumb = { SliderDefaults.Thumb(start, thumbSize = SLIDER_THUMB) },
        endThumb = { SliderDefaults.Thumb(end, thumbSize = SLIDER_THUMB) },
        track = {
            SliderDefaults.Track(
                it, Modifier.height(SLIDER_TRACK), drawStopIndicator = null, drawTick = { _, _ -> },
                thumbTrackGapSize = 0.dp, trackInsideCornerSize = 0.dp,
            )
        },
    )
}

/** A search box: one soft filled pill with a hint, no label and no underline, like a chat app's search. */
@Composable
internal fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: @Composable (() -> Unit)? = null,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    TextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.heightIn(min = UiSize.touchTarget),
        placeholder = placeholder,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        shape = RoundedCornerShape(percent = 50),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = colors.surfaceContainerHigh,
            unfocusedContainerColor = colors.surfaceContainerHigh,
            disabledContainerColor = colors.surfaceContainerHigh,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent,
            cursorColor = colors.primary,
        ),
    )
}

private const val TOAST_MILLIS = 5_000L

// Toasts leave after five seconds, or as soon as they are swiped away either direction.
@Composable
fun ToastHost(state: SnackbarHostState) {
    SnackbarHost(state) { data ->
        val swipe = rememberSwipeToDismissBoxState()
        LaunchedEffect(data) {
            delay(TOAST_MILLIS)
            data.dismiss()
        }
        LaunchedEffect(swipe.currentValue) {
            if (swipe.currentValue != SwipeToDismissBoxValue.Settled) data.dismiss()
        }
        SwipeToDismissBox(state = swipe, backgroundContent = {}) { Snackbar(data) }
    }
}

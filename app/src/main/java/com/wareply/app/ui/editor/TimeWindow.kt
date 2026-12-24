// One time window of a schedule: its hours and its days.
@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.wareply.app.ui.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.CancelScheduleSend
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.TimePickerDialogDefaults
import androidx.compose.material3.TimePickerDisplayMode
import androidx.compose.material3.isInputValid
import androidx.compose.material3.rememberRangeSliderState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.wareply.app.R
import com.wareply.app.rules.ChatEntry
import com.wareply.app.rules.ChatScope
import com.wareply.app.rules.ContactFilter
import com.wareply.app.rules.PhoneState
import com.wareply.app.rules.Rule
import com.wareply.app.rules.RuleEngine
import com.wareply.app.rules.RuleProblem
import com.wareply.app.rules.Schedule
import com.wareply.app.ui.components.CheckChoice
import com.wareply.app.ui.components.formatMinute
import com.wareply.app.ui.components.locale
import com.wareply.app.ui.components.orderedDays
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
import java.time.format.TextStyle
import kotlin.math.roundToInt

/** One time window: an all-day switch, the days as round toggles, and its start and end times. */
@Composable
internal fun TimeWindow(
    window: Schedule,
    removable: Boolean,
    onChange: (Schedule) -> Unit,
    onEdit: (start: Boolean) -> Unit,
    onRemove: () -> Unit,
) {
    val locale = locale()
    val colors = MaterialTheme.colorScheme
    val allDay = window.start == window.end
    Surface(shape = MaterialTheme.shapes.large, color = colors.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Space.m), verticalArrangement = Arrangement.spacedBy(Space.s)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CheckChoice(allDay, stringResource(R.string.all_day), Modifier.weight(1f)) {
                    onChange(if (allDay) window.copy(start = 9 * 60, end = 17 * 60) else window.copy(start = 0, end = 0))
                }
                if (removable) {
                    IconButton(onClick = onRemove) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = stringResource(R.string.remove_times))
                    }
                }
            }
            // All seven days on one row: each circle shrinks to fit a narrow screen instead of wrapping one day onto a line of its own.
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val day = minOf(UiSize.touchTarget, (maxWidth - Space.xs * (DAYS_IN_WEEK - 1)) / DAYS_IN_WEEK)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { DayToggles(window, day, onChange) }
            }
            if (!allDay) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                    FilledTonalButton(onClick = { onEdit(true) }, contentPadding = UiSize.buttonPadding, modifier = Modifier.weight(1f)) {
                        Text(formatMinute(window.start, locale), style = MaterialTheme.typography.titleMedium)
                    }
                    Text("–", style = MaterialTheme.typography.titleMedium)
                    FilledTonalButton(onClick = { onEdit(false) }, contentPadding = UiSize.buttonPadding, modifier = Modifier.weight(1f)) {
                        Text(formatMinute(window.end, locale), style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }
}

/** The days of the week as round toggles, [size] across, in the order the locale starts its week. */
@Composable
private fun DayToggles(window: Schedule, size: Dp, onChange: (Schedule) -> Unit) {
    val locale = locale()
    val colors = MaterialTheme.colorScheme
    orderedDays(locale).forEach { day ->
        val on = day.value in window.days
        Surface(
            shape = CircleShape,
            color = if (on) colors.primaryContainer else colors.surfaceContainerHigh,
            contentColor = if (on) colors.onPrimaryContainer else colors.onSurfaceVariant,
            border = if (on) null else BorderStroke(UiSize.hairline, colors.outline),
            modifier = Modifier.size(size)
                .selectable(selected = on, role = Role.Checkbox) {
                    onChange(window.copy(days = if (on) window.days - day.value else window.days + day.value))
                }
                .semantics { contentDescription = day.getDisplayName(TextStyle.FULL, locale) },
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(day.getDisplayName(TextStyle.NARROW, locale), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

private const val DAYS_IN_WEEK = 7

@Composable
internal fun TimeDialog(minute: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    val picker = rememberTimePickerState(initialHour = minute / 60, initialMinute = minute % 60)
    var useClock by rememberSaveable { mutableStateOf(true) }
    val mode = if (useClock) TimePickerDisplayMode.Picker else TimePickerDisplayMode.Input
    TimePickerDialog(
        onDismissRequest = onDismiss,
        title = { TimePickerDialogDefaults.Title(displayMode = mode) },
        modeToggleButton = { TimePickerDialogDefaults.DisplayModeToggle({ useClock = !useClock }, mode) },
        confirmButton = {
            TextButton(onClick = { onPick(picker.hour * 60 + picker.minute) }, enabled = picker.isInputValid) {
                Text(stringResource(R.string.done))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    ) {
        if (useClock) TimePicker(picker) else TimeInput(picker)
    }
}

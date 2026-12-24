// Condition page: how long to wait before replying.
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
import com.wareply.app.ui.components.ChatRangeSlider
import com.wareply.app.ui.components.ChipRow
import com.wareply.app.ui.components.Hint
import com.wareply.app.ui.components.HintRow
import com.wareply.app.ui.components.LocalTonalCards
import com.wareply.app.ui.components.SectionCard
import com.wareply.app.ui.components.SubPage
import com.wareply.app.ui.components.SwitchRow
import com.wareply.app.ui.components.delaySummary
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
import java.time.format.TextStyle
import kotlin.math.roundToInt

/** A condition page. Changes are saved as they are made, so the back arrow is the only way out and nothing is ever discarded. */
@Composable
fun ConditionPage(
    title: String,
    onDone: () -> Unit,
    snackbar: SnackbarHostState? = null,
    content: @Composable () -> Unit,
) = SubPage(
    title, onDone, snackbar, spacing = Space.m,
) { CompositionLocalProvider(LocalTonalCards provides true) { content() } }

@Composable
fun DelayScreen(rule: Rule, change: ((Rule) -> Rule) -> Unit, onDone: () -> Unit) {
    ConditionPage(stringResource(R.string.delay), onDone) {
        DelayOptions(rule, change)
    }
}

@Composable
internal fun DelayOptions(rule: Rule, change: ((Rule) -> Rule) -> Unit) {
    // Titles only the help sheet: the page title or section header above already names the card.
    val title = stringResource(R.string.delay_wait)
    SectionCard(null) {
        Text(delaySummary(rule), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
        val slider = rememberRangeSliderState(
            rule.delayMin.toFloat(), rule.delayMax.toFloat(),
            trackRange = 0f..Rule.MAX_DELAY.toFloat(),
        )
        // Presets change the rule directly, so keep the slider in step with it.
        LaunchedEffect(rule.delayMin, rule.delayMax) {
            slider.startValue = rule.delayMin.toFloat()
            slider.endValue = rule.delayMax.toFloat()
        }
        ChatRangeSlider(
            state = slider,
            onValueChange = { range ->
                slider.startValue = range.start
                slider.endValue = range.endInclusive
                change { it.copy(delayMin = range.start.roundToInt(), delayMax = range.endInclusive.roundToInt()) }
            },
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Hint(pluralStringResource(R.plurals.seconds, 0, 0))
            Hint(pluralStringResource(R.plurals.seconds, Rule.MAX_DELAY, Rule.MAX_DELAY))
        }
        val presets = listOf(0 to 0, 5 to 15, 30 to 60, 60 to 180)
        ChipRow(
            presets.map { (low, high) ->
                (low to high) to if (high == 0) stringResource(R.string.off) else stringResource(R.string.seconds_range, low, high)
            },
            isSelected = { it == (rule.delayMin to rule.delayMax) },
        ) { (low, high) -> change { it.copy(delayMin = low, delayMax = high) } }
        HintRow(stringResource(R.string.delay_info), title, stringResource(R.string.delay_help))
    }
    SectionCard(stringResource(R.string.cancel_pending_section)) {
        SwitchRow(
            Icons.Outlined.CancelScheduleSend,
            stringResource(R.string.cancel_pending_title),
            stringResource(R.string.cancel_pending_info),
            rule.cancelPending,
        ) { on -> change { it.copy(cancelPending = on) } }
    }
}

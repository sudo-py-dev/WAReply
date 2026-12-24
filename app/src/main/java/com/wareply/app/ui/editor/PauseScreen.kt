// Condition page: how long a chat gets no more replies.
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
import com.wareply.app.ui.components.ChatTextField
import com.wareply.app.ui.components.ChoiceChips
import com.wareply.app.ui.components.HintRow
import com.wareply.app.ui.components.SectionCard
import com.wareply.app.ui.components.Segmented
import com.wareply.app.ui.components.formatMinute
import com.wareply.app.ui.components.locale
import com.wareply.app.ui.components.pauseSummary
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
import java.time.format.TextStyle
import kotlin.math.roundToInt

/** The pause choices: fixed lengths, a time of day, once per chat, or a custom length. */
private enum class PauseChoice { OFF, HOUR, DAY, WEEK, UNTIL, ONCE, CUSTOM }

private fun pauseChoice(rule: Rule): PauseChoice = when {
    rule.once -> PauseChoice.ONCE
    rule.pauseUntil >= 0 -> PauseChoice.UNTIL
    rule.pauseMinutes <= 0 -> PauseChoice.OFF
    rule.pauseMinutes == 60 -> PauseChoice.HOUR
    rule.pauseMinutes == 24 * 60 -> PauseChoice.DAY
    rule.pauseMinutes == Rule.MAX_PAUSE -> PauseChoice.WEEK
    else -> PauseChoice.CUSTOM
}

@Composable
fun PauseScreen(rule: Rule, change: ((Rule) -> Rule) -> Unit, onDone: () -> Unit) {
    var custom by rememberSaveable { mutableStateOf(pauseChoice(rule) == PauseChoice.CUSTOM) }
    // Minutes unless the length is whole hours, so a 5-minute pause never shows as "1 hour".
    var inHours by rememberSaveable { mutableStateOf(rule.pauseMinutes > 0 && rule.pauseMinutes % 60 == 0) }
    var amount by rememberSaveable {
        mutableStateOf(
            when {
                rule.pauseMinutes <= 0 -> ""
                inHours -> (rule.pauseMinutes / 60).toString()
                else -> rule.pauseMinutes.toString()
            },
        )
    }
    var pickingTime by rememberSaveable { mutableStateOf(false) }
    val choice = if (custom) PauseChoice.CUSTOM else pauseChoice(rule)
    val title = stringResource(R.string.pause_title)
    val locale = locale()
    ConditionPage(stringResource(R.string.pause), onDone) {
        // The page title names the card; [title] heads only the help sheet.
        SectionCard(null) {
            ChoiceChips(
                listOf(
                    PauseChoice.OFF to stringResource(R.string.off),
                    PauseChoice.HOUR to pauseSummary(60),
                    PauseChoice.DAY to pauseSummary(24 * 60),
                    PauseChoice.WEEK to pauseSummary(Rule.MAX_PAUSE),
                    PauseChoice.UNTIL to stringResource(R.string.pause_until),
                    PauseChoice.ONCE to stringResource(R.string.pause_once),
                    PauseChoice.CUSTOM to stringResource(R.string.custom),
                ),
                choice,
            ) { picked ->
                custom = picked == PauseChoice.CUSTOM
                when (picked) {
                    PauseChoice.OFF -> change { it.copy(pauseMinutes = 0, once = false, pauseUntil = -1) }

                    PauseChoice.HOUR -> change { it.copy(pauseMinutes = 60, once = false, pauseUntil = -1) }

                    PauseChoice.DAY -> change { it.copy(pauseMinutes = 24 * 60, once = false, pauseUntil = -1) }

                    PauseChoice.WEEK -> change { it.copy(pauseMinutes = Rule.MAX_PAUSE, once = false, pauseUntil = -1) }

                    PauseChoice.ONCE -> change { it.copy(pauseMinutes = 0, once = true, pauseUntil = -1) }

                    PauseChoice.UNTIL -> {
                        change { it.copy(pauseMinutes = 0, once = false, pauseUntil = it.pauseUntil.takeIf { m -> m >= 0 } ?: (9 * 60)) }
                        pickingTime = true
                    }

                    PauseChoice.CUSTOM -> change { it.copy(once = false, pauseUntil = -1) }
                }
            }
            if (choice == PauseChoice.UNTIL) {
                TextButton(onClick = { pickingTime = true }, contentPadding = UiSize.buttonPadding) {
                    Text(stringResource(R.string.pause_until_value, formatMinute(rule.pauseUntil.coerceAtLeast(0), locale)))
                }
            }
            if (choice == PauseChoice.CUSTOM) {
                Segmented(
                    listOf(false to stringResource(R.string.pause_minutes), true to stringResource(R.string.pause_hours)),
                    inHours,
                ) { hours ->
                    inHours = hours
                    val value = amount.toIntOrNull() ?: 0
                    change { it.copy(pauseMinutes = (if (hours) value * 60 else value).coerceAtMost(Rule.MAX_PAUSE)) }
                }
                ChatTextField(
                    value = amount,
                    onValueChange = { text ->
                        if (text.length > 6) return@ChatTextField
                        val digits = text.filter(Char::isDigit)
                        val max = if (inHours) Rule.MAX_PAUSE / 60 else Rule.MAX_PAUSE
                        val value = if (digits.isEmpty()) 0 else (digits.toIntOrNull() ?: max).coerceAtMost(max)
                        amount = if (digits.isEmpty()) "" else value.toString()
                        change { it.copy(pauseMinutes = if (inHours) value * 60 else value) }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.pause_amount)) },
                    supportingText = { Text(stringResource(R.string.pause_max_week)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                )
            }
            HintRow(stringResource(R.string.pause_info), title, stringResource(R.string.pause_help))
        }
    }
    if (pickingTime) {
        TimeDialog(rule.pauseUntil.coerceAtLeast(0), onDismiss = { pickingTime = false }) { minute ->
            change { it.copy(pauseUntil = minute, pauseMinutes = 0, once = false) }
            pickingTime = false
        }
    }
}

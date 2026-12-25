// Condition page: how long a chat gets no more replies.
@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.wareply.app.ui.editor

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import com.wareply.app.R
import com.wareply.app.rules.Rule
import com.wareply.app.ui.components.ChatTextField
import com.wareply.app.ui.components.ChoiceChips
import com.wareply.app.ui.components.HintRow
import com.wareply.app.ui.components.SectionCard
import com.wareply.app.ui.components.Segmented
import com.wareply.app.ui.components.formatMinute
import com.wareply.app.ui.components.locale
import com.wareply.app.ui.components.pauseSummary
import com.wareply.app.ui.theme.UiSize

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

// Settings page for the reply limits: how long to wait in one chat and how many replies per minute.
package com.wareply.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.wareply.app.AppPrefs
import com.wareply.app.R
import com.wareply.app.rules.LoopLimits
import com.wareply.app.ui.theme.Space
import kotlin.math.roundToInt

@Composable
fun LoopLimitsScreen(vm: AppViewModel) {
    val context = LocalContext.current
    val prefs = remember { AppPrefs(context.applicationContext) }
    var limits by remember { mutableStateOf(prefs.loopLimits) }
    fun change(next: LoopLimits) {
        prefs.loopLimits = next
        limits = prefs.loopLimits
    }
    SubPage(stringResource(R.string.loop_title), vm::back) {
        Hint(stringResource(R.string.loop_info))
        LimitSlider(
            label = stringResource(R.string.loop_cooldown, limits.cooldownSeconds),
            value = limits.cooldownSeconds,
            range = LoopLimits.MIN_COOLDOWN..LoopLimits.MAX_COOLDOWN,
        ) { change(limits.copy(cooldownSeconds = it)) }
        LimitSlider(
            label = stringResource(R.string.loop_rate, limits.perMinute),
            value = limits.perMinute,
            range = LoopLimits.MIN_PER_MINUTE..LoopLimits.MAX_PER_MINUTE,
        ) { change(limits.copy(perMinute = it)) }
    }
}

@Composable
private fun LimitSlider(label: String, value: Int, range: IntRange, onChange: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
        Text(label, style = MaterialTheme.typography.titleSmall)
        val slider = rememberSliderState(
            value.toFloat(),
            steps = range.last - range.first - 1,
            trackRange = range.first.toFloat()..range.last.toFloat(),
        )
        LaunchedEffect(value) { slider.value = value.toFloat() }
        Slider(
            state = slider,
            onValueChange = {
                slider.value = it
                if (it.roundToInt() != value) onChange(it.roundToInt())
            },
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
        )
    }
}

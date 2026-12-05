// Battery setup: the steps to keep Android from closing WAReply, for the user's phone brand.
package com.wareply.app.ui

import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.BatterySaver
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.wareply.app.R
import com.wareply.app.battery.Brand
import com.wareply.app.battery.BrandGuide
import com.wareply.app.battery.Step
import com.wareply.app.ui.theme.Accent
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize

fun brandName(brand: Brand): Int = when (brand) {
    Brand.SAMSUNG -> R.string.brand_samsung
    Brand.XIAOMI -> R.string.brand_xiaomi
    Brand.HUAWEI -> R.string.brand_huawei
    Brand.OPPO -> R.string.brand_oppo
    Brand.ONEPLUS -> R.string.brand_oneplus
    Brand.VIVO -> R.string.brand_vivo
    Brand.REALME -> R.string.brand_realme
    Brand.GOOGLE -> R.string.brand_google
    Brand.OTHER -> R.string.brand_other
}

private fun stepText(step: Step): Int = when (step) {
    Step.UNRESTRICTED -> R.string.step_unrestricted
    Step.AUTOSTART -> R.string.step_autostart
    Step.LOCK_RECENTS -> R.string.step_lock_recents
    Step.SAMSUNG_SLEEP -> R.string.step_samsung_sleep
    Step.BACKGROUND_ACTIVITY -> R.string.step_background
    Step.BATTERY_SAVER -> R.string.step_saver
}

private fun stepTitle(step: Step): Int = when (step) {
    Step.UNRESTRICTED -> R.string.battery_step_unrestricted_title
    Step.AUTOSTART -> R.string.battery_step_autostart_title
    Step.LOCK_RECENTS -> R.string.battery_step_lock_recents_title
    Step.SAMSUNG_SLEEP -> R.string.battery_step_samsung_sleep_title
    Step.BACKGROUND_ACTIVITY -> R.string.battery_step_background_title
    Step.BATTERY_SAVER -> R.string.battery_step_saver_title
}

private fun stepIcon(step: Step): ImageVector = when (step) {
    Step.UNRESTRICTED -> Icons.Outlined.BatteryChargingFull
    Step.AUTOSTART -> Icons.Outlined.PlayCircleOutline
    Step.LOCK_RECENTS -> Icons.Outlined.Lock
    Step.SAMSUNG_SLEEP -> Icons.Outlined.Bedtime
    Step.BACKGROUND_ACTIVITY -> Icons.Outlined.Sync
    Step.BATTERY_SAVER -> Icons.Outlined.BatterySaver
}

@Composable
fun BatteryGuideScreen(phone: PhoneStatus, vm: AppViewModel) {
    val context = LocalContext.current
    var brand by rememberSaveable { mutableStateOf(BrandGuide.detect(Build.MANUFACTURER, Build.BRAND)) }
    var changing by rememberSaveable { mutableStateOf(false) }
    var saved by rememberSaveable { mutableStateOf("") }
    val ticked = BrandGuide.parseTicked(saved)
    val steps = BrandGuide.steps(brand)
    val done = BrandGuide.doneCount(steps, ticked, phone.unrestrictedBattery)
    SubPage(stringResource(R.string.battery_guide_title), vm::back) {
        SettingRow(
            if (phone.unrestrictedBattery) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
            stringResource(if (phone.unrestrictedBattery) R.string.battery_guide_ok else R.string.battery_guide_bad),
            stringResource(R.string.battery_progress, done, steps.size),
            accent = if (phone.unrestrictedBattery) Accent.ACTION else Accent.HIGHLIGHT,
        )
        Hint(stringResource(R.string.battery_guide_intro), Modifier.padding(vertical = Space.s))
        if (!phone.unrestrictedBattery) {
            Button(
                contentPadding = UiSize.buttonPadding,
                modifier = Modifier.fillMaxWidth(),
                onClick = { openBatterySettings(context) },
            ) {
                Icon(Icons.Outlined.BatteryChargingFull, contentDescription = null, modifier = Modifier.size(UiSize.iconM))
                Spacer(Modifier.width(Space.s))
                Text(stringResource(R.string.battery_open))
            }
        }
        SectionHeader(stringResource(R.string.battery_guide_row, stringResource(brandName(brand))))
        TextButton(onClick = { changing = !changing }) {
            Icon(Icons.Outlined.PhoneAndroid, contentDescription = null, modifier = Modifier.size(UiSize.iconM))
            Spacer(Modifier.width(Space.s))
            Text(stringResource(R.string.battery_change_phone))
        }
        if (changing) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                Brand.entries.forEach { option ->
                    FilterChip(selected = brand == option, onClick = { brand = option; changing = false }, label = { Text(stringResource(brandName(option))) })
                }
            }
        }
        val doneLabel = stringResource(R.string.setup_step_done)
        val todoLabel = stringResource(R.string.setup_step_todo)
        steps.forEachIndexed { index, step ->
            val isDone = BrandGuide.isDone(step, ticked, phone.unrestrictedBattery)
            val automatic = step == Step.UNRESTRICTED
            CardSurface(Modifier.fillMaxWidth().padding(vertical = Space.xs)) {
                Row(
                    Modifier
                        .then(
                            if (automatic) {
                                Modifier.clickable(role = Role.Button) { openBatterySettings(context) }
                            } else {
                                Modifier.toggleable(value = isDone, role = Role.Checkbox) { on ->
                                    saved = BrandGuide.formatTicked(if (on) ticked + step else ticked - step)
                                }
                            },
                        )
                        .semantics { stateDescription = if (isDone) doneLabel else todoLabel }
                        .padding(Space.m),
                    horizontalArrangement = Arrangement.spacedBy(Space.m),
                    verticalAlignment = Alignment.Top,
                ) {
                    AccentIcon(stepIcon(step), if (isDone) Accent.ACTION else Accent.ORGANIZE)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                        Text("${index + 1}. ${stringResource(stepTitle(step))}", style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(stepText(step)), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(
                        if (isDone) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                        contentDescription = null,
                        tint = if (isDone) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                    )
                }
            }
        }
        Hint(stringResource(R.string.battery_guide_note), Modifier.padding(top = Space.s))
    }
}

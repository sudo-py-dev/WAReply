// Battery setup: the steps to keep Android from closing WAReply, for the user's phone brand.
package com.wareply.app.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.wareply.app.R
import com.wareply.app.battery.Brand
import com.wareply.app.battery.BrandGuide
import com.wareply.app.battery.Step
import com.wareply.app.ui.theme.Space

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

@Composable
fun BatteryGuideScreen(phone: PhoneStatus, vm: AppViewModel) {
    val context = LocalContext.current
    var brand by rememberSaveable { mutableStateOf(BrandGuide.detect(Build.MANUFACTURER, Build.BRAND)) }
    SubPage(stringResource(R.string.battery_guide_title), vm::back) {
        SettingRow(
            if (phone.unrestrictedBattery) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
            stringResource(if (phone.unrestrictedBattery) R.string.battery_guide_ok else R.string.battery_guide_bad),
        )
        Hint(stringResource(R.string.battery_guide_intro), Modifier.padding(vertical = Space.s))
        SectionHeader(stringResource(R.string.battery_guide_phone))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            Brand.entries.forEach { option ->
                FilterChip(selected = brand == option, onClick = { brand = option }, label = { Text(stringResource(brandName(option))) })
            }
        }
        BrandGuide.steps(brand).forEachIndexed { index, step ->
            Row(Modifier.fillMaxWidth().padding(vertical = Space.xs), horizontalArrangement = Arrangement.spacedBy(Space.m)) {
                Text("${index + 1}.", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                Text(stringResource(stepText(step)), style = MaterialTheme.typography.bodyLarge)
            }
        }
        Button(onClick = { openBatterySettings(context) }) { Text(stringResource(R.string.battery_open_settings)) }
        OutlinedButton(onClick = {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
            )
        }) { Text(stringResource(R.string.app_info_open)) }
        Hint(stringResource(R.string.battery_guide_note), Modifier.padding(top = Space.s))
    }
}

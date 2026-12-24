// Settings, Phone setup: what this phone still has to allow.
@file:OptIn(ExperimentalMaterial3Api::class)

package com.wareply.app.ui.settings

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.wareply.app.R
import com.wareply.app.battery.BrandGuide
import com.wareply.app.ui.AppViewModel
import com.wareply.app.ui.Page
import com.wareply.app.ui.components.RowGroup
import com.wareply.app.ui.components.SettingRow
import com.wareply.app.ui.help.brandName
import com.wareply.app.ui.theme.Accent

/** What Android currently allows WAReply to do; read again whenever the app comes back. */
data class PhoneStatus(
    val access: Boolean = false,
    val unrestrictedBattery: Boolean = false,
    val replyAlertsAvailable: Boolean = true,
    val backgroundAlertAvailable: Boolean = true,
)

@Composable
internal fun PhoneSetupRows(
    status: PhoneStatus,
    vm: AppViewModel,
    openAccessSettings: () -> Unit,
    allowBackgroundNotification: () -> Unit,
) {
    val context = LocalContext.current
    RowGroup(
        listOf(
            {
                SettingRow(
                    Icons.Outlined.NotificationsActive,
                    stringResource(R.string.notification_access),
                    stringResource(if (status.access) R.string.access_on else R.string.access_off),
                    onClick = openAccessSettings,
                    accent = Accent.HIGHLIGHT,
                )
            },
            {
                SettingRow(
                    Icons.Outlined.NotificationsActive,
                    stringResource(R.string.background_replies_title),
                    stringResource(if (status.backgroundAlertAvailable) R.string.background_replies_info else R.string.background_replies_allow),
                    onClick = allowBackgroundNotification,
                )
            },
            {
                SettingRow(
                    Icons.Outlined.BatteryChargingFull,
                    stringResource(R.string.battery),
                    stringResource(if (status.unrestrictedBattery) R.string.battery_on else R.string.battery_off),
                    onClick = { openBatterySettings(context) },
                    accent = Accent.HIGHLIGHT,
                )
            },
            {
                SettingRow(
                    Icons.AutoMirrored.Outlined.MenuBook, stringResource(R.string.battery_guide_title),
                    stringResource(R.string.battery_guide_row, stringResource(brandName(BrandGuide.detect(Build.MANUFACTURER, Build.BRAND)))),
                    onClick = { vm.openScreen(Page.BATTERY) },
                )
            },
            {
                SettingRow(
                    Icons.Outlined.Build, stringResource(R.string.check_title), stringResource(R.string.check_subtitle),
                    onClick = { vm.openScreen(Page.CHECK) },
                )
            },
        ),
    )
}

/**
 * Opens WAReply's own app info page, where every phone keeps the app's battery setting. Falls back
 * to the list of all apps' battery optimization on phones without that page.
 */
internal fun openBatterySettings(context: Context) {
    try {
        context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
    } catch (_: ActivityNotFoundException) {
        try {
            context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        } catch (_: ActivityNotFoundException) {
            // Nothing to open on this device.
        }
    }
}

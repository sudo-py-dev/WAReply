// Settings page that chooses which WhatsApp apps get replies: WhatsApp, Business and clones.
package com.wareply.app.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.wareply.app.AppPrefs
import com.wareply.app.R
import com.wareply.app.service.ChatPackages

@Composable
fun ChatAppsScreen(vm: AppViewModel) {
    val context = LocalContext.current
    val prefs = remember { AppPrefs(context.applicationContext) }
    var sources by remember { mutableStateOf(prefs.chatSources) }
    fun change(next: ChatPackages.Sources) {
        prefs.chatSources = next
        sources = prefs.chatSources
    }
    SubPage(stringResource(R.string.chat_apps_title), vm::back) {
        Hint(stringResource(R.string.chat_apps_info))
        SwitchRow(
            Icons.Outlined.Smartphone, stringResource(R.string.chat_apps_whatsapp),
            stringResource(R.string.chat_apps_whatsapp_info), sources.whatsapp,
        ) { change(sources.copy(whatsapp = it)) }
        SwitchRow(
            Icons.Outlined.Business, stringResource(R.string.chat_apps_business),
            stringResource(R.string.chat_apps_business_info), sources.business,
        ) { change(sources.copy(business = it)) }
        SwitchRow(
            Icons.Outlined.Apps, stringResource(R.string.chat_apps_clones),
            stringResource(R.string.chat_apps_clones_info), sources.clones,
        ) { change(sources.copy(clones = it)) }
        Hint(
            if (sources.enabledCount == 0) {
                stringResource(R.string.chat_apps_none)
            } else {
                stringResource(
                    R.string.chat_apps_summary,
                    stringResource(if (sources.whatsapp) R.string.chat_apps_on else R.string.chat_apps_off),
                    stringResource(if (sources.business) R.string.chat_apps_on else R.string.chat_apps_off),
                    stringResource(if (sources.clones) R.string.chat_apps_on else R.string.chat_apps_off),
                )
            },
        )
    }
}

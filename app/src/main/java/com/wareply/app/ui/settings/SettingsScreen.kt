// Settings: the page that lists every group. Each larger group has its own file.
@file:OptIn(ExperimentalMaterial3Api::class)

package com.wareply.app.ui.settings

import android.provider.Settings
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.wareply.app.AppLanguage
import com.wareply.app.BuildConfig
import com.wareply.app.R
import com.wareply.app.ThemeMode
import com.wareply.app.debug.DeveloperSection
import com.wareply.app.ui.AppViewModel
import com.wareply.app.ui.Page
import com.wareply.app.ui.components.RowGroup
import com.wareply.app.ui.components.SectionHeader
import com.wareply.app.ui.components.SettingRow
import com.wareply.app.ui.components.SubPage
import com.wareply.app.ui.theme.Accent
import com.wareply.app.ui.theme.Space
import com.wareply.app.update.Updates

@Composable
fun SettingsScreen(
    status: PhoneStatus,
    vm: AppViewModel,
    openAccessSettings: () -> Unit,
    allowBackgroundNotification: () -> Unit,
    themeMode: ThemeMode,
    changeTheme: (ThemeMode) -> Unit,
    changeLanguage: (AppLanguage) -> Unit,
) {
    SubPage(stringResource(R.string.settings), null) {
        AppearanceRows(themeMode, changeTheme, changeLanguage)
        SectionHeader(stringResource(R.string.phone_setup))
        PhoneSetupRows(status, vm, openAccessSettings, allowBackgroundNotification)

        SectionHeader(stringResource(R.string.replies_section))
        ReplyRows(status, vm)

        SectionHeader(stringResource(R.string.help_section))
        HelpAndAiRows(vm)

        if (Updates.enabled) {
            SectionHeader(stringResource(R.string.updates))
            UpdateRows()
        }

        Box(Modifier.padding(top = Space.s)) {
            RowGroup(
                listOf({
                    SettingRow(Icons.Outlined.Info, stringResource(R.string.about), onClick = { vm.openScreen(Page.ABOUT) })
                }),
            )
        }

        if (BuildConfig.FAKE_CHAT) DeveloperSection()
    }
}

@Composable
private fun HelpAndAiRows(vm: AppViewModel) {
    RowGroup(
        listOf(
            {
                SettingRow(
                    Icons.Outlined.Link, stringResource(R.string.automation_title),
                    stringResource(R.string.automation_row),
                    onClick = { vm.openScreen(Page.AUTOMATION) }, accent = Accent.ACTION,
                )
            },
            {
                SettingRow(
                    Icons.Outlined.History, stringResource(R.string.log_title), stringResource(R.string.log_subtitle),
                    onClick = { vm.openScreen(Page.LOG) },
                )
            },
        ),
    )

    SectionHeader(stringResource(R.string.ai_section))
    RowGroup(
        listOf(
            {
                SettingRow(
                    Icons.Outlined.Link, stringResource(R.string.ai_title), stringResource(R.string.ai_row),
                    onClick = { vm.openScreen(Page.AI) },
                )
            },
            {
                SettingRow(
                    Icons.Outlined.Forum, stringResource(R.string.dialogflow_title), stringResource(R.string.dialogflow_row),
                    onClick = { vm.openScreen(Page.DIALOGFLOW) },
                )
            },
        ),
    )
}

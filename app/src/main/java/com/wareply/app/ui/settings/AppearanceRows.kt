// Settings, Appearance: theme, language and background.
@file:OptIn(ExperimentalMaterial3Api::class)

package com.wareply.app.ui.settings

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Update
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.wareply.app.AppLanguage
import com.wareply.app.AppPrefs
import com.wareply.app.BuildConfig
import com.wareply.app.R
import com.wareply.app.ThemeMode
import com.wareply.app.battery.BrandGuide
import com.wareply.app.debug.DeveloperSection
import com.wareply.app.service.ChatPackages
import com.wareply.app.service.PendingReplies
import com.wareply.app.service.ReplyPrefs
import com.wareply.app.ui.components.AccentIcon
import com.wareply.app.ui.components.ChatDialog
import com.wareply.app.ui.components.Choice
import com.wareply.app.ui.components.DisclosureIcon
import com.wareply.app.ui.components.Hint
import com.wareply.app.ui.components.RowGroup
import com.wareply.app.ui.components.SectionHeader
import com.wareply.app.ui.components.SettingRow
import com.wareply.app.ui.components.SwitchRow
import com.wareply.app.ui.home.DoodleSetting
import com.wareply.app.ui.theme.Accent
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
import com.wareply.app.update.ReleaseNote
import com.wareply.app.update.UpdatePrefs
import com.wareply.app.update.Updates
import kotlinx.coroutines.launch

@Composable
internal fun AppearanceRows(mode: ThemeMode, changeTheme: (ThemeMode) -> Unit, changeLanguage: (AppLanguage) -> Unit) {
    val language = AppLanguage.current(LocalContext.current)
    var picking by rememberSaveable { mutableStateOf(false) }
    SectionHeader(stringResource(R.string.appearance))
    RowGroup(
        listOf(
            { ThemeRow(mode, changeTheme) },
            {
                SettingRow(
                    Icons.Outlined.Language, stringResource(R.string.app_language), stringResource(language.label),
                    onClick = { picking = true },
                )
            },
            {
                val prefs = AppPrefs(LocalContext.current)
                LaunchedEffect(Unit) { DoodleSetting.on = prefs.doodle }
                SwitchRow(Icons.Outlined.Palette, stringResource(R.string.doodle_setting), stringResource(R.string.doodle_setting_info), DoodleSetting.on) {
                    prefs.doodle = it
                    DoodleSetting.on = it
                }
            },
        ),
    )
    if (picking) {
        ChatDialog(
            onDismissRequest = { picking = false },
            icon = { Icon(Icons.Outlined.Language, contentDescription = null) },
            title = { Text(stringResource(R.string.app_language)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()).selectableGroup()) {
                    AppLanguage.entries.forEach { option ->
                        Choice(option == language, stringResource(option.label)) {
                            picking = false
                            changeLanguage(option)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { picking = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/** Three options are few enough to pick in place, with an icon each, instead of in a dialog. */
@Composable
private fun ThemeRow(mode: ThemeMode, changeTheme: (ThemeMode) -> Unit) {
    // Same shape as the Only/Never chat lists: the current choice in the row, the options open in place.
    var expanded by rememberSaveable { mutableStateOf(false) }
    val expandState = stringResource(if (expanded) R.string.section_expanded else R.string.section_collapsed)
    Row(
        Modifier.fillMaxWidth()
            .heightIn(min = UiSize.listRowMinHeight)
            .clickable(role = Role.Button, onClick = { expanded = !expanded })
            .semantics { stateDescription = expandState }
            .padding(horizontal = Space.l, vertical = Space.s),
        horizontalArrangement = Arrangement.spacedBy(Space.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AccentIcon(Icons.Outlined.Palette, Accent.ORGANIZE)
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.theme_mode), style = MaterialTheme.typography.titleMedium)
            Hint(stringResource(mode.label))
        }
        DisclosureIcon(expanded)
    }
    if (!expanded) return
    // Each choice spans the whole card, edge to edge; the card's own shape rounds it where needed.
    Column(Modifier.fillMaxWidth().selectableGroup()) {
        ThemeMode.entries.forEach { option ->
            val chosen = option == mode
            Row(
                Modifier.fillMaxWidth()
                    .heightIn(min = UiSize.listRowMinHeight)
                    .selectable(selected = chosen, role = Role.RadioButton) { changeTheme(option) }
                    .padding(horizontal = Space.l, vertical = Space.s),
                horizontalArrangement = Arrangement.spacedBy(Space.m),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val tint = if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                // Same width as the palette icon above, so icons and labels line up with the row's title.
                Box(Modifier.size(UiSize.listIconSize), contentAlignment = Alignment.Center) {
                    Icon(option.icon, contentDescription = null, tint = tint)
                }
                Text(
                    stringResource(option.label), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge,
                )
                if (chosen) Icon(Icons.Filled.Check, contentDescription = null, tint = tint)
            }
        }
    }
}

internal val ThemeMode.icon: ImageVector
    get() = when (this) {
        ThemeMode.SYSTEM -> Icons.Outlined.BrightnessAuto
        ThemeMode.LIGHT -> Icons.Outlined.LightMode
        ThemeMode.DARK -> Icons.Outlined.DarkMode
    }

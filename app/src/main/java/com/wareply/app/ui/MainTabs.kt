// The bottom tabs for the main areas: Rules, Statistics and Settings.
package com.wareply.app.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.wareply.app.R

private class Tab(val page: Page, val label: Int, val icon: ImageVector)

/** Rules, statistics and settings, one tap apart, with the current one marked. */
@Composable
internal fun MainTabs(current: Page, onSelect: (Page) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val tabs = listOf(
        Tab(Page.HOME, R.string.nav_rules, Icons.AutoMirrored.Outlined.Chat),
        Tab(Page.STATS, R.string.statistics, Icons.Outlined.BarChart),
        Tab(Page.SETTINGS, R.string.settings, Icons.Outlined.Settings),
    )
    NavigationBar(containerColor = colors.background) {
        tabs.forEach { tab ->
            NavigationBarItem(
                selected = tab.page == current,
                onClick = { if (tab.page != current) onSelect(tab.page) },
                icon = { Icon(tab.icon, contentDescription = null) },
                label = { Text(stringResource(tab.label)) },
                colors = NavigationBarItemDefaults.colors(
                    indicatorColor = colors.primaryContainer,
                    selectedIconColor = colors.onPrimaryContainer,
                    selectedTextColor = colors.onSurface,
                ),
            )
        }
    }
}

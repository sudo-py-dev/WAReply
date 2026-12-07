// The bottom tabs for the main areas: Rules, Statistics and Settings.
package com.wareply.app.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.wareply.app.R

private class Tab(val page: Page, val label: Int)

/** The tab's icon: filled while its tab is the current one, outlined otherwise. */
internal fun navIcon(page: Page, selected: Boolean): ImageVector = when (page) {
    Page.HOME -> if (selected) Icons.AutoMirrored.Filled.Chat else Icons.AutoMirrored.Outlined.Chat
    Page.STATS -> if (selected) Icons.Filled.BarChart else Icons.Outlined.BarChart
    else -> if (selected) Icons.Filled.Settings else Icons.Outlined.Settings
}

/** The icon swaps between its outlined and filled form with a short cross-fade and a small pop. Animations follow the system's animation setting. */
@Composable
private fun NavIcon(page: Page, selected: Boolean) {
    val scale by animateFloatAsState(if (selected) 1f else 0.88f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "navIconScale")
    Crossfade(selected, animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(), label = "navIcon") { on ->
        Icon(navIcon(page, on), contentDescription = null, modifier = Modifier.graphicsLayer { scaleX = scale; scaleY = scale })
    }
}

/** Rules, statistics and settings, one tap apart, with the current one marked. */
@Composable
internal fun MainTabs(current: Page, onSelect: (Page) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val tabs = listOf(
        Tab(Page.HOME, R.string.nav_rules),
        Tab(Page.STATS, R.string.statistics),
        Tab(Page.SETTINGS, R.string.settings),
    )
    NavigationBar(containerColor = colors.background) {
        tabs.forEach { tab ->
            NavigationBarItem(
                selected = tab.page == current,
                onClick = { if (tab.page != current) onSelect(tab.page) },
                icon = { NavIcon(tab.page, tab.page == current) },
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

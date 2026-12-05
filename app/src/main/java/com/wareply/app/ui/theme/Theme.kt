// WAReply's light and dark theme selection, shapes and spacing.
package com.wareply.app.ui.theme

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.wareply.app.ThemeMode

// One short scale so neighbours look related: cards, groups, buttons and text fields 24
// (text fields read extraSmall, and sit beside 24dp segmented buttons and cards), tiles and
// the FAB 20, chips (read small, so 32dp chips come out fully round), menus, icon tiles,
// buttons inside fields and panels nested in cards 16.
private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(24.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

private val AppMotion = MotionScheme.standard()

/** Shared dimensions for screen content and controls. */
object UiSize {
    val contentMaxWidth = 640.dp
    val listRowMinHeight = 56.dp
    val listIconSize = 40.dp
    val listTextInset = Space.l + listIconSize + Space.m
    val touchTarget = 48.dp

    /** Icons inline with small text, in small controls, beside body text, and the standard size. */
    val iconXs = 16.dp
    val iconS = 18.dp
    val iconM = 20.dp
    val iconL = 24.dp
    val avatar = 32.dp
    val logo = 40.dp

    /** The app icon beside the name in the home title bar. */
    val titleLogo = 30.dp
    val chartHeight = 160.dp

    /** The colour key beside a chart legend label, and its corner. */
    val legendSwatch = 12.dp
    val legendCorner = 3.dp

    /** Line width of the small spinners that sit inside rows. */
    val progressStroke = 2.dp
    val emptyStateIcon = 64.dp
    val buttonPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
}

/** Spacing scale used across screens. */
object Space {
    val xxs = 2.dp
    val xs = 4.dp
    val s = 8.dp
    val m = 12.dp
    val l = 16.dp
    val xl = 24.dp
}

@Composable
fun AppTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val window = LocalActivity.current?.window
    SideEffect {
        if (window != null) {
            val bars = WindowCompat.getInsetsController(window, window.decorView)
            bars.isAppearanceLightStatusBars = !dark
            bars.isAppearanceLightNavigationBars = !dark
        }
    }
    MaterialTheme(
        colorScheme = if (dark) DarkPalette else LightPalette,
        shapes = AppShapes,
        motionScheme = AppMotion,
        content = content,
    )
}

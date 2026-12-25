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

// Chat-app style: soft message-bubble corners. Text fields, tiles and menus 12; chips, buttons
// inside fields and panels nested in cards 16 (32dp chips come out fully round); cards, groups
// and the FAB 20; large groups and sheets 24.
private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(20.dp),
)

private val AppMotion = MotionScheme.standard()

/** Shared dimensions for screen content and controls. */
object UiSize {
    val contentMaxWidth = 640.dp
    val listRowMinHeight = 72.dp
    val listIconSize = 44.dp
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

    /** Room for a floating label above the text, so it never sits tight against the top edge. */
    val textField = 64.dp

    /** The free space on the far side of a chat bubble, so incoming and outgoing bubbles read apart. */
    val bubbleInset = 48.dp

    /** Between the dots of the "typing" bubble. */
    val typingGap = 5.dp
    val hairline = 1.dp
    val mainButton = 60.dp
    val mainButtonShape = RoundedCornerShape(20.dp)
    val recordingDot = 10.dp

    /** Release notes scroll past this height, so the buttons under them stay on screen. */
    val notesMaxHeight = 240.dp

    /** Below this width the statistics cards stack, so localized labels fit. */
    val statRowMinWidth = 328.dp
    val buttonPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
}

/** Chat bubble corners: the corner nearest the sender is sharp, as in a chat app. Start and end follow the layout direction. */
object BubbleShape {
    val received = RoundedCornerShape(topStart = 4.dp, topEnd = 16.dp, bottomEnd = 16.dp, bottomStart = 16.dp)
    val sent = RoundedCornerShape(topStart = 16.dp, topEnd = 4.dp, bottomEnd = 16.dp, bottomStart = 16.dp)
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

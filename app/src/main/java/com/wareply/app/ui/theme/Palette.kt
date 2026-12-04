// The light and dark color roles for WAReply, including the shared accent treatments.
package com.wareply.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

internal val LightPalette = lightColorScheme(
    primary = Color(0xFF17694B),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFC9EFDB),
    onPrimaryContainer = Color(0xFF102D23),
    secondary = Color(0xFF464EAA),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE0E4FF),
    onSecondaryContainer = Color(0xFF242B70),
    tertiary = Color(0xFF805600),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFE5AA),
    onTertiaryContainer = Color(0xFF452B00),
    background = Color(0xFFF8FAFC),
    onBackground = Color(0xFF172125),
    surface = Color(0xFFF8FAFC),
    onSurface = Color(0xFF172125),
    surfaceVariant = Color(0xFFDFE6EB),
    onSurfaceVariant = Color(0xFF465158),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF0F4F7),
    surfaceContainer = Color(0xFFE9EEF2),
    surfaceContainerHigh = Color(0xFFE3E9EE),
    surfaceContainerHighest = Color(0xFFDCE4EA),
    outline = Color(0xFF6D7980),
    outlineVariant = Color(0xFFBFC9D0),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
)

internal val DarkPalette = darkColorScheme(
    primary = Color(0xFF82DDB0),
    onPrimary = Color(0xFF003824),
    primaryContainer = Color(0xFF244738),
    onPrimaryContainer = Color(0xFFC4F6DA),
    secondary = Color(0xFFBEC4FF),
    onSecondary = Color(0xFF1D255D),
    secondaryContainer = Color(0xFF343D76),
    onSecondaryContainer = Color(0xFFECEDFF),
    tertiary = Color(0xFFF4C477),
    onTertiary = Color(0xFF3B2600),
    tertiaryContainer = Color(0xFF56411D),
    onTertiaryContainer = Color(0xFFFFE5B6),
    background = Color(0xFF11171C),
    onBackground = Color(0xFFE3E9EE),
    surface = Color(0xFF11171C),
    onSurface = Color(0xFFE3E9EE),
    surfaceVariant = Color(0xFF414C54),
    onSurfaceVariant = Color(0xFFBEC9D0),
    surfaceContainerLowest = Color(0xFF0C1216),
    surfaceContainerLow = Color(0xFF192127),
    surfaceContainer = Color(0xFF1D252C),
    surfaceContainerHigh = Color(0xFF252E35),
    surfaceContainerHighest = Color(0xFF2E383F),
    outline = Color(0xFF8A99A2),
    outlineVariant = Color(0xFF414C54),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
)

/** Action, organization, and items that need extra attention keep the same accents across screens. */
enum class Accent { ACTION, ORGANIZE, HIGHLIGHT }

internal data class AccentColors(val ink: Color, val container: Color, val onContainer: Color)

internal fun ColorScheme.accent(role: Accent): AccentColors = when (role) {
    Accent.ACTION -> AccentColors(primary, primaryContainer, onPrimaryContainer)
    Accent.ORGANIZE -> AccentColors(secondary, secondaryContainer, onSecondaryContainer)
    Accent.HIGHLIGHT -> AccentColors(tertiary, tertiaryContainer, onTertiaryContainer)
}

// Branded panels use onSurface and onSurfaceVariant for content over this wash.
internal fun ColorScheme.brandGradientStops() = listOf(primaryContainer, secondaryContainer)

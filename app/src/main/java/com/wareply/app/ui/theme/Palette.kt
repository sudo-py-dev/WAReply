// The light and dark color roles for WAReply, including the shared accent treatments.
package com.wareply.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/** The brand green for "WA" in the title: 4.9:1 on the light background, 8.8:1 on the dark one. */
private val BrandGreenLight = Color(0xFF008069)
private val BrandGreenDark = Color(0xFF25D366)

internal val ColorScheme.brandGreen: Color
    get() = if (background.luminance() > 0.5f) BrandGreenLight else BrandGreenDark

internal val LightPalette = lightColorScheme(
    primary = Color(0xFF008069),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD9FDD3),
    onPrimaryContainer = Color(0xFF0B3B2A),
    secondary = Color(0xFF1B6E58),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDDF1EA),
    onSecondaryContainer = Color(0xFF0A2E24),
    tertiary = Color(0xFF795800),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFCE8B2),
    onTertiaryContainer = Color(0xFF3D2C00),
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF111B21),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF111B21),
    surfaceVariant = Color(0xFFE9EDEF),
    onSurfaceVariant = Color(0xFF54656F),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF7F8FA),
    surfaceContainer = Color(0xFFF0F2F5),
    surfaceContainerHigh = Color(0xFFE9EDEF),
    surfaceContainerHighest = Color(0xFFE1E6E9),
    outline = Color(0xFF667781),
    outlineVariant = Color(0xFFD1D7DB),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
)

internal val DarkPalette = darkColorScheme(
    primary = Color(0xFF2BD0A8),
    onPrimary = Color(0xFF00241C),
    primaryContainer = Color(0xFF0B4A3E),
    onPrimaryContainer = Color(0xFFD9F5EC),
    secondary = Color(0xFF7FD6BF),
    onSecondary = Color(0xFF00241C),
    secondaryContainer = Color(0xFF1D4B40),
    onSecondaryContainer = Color(0xFFD2F0E7),
    tertiary = Color(0xFFF1CA74),
    onTertiary = Color(0xFF3F2D00),
    tertiaryContainer = Color(0xFF544013),
    onTertiaryContainer = Color(0xFFFCE8B2),
    background = Color(0xFF111B21),
    onBackground = Color(0xFFE9EDEF),
    surface = Color(0xFF111B21),
    onSurface = Color(0xFFE9EDEF),
    surfaceVariant = Color(0xFF2A3942),
    onSurfaceVariant = Color(0xFFA9B8C0),
    surfaceContainerLowest = Color(0xFF0B141A),
    surfaceContainerLow = Color(0xFF182229),
    surfaceContainer = Color(0xFF202C33),
    surfaceContainerHigh = Color(0xFF2A3942),
    surfaceContainerHighest = Color(0xFF33444E),
    outline = Color(0xFF7E909A),
    outlineVariant = Color(0xFF2A3942),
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

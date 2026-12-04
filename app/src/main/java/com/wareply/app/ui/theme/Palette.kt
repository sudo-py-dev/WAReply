// The light and dark color roles for WAReply, including the shared accent treatments.
package com.wareply.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/** The brand green for "WA" in the title: 5.1:1 on the light background, 10:1 on the dark one. */
private val BrandGreenLight = Color(0xFF0F7A47)
private val BrandGreenDark = Color(0xFF3DDC84)

internal val ColorScheme.brandGreen: Color
    get() = if (background.luminance() > 0.5f) BrandGreenLight else BrandGreenDark

internal val LightPalette = lightColorScheme(
    primary = Color(0xFF0B57D0),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD3E3FD),
    onPrimaryContainer = Color(0xFF041E49),
    secondary = Color(0xFF146C43),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFCEEAD6),
    onSecondaryContainer = Color(0xFF072711),
    tertiary = Color(0xFF795800),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFCE8B2),
    onTertiaryContainer = Color(0xFF3D2C00),
    background = Color(0xFFF8FAFF),
    onBackground = Color(0xFF1B1B1F),
    surface = Color(0xFFF8FAFF),
    onSurface = Color(0xFF1B1B1F),
    surfaceVariant = Color(0xFFE1E3E9),
    onSurfaceVariant = Color(0xFF414650),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF1F4F9),
    surfaceContainer = Color(0xFFEBEFF5),
    surfaceContainerHigh = Color(0xFFE5EAF0),
    surfaceContainerHighest = Color(0xFFDFE4EB),
    outline = Color(0xFF707681),
    outlineVariant = Color(0xFFC1C6D0),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
)

internal val DarkPalette = darkColorScheme(
    primary = Color(0xFFA8C7FA),
    onPrimary = Color(0xFF062E6F),
    primaryContainer = Color(0xFF284677),
    onPrimaryContainer = Color(0xFFD3E3FD),
    secondary = Color(0xFF9DD7B1),
    onSecondary = Color(0xFF0A381F),
    secondaryContainer = Color(0xFF254C34),
    onSecondaryContainer = Color(0xFFCEEAD6),
    tertiary = Color(0xFFF1CA74),
    onTertiary = Color(0xFF3F2D00),
    tertiaryContainer = Color(0xFF544013),
    onTertiaryContainer = Color(0xFFFCE8B2),
    background = Color(0xFF131419),
    onBackground = Color(0xFFE3E4EB),
    surface = Color(0xFF131419),
    onSurface = Color(0xFFE3E4EB),
    surfaceVariant = Color(0xFF424650),
    onSurfaceVariant = Color(0xFFC4C7D0),
    surfaceContainerLowest = Color(0xFF0E0F14),
    surfaceContainerLow = Color(0xFF1B1C22),
    surfaceContainer = Color(0xFF212229),
    surfaceContainerHigh = Color(0xFF292B32),
    surfaceContainerHighest = Color(0xFF33353D),
    outline = Color(0xFF9096A2),
    outlineVariant = Color(0xFF424650),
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

// Checks the text, icon and gradient colors used by the light and dark themes.
package com.wareply.app.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import com.wareply.app.ui.theme.Accent
import com.wareply.app.ui.theme.DarkPalette
import com.wareply.app.ui.theme.LightPalette
import com.wareply.app.ui.theme.accent
import com.wareply.app.ui.theme.brandGradientStops
import org.junit.Assert.assertTrue
import org.junit.Test

class PaletteContrastTest {
    private val palettes = listOf("light" to LightPalette, "dark" to DarkPalette)

    @Test
    fun accentTextAndIconsHaveContrast() {
        for ((mode, colors) in palettes) {
            for (role in Accent.entries) {
                val accent = colors.accent(role)
                assertContrast("$mode $role badge", accent.onContainer, accent.container, 4.5)
                assertContrast("$mode $role card label", accent.ink, colors.surfaceContainerLow, 4.5)
            }
            assertContrast("$mode primary action", colors.onPrimary, colors.primary, 4.5)
            assertContrast("$mode notice action", colors.onTertiary, colors.tertiary, 4.5)
            assertContrast("$mode input outline", colors.outline, colors.surfaceContainerLow, 3.0)
        }
    }

    @Test
    fun gradientKeepsTextAndActiveSwitchReadable() {
        for ((mode, colors) in palettes) {
            val stops = colors.brandGradientStops()
            for ((start, end) in stops.zipWithNext()) {
                for (step in 0..20) {
                    val background = lerp(start, end, step / 20f)
                    assertContrast("$mode gradient title", colors.onSurface, background, 4.5)
                    assertContrast("$mode gradient supporting text", colors.onSurfaceVariant, background, 4.5)
                    assertContrast("$mode gradient switch", colors.primary, background, 3.0)
                }
            }
        }
    }

    private fun assertContrast(label: String, foreground: Color, background: Color, minimum: Double) {
        val first = foreground.luminance().toDouble()
        val second = background.luminance().toDouble()
        val contrast = (maxOf(first, second) + 0.05) / (minOf(first, second) + 0.05)
        assertTrue("$label has contrast $contrast. Expected at least $minimum.", contrast >= minimum)
    }
}

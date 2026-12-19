package org.forescoop.ventus.ui.theme

import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NightSkyThemeTest {
    private fun contrast(text: Color, background: Color): Float {
        val a = text.compositeOver(background).luminance() + 0.05f
        val b = background.luminance() + 0.05f
        return maxOf(a, b) / minOf(a, b)
    }

    @Test
    fun textIsReadableOnTheNightSkyInEveryPalette() {
        for (palette in VentusPalette.entries) for (dark in listOf(false, true)) {
            val colors = ventusColors(palette, dark)
            val night = lightColorScheme(primary = colors.accent).onNightSky()
            for (sky in nightSkyGradient(dark).map { it.compositeOver(colors.background) } + night.surfaceContainer) {
                for (text in listOf(night.primary, night.onBackground, night.onSurface, night.onSurfaceVariant)) {
                    assertTrue("$palette dark=$dark ${contrast(text, sky)}", contrast(text, sky) >= 4.5f)
                }
            }
        }
    }

    @Test
    fun lightModeSkyStaysDarkToTheBottom() {
        assertEquals(NightSkyMiddle, nightSkyGradient(dark = false).last())
        assertEquals(Color.Transparent, nightSkyGradient(dark = true).last())
    }
}

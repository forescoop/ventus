package org.forescoop.ventus.wear

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.wear.compose.material3.ColorScheme

enum class WearPalette(val key: String, @StringRes val label: Int) {
    System("System", R.string.wear_theme_system),
    LiquidGlass("Liquid Glass", R.string.wear_theme_liquid_glass),
    Ocean("Ocean", R.string.wear_theme_ocean),
    Forest("Forest", R.string.wear_theme_forest),
    Sunset("Sunset", R.string.wear_theme_sunset),
    Arctic("Arctic", R.string.wear_theme_arctic),
    Lavender("Lavender", R.string.wear_theme_lavender),
    Desert("Desert", R.string.wear_theme_desert);

    val accent: Color?
        get() = when (this) {
            System -> null
            LiquidGlass -> Color(0xFF0A84FF)
            Ocean -> rgb(0.30, 0.72, 1.0)
            Forest -> rgb(0.38, 0.83, 0.53)
            Sunset -> rgb(1.0, 0.51, 0.42)
            Arctic -> rgb(0.34, 0.78, 0.96)
            Lavender -> rgb(0.72, 0.60, 1.0)
            Desert -> rgb(0.96, 0.62, 0.30)
        }

    val background: Color
        get() = when (this) {
            System, LiquidGlass -> Color.Black
            Ocean -> rgb(0.025, 0.10, 0.17)
            Forest -> rgb(0.035, 0.12, 0.065)
            Sunset -> rgb(0.17, 0.055, 0.045)
            Arctic -> rgb(0.025, 0.105, 0.16)
            Lavender -> rgb(0.105, 0.06, 0.19)
            Desert -> rgb(0.15, 0.075, 0.025)
        }

    val text: Color
        get() = when (this) {
            System, LiquidGlass -> Color.White
            Ocean -> rgb(0.84, 0.94, 1.0)
            Forest -> rgb(0.86, 0.97, 0.86)
            Sunset -> rgb(1.0, 0.89, 0.82)
            Arctic -> rgb(0.84, 0.94, 1.0)
            Lavender -> rgb(0.93, 0.87, 1.0)
            Desert -> rgb(1.0, 0.91, 0.78)
        }

    fun colorScheme(): ColorScheme {
        val accent = accent ?: return ColorScheme()
        val background = background
        val text = text
        val base = if (this == LiquidGlass) Color(0xFF1C1C1E) else background
        return ColorScheme(
            primary = accent,
            primaryDim = lerp(accent, Color.Black, 0.2f),
            primaryContainer = lerp(base, accent, 0.45f),
            onPrimary = lerp(background, Color.Black, 0.5f),
            onPrimaryContainer = text,
            secondary = lerp(accent, text, 0.4f),
            secondaryDim = lerp(accent, text, 0.25f),
            secondaryContainer = lerp(base, accent, 0.3f),
            onSecondary = lerp(background, Color.Black, 0.5f),
            onSecondaryContainer = text,
            surfaceContainerLow = lerp(base, accent, 0.1f),
            surfaceContainer = lerp(base, accent, 0.16f),
            surfaceContainerHigh = lerp(base, accent, 0.24f),
            onSurface = text,
            onSurfaceVariant = lerp(text, background, 0.3f),
            outline = lerp(text, background, 0.5f),
            outlineVariant = lerp(text, background, 0.7f),
            background = background,
            onBackground = text
        )
    }

    companion object {
        fun from(key: String?): WearPalette = entries.firstOrNull { it.key == key } ?: System
    }
}

private fun rgb(red: Double, green: Double, blue: Double): Color =
    Color(red.toFloat(), green.toFloat(), blue.toFloat())

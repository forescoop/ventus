package org.forescoop.ventus.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

val NightSkyTop = Color(0xFF1A237E)
val NightSkyMiddle = Color(0xFF0D47A1)

fun nightSkyGradient(dark: Boolean): List<Color> =
    listOf(NightSkyTop, NightSkyMiddle, if (dark) Color.Transparent else NightSkyMiddle)

fun ColorScheme.onNightSky(): ColorScheme = copy(
    primary = lerp(primary, Color.White, 0.7f),
    onPrimary = NightSkyTop,
    onBackground = Color.White,
    surface = CardBackgroundDark,
    onSurface = Color.White,
    surfaceVariant = SecondaryCardDark,
    onSurfaceVariant = Color.White.copy(alpha = 0.8f),
    outline = Color.White.copy(alpha = 0.45f),
    outlineVariant = Color.White.copy(alpha = 0.45f),
    surfaceContainerLowest = CardBackgroundDark,
    surfaceContainerLow = CardBackgroundDark,
    surfaceContainer = CardBackgroundDark,
    surfaceContainerHigh = CardBackgroundDark,
    surfaceContainerHighest = SecondaryCardDark
)

@Composable
fun NightSkyTheme(isNight: Boolean, content: @Composable () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    MaterialTheme(colorScheme = if (isNight) scheme.onNightSky() else scheme) {
        CompositionLocalProvider(
            LocalContentColor provides if (isNight) Color.White else LocalContentColor.current,
            content = content
        )
    }
}

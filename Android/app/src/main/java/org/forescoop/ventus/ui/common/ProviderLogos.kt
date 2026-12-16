package org.forescoop.ventus.ui.common

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.unit.dp
import org.forescoop.ventus.data.provider.ForecastProvider
import org.forescoop.ventus.data.provider.ForecastProviderRegistry

private val MIN_LOGO_WIDTH = 70.dp

@Composable
fun ProviderLogos(modelIds: Collection<String>, modifier: Modifier = Modifier, height: Dp = 20.dp) {
    val providers = remember(modelIds) { ForecastProviderRegistry.logoProviders(modelIds) }
    ProviderLogoRow(providers, modifier, height)
}

@Composable
fun ProviderLogoRow(providers: List<ForecastProvider>, modifier: Modifier = Modifier, height: Dp = 20.dp) {
    val logos = providers.mapNotNull { it.logo }
    if (logos.isEmpty()) return
    val uriHandler = LocalUriHandler.current
    val dark = isSystemInDarkTheme()
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        logos.forEach { logo ->
            val painter = painterResource(if (dark) logo.dark else logo.light)
            val size = painter.intrinsicSize
            val ratio = if (size.isSpecified && size.height > 0f) size.width / size.height else 1f
            Image(
                painter = painter,
                contentDescription = logo.contentDescription,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .height(height)
                    .width(maxOf(MIN_LOGO_WIDTH, height * ratio))
                    .clickable(role = Role.Button) { runCatching { uriHandler.openUri(logo.link) } }
            )
        }
    }
}

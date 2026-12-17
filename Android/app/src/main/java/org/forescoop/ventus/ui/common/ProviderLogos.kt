package org.forescoop.ventus.ui.common

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.forescoop.ventus.data.provider.ForecastProvider
import org.forescoop.ventus.data.provider.ForecastProviderRegistry
import org.forescoop.ventus.data.provider.ProviderLogo
import org.forescoop.ventus.data.provider.RemoteProviderLogo
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

private val MIN_LOGO_WIDTH = 70.dp

@Composable
fun ProviderLogos(modelIds: Collection<String>, modifier: Modifier = Modifier, height: Dp = 20.dp) {
    val providers = remember(modelIds) { ForecastProviderRegistry.logoProviders(modelIds) }
    ProviderLogoRow(providers, modifier, height)
}

@Composable
fun ProviderLogoRow(providers: List<ForecastProvider>, modifier: Modifier = Modifier, height: Dp = 20.dp) {
    val logos = providers.mapNotNull { provider -> provider.logo?.let { provider.id to it } }
    if (logos.isEmpty()) return
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        logos.forEach { (id, logo) ->
            if (logo.isRemote) RemoteLogo(id, logo, height) else LocalLogo(logo, height)
        }
    }
}

@Composable
private fun LocalLogo(logo: ProviderLogo, height: Dp) {
    val uriHandler = LocalUriHandler.current
    val painter = painterResource(if (isSystemInDarkTheme()) logo.dark else logo.light)
    logo.title?.let { title ->
        Row(
            modifier = Modifier
                .height(height)
                .widthIn(min = MIN_LOGO_WIDTH)
                .clickable(role = Role.Button) { runCatching { uriHandler.openUri(logo.link) } },
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                painter = painter,
                contentDescription = logo.contentDescription,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(height).clip(RoundedCornerShape(height * 0.22f))
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
        return
    }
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

@Composable
private fun RemoteLogo(id: String, logo: ProviderLogo, height: Dp) {
    val uriHandler = LocalUriHandler.current
    val dark = isSystemInDarkTheme()
    var remote by remember(id) { mutableStateOf(RemoteLogoCache.logo(id)) }
    var image by remember(id, dark) { mutableStateOf(remote?.let { RemoteLogoCache.image(it.imageUrl(dark)) }) }
    LaunchedEffect(id, dark) {
        val loaded = remote ?: RemoteLogoCache.loadLogo(id, logo)?.also { remote = it }
        if (loaded != null && image == null) image = RemoteLogoCache.loadImage(loaded.imageUrl(dark))
    }
    val destination = logo.destination(remote)
    val clickable = Modifier.clickable(role = Role.Button) { runCatching { uriHandler.openUri(destination) } }
    val bitmap = image
    if (bitmap != null && bitmap.height > 0) {
        val ratio = bitmap.width.toFloat() / bitmap.height
        Image(
            bitmap = bitmap,
            contentDescription = logo.contentDescription,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .height(height)
                .width(maxOf(MIN_LOGO_WIDTH, height * ratio))
                .then(clickable)
        )
    } else {
        Box(modifier = Modifier.height(height).widthIn(min = MIN_LOGO_WIDTH).then(clickable), contentAlignment = Alignment.CenterStart) {
            Text(
                text = logo.contentDescription,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private object RemoteLogoCache {
    private val logos = ConcurrentHashMap<String, RemoteProviderLogo>()
    private val images = LruCache<String, ImageBitmap>(8)

    fun logo(id: String): RemoteProviderLogo? = logos[id]

    fun image(url: String): ImageBitmap? = images.get(url)

    suspend fun loadLogo(id: String, logo: ProviderLogo): RemoteProviderLogo? =
        runCatching { logo.loadRemote() }.getOrNull()?.also { logos[id] = it }

    suspend fun loadImage(url: String): ImageBitmap? {
        images.get(url)?.let { return it }
        return withContext(Dispatchers.IO) {
            runCatching {
                val connection = URL(url).openConnection() as HttpURLConnection
                connection.connectTimeout = 10_000
                connection.readTimeout = 10_000
                try {
                    if (connection.responseCode !in 200..299) return@runCatching null
                    connection.inputStream.use { BitmapFactory.decodeStream(it) }?.asImageBitmap()
                } finally {
                    connection.disconnect()
                }
            }.getOrNull()
        }?.also { images.put(url, it) }
    }
}

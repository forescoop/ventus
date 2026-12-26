package org.forescoop.ventus.ui.dashboard

import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.outlined.Close
import androidx.compose.ui.draw.alpha
import org.forescoop.ventus.data.location.ForecastLocations
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import kotlinx.coroutines.delay
import org.forescoop.ventus.R
import org.forescoop.ventus.data.model.SpotForecast
import org.forescoop.ventus.ui.theme.VentusShapes
import org.forescoop.ventus.ui.theme.VentusSpacing
import java.util.Locale
import java.util.TimeZone
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Refresh

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun ForecastContextHeader(
    spotForecast: SpotForecast,
    lastUpdatedAt: Long?,
    onSelectLocation: () -> Unit,
    modifier: Modifier = Modifier,
    isUpdating: Boolean = false,
    onStopUpdating: (() -> Unit)? = null,
    inline: Boolean = false,
    onRefresh: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val accent = MaterialTheme.colorScheme.primary
    val title = spotForecast.locationDisplayName()
    val subtitle = headerSubtitle(spotForecast)
    val chooseLocation = stringResource(R.string.choose_location)
    val showOnMap = stringResource(R.string.header_show_on_map, title)
    val hasCoordinate = spotForecast.latitude != 0.0 || spotForecast.longitude != 0.0
    val modelIds = remember(spotForecast) { spotForecast.forecasts.mapNotNull { it.model } }

    val configuration = LocalConfiguration.current
    val isPhone = configuration.smallestScreenWidthDp < 600
    val portraitPhone = isPhone && configuration.orientation == Configuration.ORIENTATION_PORTRAIT && !inline
    val actions: @Composable () -> Unit = {
        Box {
            Surface(
                onClick = onSelectLocation,
                shape = androidx.compose.foundation.shape.RoundedCornerShape(50),
                color = accent.copy(alpha = 0.12f),
                contentColor = accent
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    if (isPhone) {
                        Icon(Icons.Outlined.Search, contentDescription = stringResource(R.string.header_change), modifier = Modifier.size(18.dp))
                    } else {
                        Icon(Icons.Outlined.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.header_change), style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
                    }
                }
            }
            ChangeHint(isPhone)
        }
        if (hasCoordinate) {
            Spacer(Modifier.width(VentusSpacing.s))
            HeaderAction(Icons.Outlined.Map, showOnMap) {
                val label = Uri.encode(title)
                val uri = "geo:${spotForecast.latitude},${spotForecast.longitude}?q=${spotForecast.latitude},${spotForecast.longitude}($label)".toUri()
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
            }
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = if (inline) 0.dp else VentusSpacing.screenHorizontal, vertical = if (inline) 0.dp else VentusSpacing.xs)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), VentusShapes.card),
        shape = VentusShapes.card,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = if (inline) VentusSpacing.m else VentusSpacing.l, vertical = if (inline) 4.dp else VentusSpacing.m),
            verticalArrangement = Arrangement.spacedBy(VentusSpacing.s)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Place,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(if (inline) 22.dp else 26.dp)
                )
                Spacer(Modifier.width(VentusSpacing.m))
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(role = Role.Button, onClickLabel = chooseLocation, onClick = onSelectLocation)
                        .semantics(mergeDescendants = true) {
                            contentDescription = listOf(title, subtitle).filter { it.isNotEmpty() }.joinToString(", ")
                        }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val configuration = LocalConfiguration.current
                        val portraitPhone = configuration.smallestScreenWidthDp < 600 &&
                            configuration.orientation == Configuration.ORIENTATION_PORTRAIT
                        val compactTitle = remember(title) { compactPlaceName(title) }
                        var titleOverflows by remember(title, portraitPhone) { mutableStateOf(false) }
                        var inlineTitleScale by remember(title, inline) { mutableStateOf(1f) }
                        Text(
                            text = if (portraitPhone && titleOverflows) compactTitle else title,
                            style = if (inline) MaterialTheme.typography.titleMedium.let { it.copy(fontSize = it.fontSize * inlineTitleScale) } else MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            onTextLayout = { layout ->
                                if (portraitPhone && !titleOverflows && layout.hasVisualOverflow) titleOverflows = true
                                if (inline && layout.hasVisualOverflow && inlineTitleScale > 0.6f) inlineTitleScale -= 0.1f
                            },
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                    if (subtitle.isNotEmpty() && !inline) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (inline) {
                    org.forescoop.ventus.ui.common.ProviderLogos(modelIds, Modifier.padding(horizontal = VentusSpacing.s), height = 14.dp)
                }
                if (!portraitPhone) actions()
            }
            val updatedContent: @Composable () -> Unit = {
                    var showsModelUpdates by remember { mutableStateOf(false) }
                    Box(contentAlignment = Alignment.CenterStart) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .alpha(if (isUpdating) 0f else 1f)
                            .clickable(enabled = !isUpdating && lastUpdatedAt != null) { showsModelUpdates = true }
                    ) {
                        var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
                        LaunchedEffect(lastUpdatedAt) {
                            while (true) {
                                now = System.currentTimeMillis()
                                delay(30_000)
                            }
                        }
                        Icon(
                            imageVector = Icons.Outlined.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(VentusSpacing.xs))
                        val relative = lastUpdatedAt?.let { updated ->
                            val elapsed = (now - updated).coerceAtLeast(0)
                            if (elapsed < DateUtils.MINUTE_IN_MILLIS) stringResource(R.string.header_just_now)
                            else inlineRelativeTime(DateUtils.getRelativeTimeSpanString(updated, now, DateUtils.MINUTE_IN_MILLIS).toString(), elapsed)
                        }
                        val shortText = lastUpdatedAt?.let { updated ->
                            stringResource(R.string.header_updated_short, shortElapsed((now - updated).coerceAtLeast(0) / 1000))
                        }
                        Text(
                            text = (if (portraitPhone) shortText else relative?.let { stringResource(R.string.header_updated, it) })
                                ?: stringResource(R.string.updating_forecast),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (lastUpdatedAt != null) {
                        ModelUpdatesMenu(
                            expanded = showsModelUpdates,
                            spotForecast = spotForecast,
                            lastUpdatedAt = lastUpdatedAt,
                            onRefresh = onRefresh,
                            onDismiss = { showsModelUpdates = false }
                        )
                    }
                    if (isUpdating) {
                        val updatingLabel = stringResource(R.string.forecast_updating_a11y)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .wrapContentSize(unbounded = true, align = Alignment.CenterStart)
                                .semantics(mergeDescendants = true) { contentDescription = updatingLabel }
                        ) {
                            androidx.compose.material3.CircularProgressIndicator(
                                modifier = Modifier.size(12.dp),
                                strokeWidth = 1.5.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(VentusSpacing.xs))
                            Text(
                                text = stringResource(R.string.updating_forecast),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            onStopUpdating?.let { stop ->
                                Spacer(Modifier.width(VentusSpacing.xs))
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = stringResource(R.string.stop),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clickable(onClick = stop)
                                )
                            }
                        }
                    }
                    }
            }
            if (portraitPhone) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Box(modifier = Modifier.weight(1f)) {
                        if (lastUpdatedAt != null || isUpdating) updatedContent()
                    }
                    Spacer(Modifier.width(VentusSpacing.s))
                    actions()
                }
            } else if (!inline && (lastUpdatedAt != null || isUpdating)) {
                FlowRow(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    updatedContent()
                }
            }
            if (!inline) {
                org.forescoop.ventus.ui.common.ProviderLogos(modelIds, Modifier.align(Alignment.End), height = 16.dp)
            }
            ProviderLimitNotice(spotForecast)
        }
    }
}

@Composable
private fun HeaderAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    Surface(
        onClick = onClick,
        shape = VentusShapes.small,
        color = accent.copy(alpha = 0.12f),
        modifier = Modifier
            .size(44.dp)
            .semantics { contentDescription = label }
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.padding(11.dp)
        )
    }
}

@Composable
fun isPhoneLandscapeLayout(): Boolean {
    val configuration = LocalConfiguration.current
    return configuration.smallestScreenWidthDp < 600 &&
        configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
}

internal fun inlineRelativeTime(text: String, elapsedMillis: Long): String =
    if (elapsedMillis < DateUtils.WEEK_IN_MILLIS) text.replaceFirstChar { it.lowercase() } else text

internal fun shortElapsed(seconds: Long): String = when {
    seconds < 60 -> "${seconds}s"
    seconds < 3_600 -> "${seconds / 60}m"
    seconds < 86_400 -> "${seconds / 3_600}h"
    else -> "${seconds / 86_400}d"
}

internal fun compactPlaceName(name: String): String {
    val parts = name.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toMutableList()
    if (parts.size < 2) return name
    if (parts.first().any { it.isDigit() }) parts.removeAt(0)
    val cleaned = parts
        .map { part -> part.split(" ").filterNot { isPostalCode(it) }.joinToString(" ").trim() }
        .filter { it.isNotEmpty() }
    return if (cleaned.isEmpty()) name else cleaned.joinToString(", ")
}

private fun isPostalCode(word: String): Boolean =
    word.length >= 3 && word.any { it.isDigit() } && word.all { it.isLetterOrDigit() || it == '-' }

internal fun headerSubtitle(spotForecast: SpotForecast): String {
    spotForecast.countryName?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
    if (!spotForecast.isCoordinateLocation) return ""
    return listOf(spotForecast.coordinateText, spotForecast.altitude.takeIf { it != 0 }?.let { "$it m" })
        .filterNotNull()
        .joinToString(" · ")
}

@Composable
private fun ChangeHint(isPhone: Boolean) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("header", android.content.Context.MODE_PRIVATE) }
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (prefs.getBoolean("changeHintShown", false)) return@LaunchedEffect
        prefs.edit().putBoolean("changeHintShown", true).apply()
        delay(1_000)
        visible = true
        delay(4_000)
        visible = false
    }
    if (visible) {
        androidx.compose.ui.window.Popup(
            alignment = Alignment.TopEnd,
            offset = androidx.compose.ui.unit.IntOffset(0, with(androidx.compose.ui.platform.LocalDensity.current) { 48.dp.roundToPx() }),
            onDismissRequest = { visible = false }
        ) {
            Surface(
                shape = androidx.compose.foundation.shape.RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.inverseSurface,
                contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                shadowElevation = 4.dp
            ) {
                Text(
                    stringResource(if (isPhone) R.string.header_change_hint_phone else R.string.header_change_hint),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun ModelUpdatesMenu(
    expanded: Boolean,
    spotForecast: SpotForecast,
    lastUpdatedAt: Long,
    onRefresh: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    androidx.compose.material3.DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        Text(
            stringResource(R.string.model_updates_title),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(horizontal = VentusSpacing.l, vertical = VentusSpacing.s)
        )
        val now = System.currentTimeMillis()
        spotForecast.forecasts.filter { it.model != org.forescoop.ventus.data.model.MIX_MODEL_ID }.forEach { model ->
            val updated = model.info?.retrievedAt?.times(1000)?.coerceAtMost(lastUpdatedAt) ?: lastUpdatedAt
            val elapsed = (now - updated).coerceAtLeast(0)
            val relative = if (elapsed < DateUtils.MINUTE_IN_MILLIS) stringResource(R.string.header_just_now)
                else DateUtils.getRelativeTimeSpanString(updated, now, DateUtils.MINUTE_IN_MILLIS).toString()
            androidx.compose.material3.DropdownMenuItem(
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(model.info?.modelName ?: model.model.orEmpty(), modifier = Modifier.weight(1f, fill = false))
                        Spacer(Modifier.width(VentusSpacing.l))
                        Text(relative, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                onClick = {},
                enabled = false
            )
        }
        onRefresh?.let { refresh ->
            androidx.compose.material3.HorizontalDivider()
            androidx.compose.material3.DropdownMenuItem(
                text = { Text(stringResource(R.string.refresh_forecast_now)) },
                leadingIcon = { Icon(androidx.compose.material.icons.Icons.Outlined.Refresh, contentDescription = null) },
                onClick = {
                    onDismiss()
                    refresh()
                }
            )
        }
    }
}

@Composable
internal fun providerLimitText(limit: org.forescoop.ventus.data.provider.ForecastProviderLimitException): String {
    val resetTime = remember(limit.resetsAtMillis) {
        java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(java.util.Date(limit.resetsAtMillis))
    }
    return stringResource(R.string.provider_limit_reached, limit.providerName, limit.dailyLimit, resetTime)
}

@Composable
internal fun providerProblemText(problem: org.forescoop.ventus.data.provider.ForecastProviderProblemException): String =
    when (problem.problem) {
        org.forescoop.ventus.data.provider.ForecastProviderProblem.APP_NOT_VERIFIED -> stringResource(R.string.models_app_not_verified, problem.providerName)
        org.forescoop.ventus.data.provider.ForecastProviderProblem.NO_CONNECTION -> stringResource(R.string.models_no_connection, problem.providerName)
    }

@Composable
private fun ProviderLimitNotice(spotForecast: SpotForecast) {
    val limit = spotForecast.providerLimits?.firstOrNull() ?: return
    var dismissed by remember(spotForecast) { mutableStateOf(false) }
    if (dismissed) return
    val openSettings = org.forescoop.ventus.ui.common.LocalOpenProviderSettings.current
    androidx.compose.material3.Surface(
        shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth().padding(top = VentusSpacing.s)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = VentusSpacing.m)) {
            Icon(androidx.compose.material.icons.Icons.Outlined.Key, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(
                providerLimitText(limit),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f).padding(horizontal = VentusSpacing.s, vertical = VentusSpacing.s)
            )
            if (openSettings != null) {
                androidx.compose.material3.TextButton(onClick = { openSettings(limit.providerId) }) {
                    Text(stringResource(R.string.menu_settings))
                }
            }
            androidx.compose.material3.IconButton(onClick = { dismissed = true }) {
                Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.dismiss), modifier = Modifier.size(16.dp))
            }
        }
    }
}

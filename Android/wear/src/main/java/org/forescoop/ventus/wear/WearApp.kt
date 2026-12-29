package org.forescoop.ventus.wear

import org.forescoop.ventus.data.location.ForecastLocations
import android.app.RemoteInput
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Umbrella
import androidx.compose.material.icons.outlined.Waves
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.CircularProgressIndicator
import androidx.wear.compose.material3.CompactButton
import androidx.wear.compose.material3.FilledTonalButton
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.IconButton
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.LocalContentColor
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.RadioButton
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SwitchButton
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.TimeText
import androidx.wear.compose.navigation.SwipeDismissableNavHost
import androidx.wear.compose.navigation.composable
import androidx.wear.compose.navigation.rememberSwipeDismissableNavController
import androidx.wear.input.RemoteInputIntentHelper
import java.util.Locale
import kotlin.math.roundToInt
import org.forescoop.ventus.data.remote.RemoteSettings
import org.forescoop.ventus.data.model.MIX_MODEL_ID
import org.forescoop.ventus.data.model.SpotForecast
import org.forescoop.ventus.ui.common.ForecastDateFormatter
import org.forescoop.ventus.ui.common.Knots
import org.forescoop.ventus.ui.common.Temperature
import org.forescoop.ventus.ui.common.TemperatureUnit
import org.forescoop.ventus.ui.common.WindSpeedUnit
import org.forescoop.ventus.ui.common.conditionImageVector
import org.forescoop.ventus.ui.common.use24HourClock

private object Routes {
    const val DASHBOARD = "dashboard"
    const val HOURS = "hours"
    const val SPOTS = "spots"
    const val SETTINGS = "settings"
    const val THEME = "theme"
    const val MODELS = "models"
}

private const val SEARCH_KEY = "spot_search"

@Composable
fun WearApp(viewModel: WearForecastViewModel = viewModel()) {
    val state by viewModel.state.collectAsState()
    val navController = rememberSwipeDismissableNavController()
    val colorScheme = remember(state.palette) { state.palette.colorScheme() }
    MaterialTheme(colorScheme = colorScheme) {
        AppScaffold(timeText = { TimeText() }) {
            SwipeDismissableNavHost(navController = navController, startDestination = Routes.DASHBOARD) {
                composable(Routes.DASHBOARD) {
                    DashboardScreen(
                        state = state,
                        onRefresh = { viewModel.load(force = true) },
                        onHours = { navController.navigate(Routes.HOURS) },
                        onSpots = { navController.navigate(Routes.SPOTS) },
                        onSettings = { navController.navigate(Routes.SETTINGS) },
                        onModels = { navController.navigate(Routes.MODELS) }
                    )
                }
                composable(Routes.HOURS) {
                    HoursScreen(state) { hour ->
                        viewModel.selectHour(hour)
                        navController.popBackStack()
                    }
                }
                composable(Routes.SPOTS) {
                    SpotsScreen(
                        state = state,
                        onSelect = { spot ->
                            viewModel.selectSpot(spot)
                            navController.popBackStack(Routes.DASHBOARD, inclusive = false)
                        },
                        onRemove = viewModel::removeSpot,
                        onSearch = viewModel::search,
                        onClearSearch = viewModel::clearSearch
                    )
                }
                composable(Routes.SETTINGS) {
                    SettingsScreen(
                        state = state,
                        actions = SettingsActions(
                            onWind = viewModel::cycleWindUnit,
                            onTemperature = viewModel::cycleTemperatureUnit,
                            onPressure = viewModel::cyclePressureUnit,
                            onPrecipitation = viewModel::cyclePrecipitationUnit,
                            onWave = viewModel::cycleWaveUnit,
                            onResetUnits = viewModel::resetUnits,
                            onTheme = { navController.navigate(Routes.THEME) },
                            onModels = { navController.navigate(Routes.MODELS) },
                            onToggleProvider = viewModel::toggleProvider
                        )
                    )
                }
                composable(Routes.THEME) {
                    ThemeScreen(state.palette) { palette ->
                        viewModel.selectPalette(palette)
                        navController.popBackStack()
                    }
                }
                composable(Routes.MODELS) {
                    ModelsScreen(state, viewModel::toggleModel)
                }
            }
        }
    }
}

@Composable
private fun DashboardScreen(
    state: WearUiState,
    onRefresh: () -> Unit,
    onHours: () -> Unit,
    onSpots: () -> Unit,
    onSettings: () -> Unit,
    onModels: () -> Unit
) {
    val listState = rememberTransformingLazyColumnState()
    val forecast = state.forecast?.takeIf { it.idSpot == state.selectedId }
    ScreenScaffold(scrollState = listState) { contentPadding ->
        TransformingLazyColumn(state = listState, contentPadding = contentPadding, horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxSize()) {
            item {
                Text(
                    state.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            when {
                forecast != null -> {
                    val hours = forecast.upcomingHours()
                    val current = hours.firstOrNull { it.hour == state.selectedHour } ?: hours.firstOrNull()
                    if (current != null) {
                        item { Text(forecast.hourLabel(current.hour, use24HourClock()), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        item { WindSummary(current, state.windUnit) }
                        item { ConditionRow(current, state.temperatureUnit) }
                        val rain = precipitationText(current.precipitationMillimeters, state.precipitationUnit)
                        val pressure = pressureText(current.pressureHectopascals, state.pressureUnit)
                        val waves = waveText(current.waveMeters, state.waveUnit)
                        if (rain != null || pressure != null || waves != null) item {
                            Row(horizontalArrangement = Arrangement.spacedBy(if (waves != null) 6.dp else 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                rain?.let { DetailValue(Icons.Outlined.Umbrella, stringResource(R.string.wear_precipitation), it) }
                                pressure?.let { DetailValue(Icons.Outlined.Speed, stringResource(R.string.wear_pressure), it) }
                                waves?.let { DetailValue(Icons.Outlined.Waves, stringResource(R.string.wear_wave_height), it) }
                            }
                        }
                    }
                }
                state.loading -> item { CircularProgressIndicator(modifier = Modifier.size(32.dp)) }
                state.failed -> item {
                    Text(stringResource(R.string.wear_unavailable), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall)
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                    ActionIcon(Icons.Outlined.Schedule, stringResource(R.string.wear_hours), onHours, enabled = forecast != null)
                    ActionIcon(Icons.Outlined.Place, stringResource(R.string.wear_spots), onSpots)
                    ActionIcon(Icons.Outlined.Refresh, stringResource(R.string.wear_refresh), onRefresh)
                    ActionIcon(Icons.Outlined.Settings, stringResource(R.string.wear_settings), onSettings)
                }
            }
            if (forecast != null) item {
                CompactButton(
                    onClick = onModels,
                    icon = { Icon(Icons.Outlined.Layers, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    colors = ButtonDefaults.filledTonalButtonColors()
                ) {
                    Text(modelLabel(forecast, state), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun modelLabel(forecast: SpotForecast, state: WearUiState): String {
    val model = forecast.forecastModel?.model
    if (model == null || model == MIX_MODEL_ID) return stringResource(R.string.wear_ventus_mix)
    return state.provider.model(model)?.name ?: forecast.forecastModel?.info?.modelName ?: model
}

@Composable
private fun DetailValue(icon: ImageVector, label: String, value: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = "$label $value" }
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
        Text(value, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

@Composable
private fun ActionIcon(icon: ImageVector, label: String, onClick: () -> Unit, enabled: Boolean = true) {
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(36.dp)) {
        Icon(icon, contentDescription = label)
    }
}

@Composable
private fun WindSummary(hour: WearHour, unit: WindSpeedUnit) {
    val wind = windText(hour.windKnots, unit)
    val gust = windText(hour.gustKnots, unit)
    val direction = hour.directionName ?: ""
    val description = stringResource(R.string.wear_wind_description, wind, unit.label, gust, direction)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = description }
    ) {
        DirectionArrow(hour.directionDegrees, Modifier.size(30.dp))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(wind, style = MaterialTheme.typography.displayMedium, color = MaterialTheme.colorScheme.primary)
                Text(" ${unit.label}", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(bottom = 6.dp))
            }
            Text(
                stringResource(R.string.wear_gust_direction, gust, direction),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ConditionRow(hour: WearHour, unit: TemperatureUnit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(conditionImageVector(hour.symbolName), contentDescription = null, modifier = Modifier.size(22.dp))
        Text(temperatureText(hour.temperatureCelsius, unit), style = MaterialTheme.typography.titleLarge)
    }
}

@Composable
private fun DirectionArrow(degrees: Double?, modifier: Modifier = Modifier, tint: Color = MaterialTheme.colorScheme.primary) {
    if (degrees == null) {
        Box(modifier)
        return
    }
    Icon(
        Icons.Filled.Navigation,
        contentDescription = null,
        tint = tint,
        modifier = modifier.rotate((degrees + 180).toFloat())
    )
}

@Composable
private fun HoursScreen(state: WearUiState, onSelect: (String) -> Unit) {
    val forecast = state.forecast ?: return
    val hours = forecast.upcomingHours()
    val listState = rememberTransformingLazyColumnState()
    ScreenScaffold(scrollState = listState) { contentPadding ->
        TransformingLazyColumn(state = listState, contentPadding = contentPadding, horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxSize()) {
            item {
                ListHeader {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(stringResource(R.string.wear_hours))
                        ForecastDateFormatter.zoneLabel(forecast.tz)?.let {
                            Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            hours.forEach { hour ->
                item {
                    HourButton(forecast, hour, state, onSelect)
                }
            }
        }
    }
}

@Composable
private fun HourButton(forecast: SpotForecast, hour: WearHour, state: WearUiState, onSelect: (String) -> Unit) {
    val selected = hour.hour == (state.selectedHour ?: forecast.upcomingHours(1).firstOrNull()?.hour)
    val colors = if (selected) ButtonDefaults.buttonColors() else ButtonDefaults.filledTonalButtonColors()
    Button(
        onClick = { onSelect(hour.hour) },
        colors = colors,
        modifier = Modifier.fillMaxWidth(),
        icon = { DirectionArrow(hour.directionDegrees, Modifier.size(20.dp), tint = LocalContentColor.current) },
        secondaryLabel = {
            val lines = hourDetailLines(
                "${windText(hour.windKnots, state.windUnit)}/${windText(hour.gustKnots, state.windUnit)} ${state.windUnit.label}",
                hour.directionName ?: "",
                temperatureText(hour.temperatureCelsius, state.temperatureUnit),
                precipitationText(hour.precipitationMillimeters, state.precipitationUnit),
                pressureText(hour.pressureHectopascals, state.pressureUnit),
                waveText(hour.waveMeters, state.waveUnit)
            )
            Column {
                lines.forEach { Text(it, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
        }
    ) {
        Text(forecast.hourLabel(hour.hour, use24HourClock()), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

internal fun hourDetailLines(wind: String, direction: String, temperature: String, rain: String?, pressure: String?, waves: String?): List<String> =
    listOf(listOf(wind, direction), listOfNotNull(temperature, rain), listOfNotNull(pressure, waves))
        .filter { it.isNotEmpty() }
        .map { line -> line.joinToString(" · ") { it.replace(' ', '\u00A0') } }

@Composable
private fun SpotsScreen(
    state: WearUiState,
    onSelect: (WearSpot) -> Unit,
    onRemove: (WearSpot) -> Unit,
    onSearch: (String) -> Unit,
    onClearSearch: () -> Unit
) {
    val context = LocalContext.current
    val searchLabel = stringResource(R.string.wear_search)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val text = result.data?.let { RemoteInput.getResultsFromIntent(it) }?.getCharSequence(SEARCH_KEY)?.toString()
        if (!text.isNullOrBlank()) onSearch(text)
    }
    val listState = rememberTransformingLazyColumnState()
    ScreenScaffold(scrollState = listState) { contentPadding ->
        TransformingLazyColumn(state = listState, contentPadding = contentPadding, horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxSize()) {
            item { ListHeader { Text(stringResource(R.string.wear_spots)) } }
            item {
                FilledTonalButton(
                    onClick = {
                        val intent: Intent = RemoteInputIntentHelper.createActionRemoteInputIntent()
                        RemoteInputIntentHelper.putRemoteInputsExtra(
                            intent,
                            listOf(RemoteInput.Builder(SEARCH_KEY).setLabel(searchLabel).build())
                        )
                        launcher.launch(intent)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    icon = { Icon(Icons.Outlined.Search, contentDescription = null) }
                ) { Text(searchLabel) }
            }
            val results = state.searchResults
            if (state.searching) {
                item { CircularProgressIndicator(modifier = Modifier.size(28.dp)) }
            } else if (results != null) {
                if (results.isEmpty()) {
                    item { Text(stringResource(R.string.wear_no_results), style = MaterialTheme.typography.bodySmall) }
                }
                results.forEach { spot ->
                    item {
                        Button(
                            onClick = { onSelect(spot) },
                            modifier = Modifier.fillMaxWidth(),
                            icon = { Icon(Icons.Outlined.Add, contentDescription = null) }
                        ) { Text(spot.name, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                    }
                }
                item {
                    IconButton(onClick = onClearSearch) {
                        Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.wear_clear_search))
                    }
                }
            }
            if (results == null && !state.searching) {
                state.spots.forEach { spot ->
                    item {
                        val selected = spot.id == state.selectedId
                        Button(
                            onClick = { onSelect(spot) },
                            onLongClick = { if (state.spots.size > 1) onRemove(spot) },
                            onLongClickLabel = stringResource(R.string.wear_remove),
                            colors = if (selected) ButtonDefaults.buttonColors() else ButtonDefaults.filledTonalButtonColors(),
                            modifier = Modifier.fillMaxWidth(),
                            icon = { Icon(Icons.Outlined.Place, contentDescription = null) },
                            secondaryLabel = if (state.spots.size > 1) {
                                { Text(stringResource(R.string.wear_long_press_remove), maxLines = 1) }
                            } else null
                        ) { Text(spot.name.ifBlank { ForecastLocations.city(spot.id)?.name ?: spot.id }, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                    }
                }
            }
        }
    }
}

class SettingsActions(
    val onWind: () -> Unit,
    val onTemperature: () -> Unit,
    val onPressure: () -> Unit,
    val onPrecipitation: () -> Unit,
    val onWave: () -> Unit,
    val onResetUnits: () -> Unit,
    val onTheme: () -> Unit,
    val onModels: () -> Unit,
    val onToggleProvider: (String) -> Unit
)

@Composable
private fun SettingButton(title: String, value: String, onClick: () -> Unit, icon: ImageVector? = null) {
    FilledTonalButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        icon = icon?.let { { Icon(it, contentDescription = null) } },
        secondaryLabel = { Text(value, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    ) { Text(title, maxLines = 2, overflow = TextOverflow.Ellipsis) }
}

@Composable
private fun FooterText(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        textAlign = TextAlign.Center,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun SettingsScreen(state: WearUiState, actions: SettingsActions) {
    val listState = rememberTransformingLazyColumnState()
    ScreenScaffold(scrollState = listState) { contentPadding ->
        TransformingLazyColumn(state = listState, contentPadding = contentPadding, horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxSize()) {
            item { ListHeader { Text(stringResource(R.string.wear_settings)) } }
            item { SettingButton(stringResource(R.string.wear_wind_unit), state.windUnit.label, actions.onWind) }
            item { SettingButton(stringResource(R.string.wear_temperature_unit), state.temperatureUnit.label, actions.onTemperature) }
            item { SettingButton(stringResource(R.string.wear_pressure_unit), state.pressureUnit.label, actions.onPressure) }
            item { SettingButton(stringResource(R.string.wear_precipitation_unit), state.precipitationUnit.label, actions.onPrecipitation) }
            item { SettingButton(stringResource(R.string.wear_wave_unit), state.waveUnit.label, actions.onWave) }
            item { SettingButton(stringResource(R.string.wear_reset_units), stringResource(R.string.wear_reset_units_detail), actions.onResetUnits) }
            item { SettingButton(stringResource(R.string.wear_theme), stringResource(state.palette.label), actions.onTheme, Icons.Outlined.Palette) }
            item {
                SettingButton(
                    stringResource(R.string.wear_forecast_models),
                    pluralStringResource(R.plurals.wear_models_selected, state.selectedModelIds.size, state.selectedModelIds.size, state.provider.models.size),
                    actions.onModels,
                    Icons.Outlined.Layers
                )
            }
            if (state.providers.size > 1) {
                item { ListHeader { Text(stringResource(R.string.wear_forecast_providers)) } }
                val enabledIds = state.enabledProviderIds
                state.providers.forEach { provider ->
                    item {
                        val isOn = provider.id in enabledIds
                        SwitchButton(
                            checked = isOn,
                            onCheckedChange = { actions.onToggleProvider(provider.id) },
                            enabled = !(isOn && enabledIds.size == 1),
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(provider.name, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                        )
                    }
                }
                item { FooterText(stringResource(R.string.wear_at_least_one_provider)) }
            }
            item { ListHeader { Text(stringResource(R.string.wear_tips)) } }
            listOf(R.string.wear_tip_spots, R.string.wear_tip_hours, R.string.wear_tip_tile).forEach { tip ->
                item {
                    Text(
                        stringResource(tip),
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            item {
                Text(
                    RemoteSettings.current.websiteUrl.removePrefix("https://").trimEnd('/'),
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            item {
                Text(
                    stringResource(R.string.wear_independent),
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            item {
                Text(
                    stringResource(R.string.wear_attribution),
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            item {
                Text(
                    stringResource(R.string.wear_attribution_metno),
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ThemeScreen(selected: WearPalette, onSelect: (WearPalette) -> Unit) {
    val listState = rememberTransformingLazyColumnState()
    ScreenScaffold(scrollState = listState) { contentPadding ->
        TransformingLazyColumn(state = listState, contentPadding = contentPadding, horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxSize()) {
            item { ListHeader { Text(stringResource(R.string.wear_theme)) } }
            WearPalette.entries.forEach { palette ->
                item {
                    RadioButton(
                        selected = palette == selected,
                        onSelect = { onSelect(palette) },
                        modifier = Modifier.fillMaxWidth(),
                        icon = {
                            Box(
                                Modifier
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(palette.accent ?: MaterialTheme.colorScheme.primary)
                            )
                        },
                        label = { Text(stringResource(palette.label), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ModelsScreen(state: WearUiState, onToggle: (String) -> Unit) {
    val listState = rememberTransformingLazyColumnState()
    val provider = state.provider
    val selected = state.selectedModelIds.toSet()
    val showsProvider = state.enabledProviderIds.size > 1
    ScreenScaffold(scrollState = listState) { contentPadding ->
        TransformingLazyColumn(state = listState, contentPadding = contentPadding, horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxSize()) {
            item { ListHeader { Text(stringResource(R.string.wear_forecast_models), textAlign = TextAlign.Center) } }
            provider.models.forEach { model ->
                item {
                    val isOn = model.id in selected
                    SwitchButton(
                        checked = isOn,
                        onCheckedChange = { onToggle(model.id) },
                        enabled = !(isOn && selected.size == 1),
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(model.name, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                        secondaryLabel = if (showsProvider) {
                            { Text(model.provider, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        } else null
                    )
                }
            }
            item { FooterText(stringResource(R.string.wear_at_least_one_model)) }
        }
    }
}

fun windText(knots: Double?, unit: WindSpeedUnit): String =
    knots?.let { Knots(it).value(unit).roundToInt().toString() } ?: ""

fun temperatureText(celsius: Double?, unit: TemperatureUnit, locale: Locale = Locale.getDefault()): String =
    celsius?.let { String.format(locale, "%.0f%s", Temperature(it).value(unit), unit.label) } ?: ""

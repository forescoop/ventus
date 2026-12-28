//
//  SettingsScreen.kt
//  Ventus
//
//  Created by Javier Fuchs on 2026-08-20.
//  Copyright © 2026 Mobile Patagonia. All rights reserved.
//

package org.forescoop.ventus.ui.settings

import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Functions
import org.forescoop.ventus.data.model.PrecipitationMixMode
import org.forescoop.ventus.ui.R as UiR
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.automirrored.outlined.ShowChart
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.automirrored.outlined.ViewQuilt
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import org.forescoop.ventus.ui.theme.VentusSpacing
import kotlin.math.roundToInt
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import org.forescoop.ventus.R
import org.forescoop.ventus.VentusApplication
import org.forescoop.ventus.ui.common.LambdaViewModelFactory
import org.forescoop.ventus.ui.common.TemperatureUnit
import org.forescoop.ventus.ui.common.WindSpeedUnit
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.gestures.scrollBy


private const val FORECAST_ALERTS_ENABLED = false
private const val SEVERE_WEATHER_ALERTS_ENABLED = false

@Composable
private fun rememberSettingsViewModel(): SettingsViewModel {
    val application = LocalContext.current.applicationContext as VentusApplication
    return viewModel(factory = LambdaViewModelFactory { SettingsViewModel(application, application.analytics) })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel = rememberSettingsViewModel(),
    focusedProviderId: String? = null,
    onNavigateBack: () -> Unit
) {
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    LaunchedEffect(focusedProviderId) {
        val id = focusedProviderId ?: return@LaunchedEffect
        viewModel.turnOnProvider(id)
        repeat(40) {
            val item = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == PROVIDERS_ITEM_KEY }
            if (item != null) {
                listState.animateScrollToItem(item.index)
                return@LaunchedEffect
            }
            if (!listState.canScrollForward) return@LaunchedEffect
            listState.scrollBy(listState.layoutInfo.viewportSize.height * 0.8f)
        }
    }
    val windUnit by viewModel.windUnit.collectAsState()
    val windDirectionStyle by viewModel.windDirectionStyle.collectAsState()
    val tempUnit by viewModel.tempUnit.collectAsState()
    val pressureUnit by viewModel.pressureUnit.collectAsState()
    val precipitationUnit by viewModel.precipitationUnit.collectAsState()
    val waveHeightUnit by viewModel.waveHeightUnit.collectAsState()
    val gridHourStep by viewModel.gridHourStep.collectAsState()
    val disabledProviderIds by viewModel.disabledProviderIds.collectAsState()
    val optedInProviderIds by viewModel.optedInProviderIds.collectAsState()
    val providerKeyRevision by viewModel.providerKeyRevision.collectAsState()
    val appearanceMode by viewModel.appearanceMode.collectAsState()
    val themeType by viewModel.themeType.collectAsState()
    val languageCode by viewModel.languageCode.collectAsState()
    val severeWeatherAlerts by viewModel.severeWeatherAlerts.collectAsState()
    val moonPhases by viewModel.moonPhases.collectAsState()
    val showsRainAgreement by viewModel.showsRainAgreement.collectAsState()
    val precipitationMixMode by viewModel.precipitationMixMode.collectAsState()
    val forecastView by viewModel.forecastView.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title), fontWeight = FontWeight.Bold) },
                actions = {
                    Button(
                        onClick = onNavigateBack,
                        shape = RoundedCornerShape(20.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant, contentColor = MaterialTheme.colorScheme.onSurfaceVariant)
                    ) {
                        Text(stringResource(R.string.done), fontWeight = FontWeight.Bold)
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(VentusSpacing.l),
            verticalArrangement = Arrangement.spacedBy(VentusSpacing.xl)
        ) {
            item {
                SettingsSection(
                    title = stringResource(R.string.settings_layout),
                    footer = stringResource(R.string.settings_layout_footer)
                ) {
                    listOf(
                        Triple("dashboard", R.string.menu_dashboard, Icons.AutoMirrored.Outlined.ViewQuilt),
                        Triple("grid", R.string.menu_grid, Icons.Outlined.TableChart),
                        Triple("graph", R.string.menu_graph, Icons.AutoMirrored.Outlined.ShowChart),
                        Triple("overview", R.string.menu_overview, Icons.Outlined.GridView)
                    ).forEach { (mode, label, icon) ->
                        SettingsOptionRow(
                            title = stringResource(label),
                            icon = icon,
                            isSelected = forecastView == mode,
                            onClick = { viewModel.setForecastView(mode) }
                        )
                    }
                }
            }

            item {
                SettingsSection(
                    title = stringResource(R.string.forecast_hours),
                    footer = stringResource(R.string.forecast_hours_footer)
                ) {
                    val stepLabel = if (gridHourStep == 1) stringResource(R.string.settings_hourly) else stringResource(R.string.every_x_hours, gridHourStep)
                    val stepTitle = stringResource(R.string.settings_forecast_hour_step)
                    Text(
                        stepLabel,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = VentusSpacing.l, vertical = VentusSpacing.s)
                    )
                    Slider(
                        value = gridHourStep.toFloat(),
                        onValueChange = { viewModel.setGridHourStep(it.roundToInt()) },
                        valueRange = 1f..6f,
                        steps = 4,
                        modifier = Modifier
                            .padding(horizontal = VentusSpacing.l)
                            .semantics { contentDescription = stepTitle; stateDescription = stepLabel }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = VentusSpacing.l, vertical = VentusSpacing.xs),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("1", style = MaterialTheme.typography.labelLarge, modifier = Modifier.clearAndSetSemantics { })
                        Text("6", style = MaterialTheme.typography.labelLarge, modifier = Modifier.clearAndSetSemantics { })
                    }
                }
            }

            item {
                SettingsSection(
                    title = stringResource(R.string.settings_display),
                    footer = stringResource(R.string.appearance_footer)
                ) {
                    listOf(
                        "System" to R.string.system,
                        "Light" to R.string.light,
                        "Dark" to R.string.dark
                    ).forEach { (mode, resId) ->
                        val icon = when (mode) {
                            "System" -> Icons.Outlined.Contrast
                            "Light" -> Icons.Outlined.WbSunny
                            else -> Icons.Outlined.Nightlight
                        }
                        SettingsOptionRow(
                            title = stringResource(resId),
                            icon = icon,
                            isSelected = appearanceMode == mode,
                            onClick = { viewModel.setAppearanceMode(mode) }
                        )
                    }
                }
            }

            item {
                SettingsSection(
                    title = stringResource(R.string.settings_astronomy),
                    footer = stringResource(R.string.settings_astronomy_footer)
                ) {
                    SettingsToggleRow(
                        title = stringResource(R.string.settings_moon_phases),
                        checked = moonPhases,
                        onCheckedChange = { viewModel.setMoonPhases(it) }
                    )
                }
            }

            item {
                SettingsSection(
                    title = stringResource(R.string.settings_rain),
                    footer = stringResource(R.string.settings_rain_footer)
                ) {
                    SettingsToggleRow(
                        title = stringResource(R.string.settings_rain_agreement),
                        checked = showsRainAgreement,
                        onCheckedChange = { viewModel.setShowsRainAgreement(it) }
                    )
                    Text(
                        stringResource(R.string.settings_rain_mix),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 4.dp)
                    )
                    listOf(
                        PrecipitationMixMode.MEDIAN to R.string.settings_rain_mix_median,
                        PrecipitationMixMode.AVERAGE to R.string.settings_rain_mix_average
                    ).forEach { (mode, resId) ->
                        SettingsOptionRow(
                            title = stringResource(resId),
                            icon = if (mode == PrecipitationMixMode.MEDIAN) Icons.Outlined.Functions else Icons.Outlined.Tune,
                            isSelected = precipitationMixMode == mode,
                            onClick = { viewModel.setPrecipitationMixMode(mode) }
                        )
                    }
                    org.forescoop.ventus.ui.guide.GuideButton(
                        org.forescoop.ventus.ui.guide.GuideChapter.RAIN,
                        label = stringResource(R.string.guide_rain_link),
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }
            }

            item {
                SettingsSection(
                    title = stringResource(R.string.appearance),
                    footer = stringResource(R.string.theme_footer)
                ) {
                    listOf(
                        "System" to R.string.system,
                        "Liquid Glass" to R.string.liquid_glass,
                        "Ocean" to R.string.ocean,
                        "Forest" to R.string.forest,
                        "Sunset" to R.string.sunset,
                        "Arctic" to R.string.arctic,
                        "Lavender" to R.string.lavender,
                        "Desert" to R.string.desert
                    ).forEach { (theme, resId) ->
                        SettingsOptionRow(
                            title = stringResource(resId),
                            icon = Icons.Outlined.Palette,
                            isSelected = themeType == theme,
                            onClick = { viewModel.setThemeType(theme) }
                        )
                    }
                }
            }

            item {
                SettingsSection(
                    title = stringResource(R.string.language),
                    footer = stringResource(R.string.language_footer)
                ) {
                    val languages = listOf(
                        "System" to "System",
                        "English (US)" to "en-US",
                        "Español (España)" to "es-ES",
                        "Deutsch" to "de-DE",
                        "Français" to "fr-FR",
                        "Português (Brasil)" to "pt-BR"
                    )
                    languages.forEach { (label, code) ->
                        SettingsOptionRow(
                            title = label,
                            icon = Icons.Outlined.Language,
                            isSelected = languageCode == code,
                            onClick = { viewModel.setLanguageCode(code) }
                        )
                    }
                }
            }

            if (org.forescoop.ventus.EnabledForecastProviders.allowsChoosing) item(key = PROVIDERS_ITEM_KEY) {
                SettingsSection(
                    title = stringResource(R.string.settings_forecast_providers),
                    footer = stringResource(R.string.settings_forecast_providers_footer)
                ) {
                    val providers = org.forescoop.ventus.data.provider.ForecastProviderRegistry.providers
                    providers.forEach { provider ->
                        val isOn = org.forescoop.ventus.EnabledForecastProviders.isOn(provider.id, providers, disabledProviderIds, optedInProviderIds)
                        SettingsToggleRow(
                            title = provider.name,
                            checked = isOn,
                            enabled = !isOn || org.forescoop.ventus.EnabledForecastProviders.canTurnOff(provider.id, providers, disabledProviderIds),
                            onCheckedChange = { viewModel.toggleProvider(provider.id) }
                        )
                        if ((provider.requiresApiKey || provider.acceptsApiKey) && isOn) {
                            ProviderApiKeyField(provider, providerKeyRevision, viewModel)
                        }
                    }
                }
            }

            if (SEVERE_WEATHER_ALERTS_ENABLED) item {
                SettingsSection(
                    title = stringResource(R.string.notifications),
                    footer = stringResource(R.string.notifications_footer)
                ) {
                    SettingsToggleRow(
                        title = stringResource(R.string.severe_weather_alerts),
                        checked = severeWeatherAlerts,
                        onCheckedChange = { viewModel.setSevereWeatherAlerts(it) }
                    )
                    if (FORECAST_ALERTS_ENABLED) {
                        SettingsNavItemRow(
                            title = stringResource(R.string.forecast_alerts),
                            icon = Icons.Outlined.Notifications,
                            onClick = { }
                        )
                    }
                }
            }
            
            item {
                SettingsSection(title = stringResource(R.string.units)) {
                    Text(
                        stringResource(R.string.wind_speed),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = VentusSpacing.l, vertical = VentusSpacing.s)
                    )
                    WindSpeedUnit.entries.forEach { unit ->
                        SettingsOptionRow(
                            title = unit.label,
                            icon = Icons.Outlined.Air,
                            isSelected = windUnit == unit,
                            onClick = { viewModel.setWindUnit(unit) }
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        stringResource(R.string.wind_direction),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = VentusSpacing.l, vertical = VentusSpacing.s)
                    )
                    org.forescoop.ventus.ui.common.WindDirectionStyle.entries.forEach { style ->
                        SettingsOptionRow(
                            title = stringResource(style.titleRes),
                            icon = Icons.Outlined.Navigation,
                            isSelected = windDirectionStyle == style,
                            onClick = { viewModel.setWindDirectionStyle(style) }
                        )
                    }
                    Text(
                        stringResource(R.string.wind_direction_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = VentusSpacing.l, vertical = VentusSpacing.s)
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        stringResource(UiR.string.temperature),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = VentusSpacing.l, vertical = VentusSpacing.s)
                    )
                    TemperatureUnit.entries.forEach { unit ->
                        SettingsOptionRow(
                            title = unit.label,
                            icon = Icons.Outlined.DeviceThermostat,
                            isSelected = tempUnit == unit,
                            onClick = { viewModel.setTempUnit(unit) }
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        stringResource(UiR.string.pressure),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = VentusSpacing.l, vertical = VentusSpacing.s)
                    )
                    org.forescoop.ventus.ui.common.PressureUnit.entries.forEach { unit ->
                        SettingsOptionRow(
                            title = unit.label,
                            icon = Icons.Outlined.Compress,
                            isSelected = pressureUnit == unit,
                            onClick = { viewModel.setPressureUnit(unit) }
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        stringResource(R.string.precipitation),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = VentusSpacing.l, vertical = VentusSpacing.s)
                    )
                    org.forescoop.ventus.ui.common.PrecipitationUnit.entries.forEach { unit ->
                        SettingsOptionRow(
                            title = unit.label,
                            icon = Icons.Outlined.BeachAccess,
                            isSelected = precipitationUnit == unit,
                            onClick = { viewModel.setPrecipitationUnit(unit) }
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        stringResource(R.string.wave_height),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = VentusSpacing.l, vertical = VentusSpacing.s)
                    )
                    org.forescoop.ventus.ui.common.WaveHeightUnit.entries.forEach { unit ->
                        SettingsOptionRow(
                            title = unit.label,
                            icon = Icons.Outlined.Water,
                            isSelected = waveHeightUnit == unit,
                            onClick = { viewModel.setWaveHeightUnit(unit) }
                        )
                    }
                    TextButton(
                        onClick = viewModel::resetUnits,
                        modifier = Modifier.padding(horizontal = VentusSpacing.s)
                    ) {
                        Text(stringResource(R.string.models_reset_defaults))
                    }
                }
            }
            
            item { Spacer(modifier = Modifier.height(32.dp)) }
        }
    }
}

@Composable
private fun ProviderApiKeyField(
    provider: org.forescoop.ventus.data.provider.ForecastProvider,
    keyRevision: Int,
    viewModel: SettingsViewModel
) {
    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
    var draft by remember(provider.id) { mutableStateOf("") }
    val hasKey = remember(provider.id, keyRevision) { viewModel.hasProviderApiKey(provider.id) }
    val save = {
        val key = draft.trim()
        if (key.isNotEmpty()) {
            viewModel.setProviderApiKey(provider.id, key)
            draft = ""
        }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = VentusSpacing.l, vertical = VentusSpacing.xs),
        verticalArrangement = Arrangement.spacedBy(VentusSpacing.s)
    ) {
        if (hasKey) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Key, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    text = stringResource(R.string.provider_api_key_saved),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 6.dp)
                )
            }
        }
        OutlinedTextField(
            value = draft,
            onValueChange = { draft = it },
            label = { Text(stringResource(R.string.provider_api_key)) },
            singleLine = true,
            visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                keyboardType = androidx.compose.ui.text.input.KeyboardType.Password,
                autoCorrectEnabled = false,
                imeAction = androidx.compose.ui.text.input.ImeAction.Done
            ),
            keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { save() }),
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(VentusSpacing.m)) {
            androidx.compose.material3.Button(onClick = save, enabled = draft.isNotBlank(), modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.provider_api_key_save))
            }
            if (hasKey) {
                androidx.compose.material3.OutlinedButton(
                    onClick = {
                        viewModel.setProviderApiKey(provider.id, null)
                        draft = ""
                    },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(stringResource(R.string.provider_api_key_remove))
                }
            }
        }
        provider.apiKeyUrl?.let { url ->
            TextButton(onClick = { runCatching { uriHandler.openUri(url) } }, modifier = Modifier.padding(top = VentusSpacing.xs)) {
                Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                Text(stringResource(R.string.provider_api_key_get), modifier = Modifier.padding(start = 6.dp))
            }
        }
        when (provider) {
            is org.forescoop.ventus.accuweather.AccuWeatherForecastProvider -> Triple(provider.callsThisMonth, provider.monthlyLimit, R.string.provider_calls_this_month)
            is org.forescoop.ventus.pirateweather.PirateWeatherForecastProvider -> Triple(provider.callsThisMonth, provider.monthlyLimit, R.string.provider_calls_this_month)
            is org.forescoop.ventus.stormglass.StormglassForecastProvider -> Triple(provider.callsToday, provider.dailyLimit, R.string.provider_calls_today)
            else -> null
        }?.let { (calls, limit, text) ->
            val format = remember { java.text.NumberFormat.getIntegerInstance() }
            Text(
                text = stringResource(text, format.format(calls), format.format(limit)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = stringResource(if (provider.requiresApiKey) R.string.provider_api_key_footer else R.string.provider_api_key_optional_footer, provider.name),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
        )
    }
}

@Composable
fun SettingsSection(
    title: String,
    footer: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                .padding(vertical = 4.dp),
            content = content
        )
        if (footer != null) {
            Text(
                text = footer,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.padding(top = 8.dp, start = 4.dp, end = 4.dp)
            )
        }
    }
}

private val org.forescoop.ventus.ui.common.WindDirectionStyle.titleRes: Int
    get() = when (this) {
        org.forescoop.ventus.ui.common.WindDirectionStyle.ARROW -> R.string.wind_direction_arrow
        org.forescoop.ventus.ui.common.WindDirectionStyle.STRENGTH -> R.string.wind_direction_strength
        org.forescoop.ventus.ui.common.WindDirectionStyle.LETTERS -> R.string.wind_direction_letters
        org.forescoop.ventus.ui.common.WindDirectionStyle.DEGREES -> R.string.wind_direction_degrees
    }

@Composable
fun SettingsOptionRow(
    title: String,
    icon: ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = VentusSpacing.l, vertical = VentusSpacing.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(start = 16.dp).weight(1f)
        )
        if (isSelected) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
fun SettingsToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(horizontal = VentusSpacing.l, vertical = VentusSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled
        )
    }
}

@Composable
fun SettingsNavItemRow(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clickable { onClick() }
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(start = 16.dp).weight(1f)
        )
        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
        )
    }
}

private const val PROVIDERS_ITEM_KEY = "forecast_providers"

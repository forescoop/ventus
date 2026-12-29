//
//  SettingsViewModel.kt
//  Ventus
//
//  Created by Javier Fuchs on 2026-08-20.
//  Copyright © 2026 Mobile Patagonia. All rights reserved.
//

package org.forescoop.ventus.ui.settings

import org.forescoop.ventus.data.model.ForecastPrecipitationSettings
import org.forescoop.ventus.data.model.PrecipitationMixMode
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.forescoop.ventus.data.local.PreferenceStore
import org.forescoop.ventus.ui.common.*
import org.forescoop.ventus.ui.widget.ForecastWidgetUpdater
import org.forescoop.ventus.analytics.AnalyticsEvent
import org.forescoop.ventus.analytics.AnalyticsLogging
import org.forescoop.ventus.analytics.log

class SettingsViewModel(application: Application, private val analytics: AnalyticsLogging) : AndroidViewModel(application) {
    private val preferenceStore = PreferenceStore(application)
    private val unitDefaults = ForecastUnitDefaults.system(application)

    val windUnit: StateFlow<WindSpeedUnit> = preferenceStore.getString(PreferenceStore.KEY_WIND_UNIT)
        .map { WindSpeedUnit.fromWindguruPreference(it) ?: unitDefaults.wind }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), unitDefaults.wind)

    val windDirectionStyle: StateFlow<org.forescoop.ventus.ui.common.WindDirectionStyle> = preferenceStore.getString(PreferenceStore.KEY_WIND_DIRECTION_STYLE)
        .map(org.forescoop.ventus.ui.common.WindDirectionStyle::fromPreference)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), org.forescoop.ventus.ui.common.WindDirectionStyle.ARROW)

    val tempUnit: StateFlow<TemperatureUnit> = preferenceStore.getString(PreferenceStore.KEY_TEMP_UNIT)
        .map { TemperatureUnit.fromWindguruPreference(it) ?: unitDefaults.temperature }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), unitDefaults.temperature)

    val pressureUnit: StateFlow<org.forescoop.ventus.ui.common.PressureUnit> = preferenceStore.getString(PreferenceStore.KEY_PRESSURE_UNIT)
        .map { org.forescoop.ventus.ui.common.PressureUnit.fromPreference(it, unitDefaults.pressure) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), unitDefaults.pressure)

    val precipitationUnit: StateFlow<org.forescoop.ventus.ui.common.PrecipitationUnit> = preferenceStore.getString(PreferenceStore.KEY_PRECIP_UNIT)
        .map { org.forescoop.ventus.ui.common.PrecipitationUnit.fromPreference(it, unitDefaults.precipitation) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), unitDefaults.precipitation)

    val waveHeightUnit: StateFlow<org.forescoop.ventus.ui.common.WaveHeightUnit> = preferenceStore.getString(PreferenceStore.KEY_WAVE_HEIGHT_UNIT)
        .map { org.forescoop.ventus.ui.common.WaveHeightUnit.fromPreference(it, unitDefaults.waveHeight) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), unitDefaults.waveHeight)

    val gridHourStep: StateFlow<Int> = preferenceStore.getInt(PreferenceStore.KEY_GRID_HOUR_STEP, 3)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 3)

    val disabledProviderIds: StateFlow<Set<String>> = org.forescoop.ventus.EnabledForecastProviders.disabledIds

    val optedInProviderIds: StateFlow<Set<String>> = org.forescoop.ventus.EnabledForecastProviders.optedInIds

    val providerKeyRevision: StateFlow<Int> = org.forescoop.ventus.EnabledForecastProviders.keyRevision

    val appearanceMode: StateFlow<String> = preferenceStore.getString(PreferenceStore.KEY_APPEARANCE_MODE)
        .map { it ?: "System" }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "System")

    val themeType: StateFlow<String> = preferenceStore.getString(PreferenceStore.KEY_THEME_TYPE)
        .map { it ?: "System" }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "System")

    val languageCode: StateFlow<String> = preferenceStore.getString(PreferenceStore.KEY_LANGUAGE_CODE)
        .map { it ?: "System" }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "System")

    val severeWeatherAlerts: StateFlow<Boolean> = preferenceStore.getBoolean(PreferenceStore.KEY_SEVERE_WEATHER_ALERTS, true)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val moonPhases: StateFlow<Boolean> = preferenceStore.getBoolean(PreferenceStore.KEY_MOON_PHASES, true)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val forecastView: StateFlow<String> = preferenceStore.getString(PreferenceStore.KEY_FORECAST_VIEW)
        .map { it ?: "dashboard" }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "dashboard")

    val showsRainAgreement: StateFlow<Boolean> = ForecastPrecipitationSettings.showsRainAgreement

    val precipitationMixMode: StateFlow<PrecipitationMixMode> = ForecastPrecipitationSettings.mixMode

    fun setShowsRainAgreement(enabled: Boolean) {
        ForecastPrecipitationSettings.showsRainAgreement.value = enabled
        viewModelScope.launch { preferenceStore.saveBoolean(ForecastPrecipitationSettings.KEY_SHOWS_RAIN_AGREEMENT, enabled) }
    }

    fun setPrecipitationMixMode(mode: PrecipitationMixMode) {
        ForecastPrecipitationSettings.mixMode.value = mode
        viewModelScope.launch {
            preferenceStore.saveString(ForecastPrecipitationSettings.KEY_MIX_MODE, mode.key)
            ForecastWidgetUpdater.refresh(getApplication())
        }
    }

    fun setMoonPhases(enabled: Boolean) {
        org.forescoop.ventus.data.model.ForecastMoonCalendar.isEnabled = enabled
        viewModelScope.launch { preferenceStore.saveBoolean(PreferenceStore.KEY_MOON_PHASES, enabled) }
    }

    fun setForecastView(mode: String) {
        viewModelScope.launch { preferenceStore.saveString(PreferenceStore.KEY_FORECAST_VIEW, mode) }
    }

    fun setWindUnit(unit: WindSpeedUnit) {
        viewModelScope.launch {
            preferenceStore.saveString(PreferenceStore.KEY_WIND_UNIT, unit.name.lowercase())
            analytics.log(AnalyticsEvent.UnitChanged("wind_speed", unit.name.lowercase()))
        }
    }

    fun setTempUnit(unit: TemperatureUnit) {
        viewModelScope.launch {
            preferenceStore.saveString(PreferenceStore.KEY_TEMP_UNIT, unit.name.lowercase())
            analytics.log(AnalyticsEvent.UnitChanged("temperature", unit.name.lowercase()))
        }
    }

    fun setPressureUnit(unit: org.forescoop.ventus.ui.common.PressureUnit) {
        viewModelScope.launch {
            val value = when (unit) {
                org.forescoop.ventus.ui.common.PressureUnit.MILLIBARS -> "mbar"
                org.forescoop.ventus.ui.common.PressureUnit.INCHES_OF_MERCURY -> "inHg"
                org.forescoop.ventus.ui.common.PressureUnit.MILLIMETERS_OF_MERCURY -> "mmHg"
                else -> "hPa"
            }
            preferenceStore.saveString(PreferenceStore.KEY_PRESSURE_UNIT, value)
            analytics.log(AnalyticsEvent.UnitChanged("pressure", unit.name.lowercase()))
        }
    }

    fun setPrecipitationUnit(unit: org.forescoop.ventus.ui.common.PrecipitationUnit) {
        viewModelScope.launch {
            preferenceStore.saveString(PreferenceStore.KEY_PRECIP_UNIT, if (unit == org.forescoop.ventus.ui.common.PrecipitationUnit.INCHES) "in" else "mm")
            analytics.log(AnalyticsEvent.UnitChanged("precipitation", unit.name.lowercase()))
        }
    }

    fun setWaveHeightUnit(unit: org.forescoop.ventus.ui.common.WaveHeightUnit) {
        viewModelScope.launch {
            preferenceStore.saveString(PreferenceStore.KEY_WAVE_HEIGHT_UNIT, if (unit == org.forescoop.ventus.ui.common.WaveHeightUnit.FEET) "ft" else "m")
            analytics.log(AnalyticsEvent.UnitChanged("wave_height", unit.name.lowercase()))
        }
    }

    fun setWindDirectionStyle(style: org.forescoop.ventus.ui.common.WindDirectionStyle) {
        viewModelScope.launch { preferenceStore.saveString(PreferenceStore.KEY_WIND_DIRECTION_STYLE, style.key) }
    }

    fun resetUnits() {
        viewModelScope.launch { preferenceStore.resetUnits() }
    }

    fun setGridHourStep(step: Int) {
        viewModelScope.launch {
            preferenceStore.saveInt(PreferenceStore.KEY_GRID_HOUR_STEP, step)
        }
    }

    fun turnOnProvider(id: String) {
        if (!org.forescoop.ventus.EnabledForecastProviders.isOn(id)) toggleProvider(id)
    }

    fun toggleProvider(id: String) {
        val provider = org.forescoop.ventus.data.provider.ForecastProviderRegistry.providers.firstOrNull { it.id == id } ?: return
        if (provider.requiresApiKey) {
            val next = org.forescoop.ventus.EnabledForecastProviders.toggledOptIn(id)
            org.forescoop.ventus.EnabledForecastProviders.setOptedIn(next)
            viewModelScope.launch {
                preferenceStore.saveString(org.forescoop.ventus.EnabledForecastProviders.KEY_ENABLED, org.forescoop.ventus.EnabledForecastProviders.encode(next))
            }
            return
        }
        val next = org.forescoop.ventus.EnabledForecastProviders.toggled(id)
        org.forescoop.ventus.EnabledForecastProviders.setDisabled(next)
        viewModelScope.launch {
            preferenceStore.saveString(org.forescoop.ventus.EnabledForecastProviders.KEY_DISABLED, org.forescoop.ventus.EnabledForecastProviders.encode(next))
        }
    }

    fun hasProviderApiKey(id: String): Boolean = org.forescoop.ventus.data.provider.ProviderApiKeys.hasApiKey(id)

    fun setProviderApiKey(id: String, key: String?) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            runCatching { org.forescoop.ventus.data.provider.ProviderApiKeys.setApiKey(id, key) }
            org.forescoop.ventus.EnabledForecastProviders.keysChanged()
        }
    }

    fun setAppearanceMode(mode: String) {
        viewModelScope.launch {
            preferenceStore.saveString(PreferenceStore.KEY_APPEARANCE_MODE, mode)
            when(mode) {
                "Light" -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
                "Dark" -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
                else -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
            }
        }
    }

    fun setThemeType(type: String) {
        viewModelScope.launch {
            preferenceStore.saveString(PreferenceStore.KEY_THEME_TYPE, type)
        }
    }

    fun setLanguageCode(code: String) {
        viewModelScope.launch {
            preferenceStore.saveString(PreferenceStore.KEY_LANGUAGE_CODE, code)
            val appLocale: LocaleListCompat = if (code == "System") {
                LocaleListCompat.getEmptyLocaleList()
            } else {
                LocaleListCompat.forLanguageTags(code)
            }
            AppCompatDelegate.setApplicationLocales(appLocale)
        }
    }

    fun setSevereWeatherAlerts(enabled: Boolean) {
        viewModelScope.launch {
            preferenceStore.saveBoolean(PreferenceStore.KEY_SEVERE_WEATHER_ALERTS, enabled)
        }
    }
}

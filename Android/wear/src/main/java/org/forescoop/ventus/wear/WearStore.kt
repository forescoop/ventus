package org.forescoop.ventus.wear

import android.content.Context
import androidx.core.content.edit
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import org.forescoop.ventus.data.location.ForecastLocations
import org.forescoop.ventus.ui.common.ForecastUnitDefaults
import org.forescoop.ventus.ui.common.PrecipitationUnit
import org.forescoop.ventus.ui.common.PressureUnit
import org.forescoop.ventus.ui.common.TemperatureUnit
import org.forescoop.ventus.ui.common.WaveHeightUnit
import org.forescoop.ventus.ui.common.WindSpeedUnit

data class WearSpot(val id: String, val name: String)

internal data class WearLocationSelection(val spots: List<WearSpot>, val selectedId: String) {
    companion object {
        fun restore(spots: List<WearSpot>, selectedId: String?): WearLocationSelection {
            val known = spots.filter {
                ForecastLocations.city(it.id) != null || ForecastLocations.coordinate(it.id) != null
            }.ifEmpty { listOf(WearStore.DEFAULT_SPOT) }
            return WearLocationSelection(known, selectedId?.takeIf { id -> known.any { it.id == id } } ?: known.first().id)
        }
    }
}

class WearStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val gson = Gson()
    private val unitDefaults by lazy { ForecastUnitDefaults.system(context) }

    init {
        keepUnitsOfExistingInstall()
    }

    fun resetUnits() = prefs.edit {
        listOf(KEY_WIND, KEY_TEMPERATURE, KEY_PRESSURE, KEY_PRECIPITATION, KEY_WAVE).forEach(::remove)
    }

    private fun keepUnitsOfExistingInstall() {
        if (prefs.getBoolean(KEY_STARTING_UNITS_DECIDED, false)) return
        val isExisting = prefs.all.isNotEmpty()
        prefs.edit(commit = true) {
            if (isExisting) {
                val previous = ForecastUnitDefaults.METRIC
                mapOf(
                    KEY_WIND to previous.wind.name,
                    KEY_TEMPERATURE to previous.temperature.name,
                    KEY_PRESSURE to previous.pressure.name,
                    KEY_PRECIPITATION to previous.precipitation.name,
                    KEY_WAVE to previous.waveHeight.name
                ).forEach { (key, value) -> if (!prefs.contains(key)) putString(key, value) }
            }
            putBoolean(KEY_STARTING_UNITS_DECIDED, true)
        }
    }

    private val locationSelection: WearLocationSelection
        get() {
            val spots = prefs.getString(KEY_SPOTS, null)
                ?.let { runCatching { gson.fromJson<List<WearSpot>>(it, object : TypeToken<List<WearSpot>>() {}.type) }.getOrNull() }
                .orEmpty()
            return WearLocationSelection.restore(spots, prefs.getString(KEY_SELECTED, null))
        }

    var spots: List<WearSpot>
        get() = locationSelection.spots
        set(value) = prefs.edit { putString(KEY_SPOTS, gson.toJson(value)) }

    var selectedId: String
        get() = locationSelection.selectedId
        set(value) = prefs.edit { putString(KEY_SELECTED, value) }

    var windUnit: WindSpeedUnit
        get() = prefs.getString(KEY_WIND, null)?.let { name -> WindSpeedUnit.entries.firstOrNull { it.name == name } } ?: unitDefaults.wind
        set(value) = prefs.edit { putString(KEY_WIND, value.name) }

    var temperatureUnit: TemperatureUnit
        get() = prefs.getString(KEY_TEMPERATURE, null)?.let { name -> TemperatureUnit.entries.firstOrNull { it.name == name } } ?: unitDefaults.temperature
        set(value) = prefs.edit { putString(KEY_TEMPERATURE, value.name) }

    var pressureUnit: PressureUnit
        get() = prefs.getString(KEY_PRESSURE, null)?.let { name -> PressureUnit.entries.firstOrNull { it.name == name } } ?: unitDefaults.pressure
        set(value) = prefs.edit { putString(KEY_PRESSURE, value.name) }

    var precipitationUnit: PrecipitationUnit
        get() = prefs.getString(KEY_PRECIPITATION, null)?.let { name -> PrecipitationUnit.entries.firstOrNull { it.name == name } } ?: unitDefaults.precipitation
        set(value) = prefs.edit { putString(KEY_PRECIPITATION, value.name) }

    var waveUnit: WaveHeightUnit
        get() = prefs.getString(KEY_WAVE, null)?.let { name -> WaveHeightUnit.entries.firstOrNull { it.name == name } } ?: unitDefaults.waveHeight
        set(value) = prefs.edit { putString(KEY_WAVE, value.name) }

    var palette: WearPalette
        get() = WearPalette.from(prefs.getString(KEY_THEME, null))
        set(value) = prefs.edit { putString(KEY_THEME, value.key) }

    var disabledProviderIds: Set<String>
        get() = WearProviders.decode(prefs.getString(KEY_DISABLED_PROVIDERS, null))
        set(value) = prefs.edit { putString(KEY_DISABLED_PROVIDERS, WearProviders.encode(value)) }

    var modelIds: Set<String>
        get() = WearProviders.decode(prefs.getString(KEY_MODELS, null))
        set(value) = prefs.edit { putString(KEY_MODELS, WearProviders.encode(value)) }

    companion object {
        const val PREFS = "wear_forecast"
        private const val KEY_SPOTS = "spots"
        private const val KEY_SELECTED = "selected_spot"
        private const val KEY_WIND = "wind_unit"
        private const val KEY_TEMPERATURE = "temperature_unit"
        private const val KEY_PRESSURE = "pressure_unit"
        private const val KEY_PRECIPITATION = "precipitation_unit"
        private const val KEY_WAVE = "wave_unit"
        private const val KEY_STARTING_UNITS_DECIDED = "starting_units_decided"
        private const val KEY_THEME = "theme"
        private const val KEY_DISABLED_PROVIDERS = "disabled_forecast_providers"
        private const val KEY_MODELS = "forecast_models"
        val DEFAULT_SPOT = WearSpot("bariloche", "Bariloche")
    }
}

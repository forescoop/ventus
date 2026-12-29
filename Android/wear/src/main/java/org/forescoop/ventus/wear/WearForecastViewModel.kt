package org.forescoop.ventus.wear

import org.forescoop.ventus.data.local.LegacyCredentials
import org.forescoop.ventus.data.location.ForecastLocations
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.forescoop.ventus.data.model.SpotForecast
import org.forescoop.ventus.data.provider.ForecastProvider
import org.forescoop.ventus.ui.common.PrecipitationUnit
import org.forescoop.ventus.ui.common.PressureUnit
import org.forescoop.ventus.ui.common.TemperatureUnit
import org.forescoop.ventus.ui.common.WaveHeightUnit
import org.forescoop.ventus.ui.common.WindSpeedUnit

data class WearUiState(
    val spots: List<WearSpot>,
    val selectedId: String,
    val forecast: SpotForecast? = null,
    val loading: Boolean = false,
    val failed: Boolean = false,
    val selectedHour: String? = null,
    val windUnit: WindSpeedUnit = WindSpeedUnit.KNOTS,
    val temperatureUnit: TemperatureUnit = TemperatureUnit.CELSIUS,
    val pressureUnit: PressureUnit = PressureUnit.HECTOPASCALS,
    val precipitationUnit: PrecipitationUnit = PrecipitationUnit.MILLIMETERS,
    val waveUnit: WaveHeightUnit = WaveHeightUnit.METERS,
    val palette: WearPalette = WearPalette.System,
    val providers: List<ForecastProvider> = emptyList(),
    val disabledProviderIds: Set<String> = emptySet(),
    val modelIds: Set<String> = emptySet(),
    val searchResults: List<WearSpot>? = null,
    val searching: Boolean = false,
) {
    val selectedSpot: WearSpot? get() = spots.firstOrNull { it.id == selectedId }
    val provider: ForecastProvider get() = WearProviders.provider(providers, disabledProviderIds)
    val enabledProviderIds: Set<String> get() = WearProviders.enabled(providers, disabledProviderIds).map { it.id }.toSet()
    val selectedModelIds: List<String> get() = WearProviders.selectedModels(modelIds, provider)
    val title: String get() = forecast?.locationDisplayName()?.takeIf { forecast.idSpot == selectedId && it.isNotBlank() } ?: selectedSpot?.name?.takeIf { it.isNotBlank() } ?: "#$selectedId"
}

class WearForecastViewModel(application: Application) : AndroidViewModel(application) {
    private val store = WearStore(application)
    private val cache = mutableMapOf<String, CachedForecast>()
    private var loadJob: Job? = null

    private val _state = MutableStateFlow(
        WearUiState(
            spots = store.spots,
            selectedId = store.selectedId,
            windUnit = store.windUnit,
            temperatureUnit = store.temperatureUnit,
            pressureUnit = store.pressureUnit,
            precipitationUnit = store.precipitationUnit,
            waveUnit = store.waveUnit,
            palette = store.palette,
            providers = WearForecastSource.providers,
            disabledProviderIds = store.disabledProviderIds,
            modelIds = store.modelIds
        )
    )
    val state: StateFlow<WearUiState> = _state

    init {
        LegacyCredentials.remove(application)
        load()
    }

    fun load(force: Boolean = false) {
        val spotId = _state.value.selectedId
        loadJob?.cancel()
        val cached = cache[spotId]?.takeIf { !force && it.isFresh() }
        if (cached != null) {
            publishSnapshot(cached, spotId)
            _state.update { it.copy(forecast = cached.forecast, failed = false, loading = false, selectedHour = null) }
            return
        }
        loadJob = viewModelScope.launch {
            _state.update { it.copy(loading = true, failed = false) }
            try {
                val forecast = WearForecastSource.forecast(getApplication(), spotId)
                val entry = CachedForecast(forecast, System.currentTimeMillis())
                cache[spotId] = entry
                rememberName(spotId, entry.forecast.locationDisplayName())
                if (_state.value.selectedId != spotId) return@launch
                publishSnapshot(entry, spotId)
                _state.update { it.copy(forecast = entry.forecast, loading = false, failed = false, selectedHour = null) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (_state.value.selectedId == spotId) {
                    _state.update { it.copy(loading = false, failed = it.forecast?.idSpot != spotId) }
                }
            }
        }
    }

    private fun publishSnapshot(entry: CachedForecast, spotId: String) {
        val context = getApplication<Application>()
        val stored = WearForecastSource.snapshot(context)
        if (stored != null && stored.spotId == spotId && stored.fetchedAtMillis >= entry.fetchedAtMillis) {
            WearSurfaces.requestUpdate(context)
            return
        }
        WearForecastSource.save(context, WearSnapshot.from(entry.forecast, spotId, android.text.format.DateFormat.is24HourFormat(context), entry.fetchedAtMillis))
    }

    fun selectHour(hour: String?) {
        _state.update { it.copy(selectedHour = hour) }
    }

    fun selectSpot(spot: WearSpot) {
        val spots = if (_state.value.spots.any { it.id == spot.id }) _state.value.spots else _state.value.spots + spot
        store.spots = spots
        store.selectedId = spot.id
        _state.update { it.copy(spots = spots, selectedId = spot.id, searchResults = null, selectedHour = null) }
        load()
    }

    fun removeSpot(spot: WearSpot) {
        val spots = _state.value.spots.filterNot { it.id == spot.id }.ifEmpty { listOf(WearStore.DEFAULT_SPOT) }
        store.spots = spots
        val selected = if (spot.id == _state.value.selectedId) spots.first().id else _state.value.selectedId
        store.selectedId = selected
        val changed = selected != _state.value.selectedId
        _state.update { it.copy(spots = spots, selectedId = selected) }
        if (changed) load()
    }

    fun search(query: String) {
        val text = query.trim()
        if (text.length < 2) return
        viewModelScope.launch {
            _state.update { it.copy(searching = true, searchResults = null) }
            val results = try {
                WearForecastSource.searchPlaces(getApplication(), text)
                    .map { place -> WearSpot(ForecastLocations.coordinateId(place.latitude, place.longitude), listOfNotNull(place.name, place.country).distinct().joinToString(", ")) }
                    .distinctBy { it.id }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                emptyList()
            }
            _state.update { it.copy(searching = false, searchResults = results) }
        }
    }

    fun clearSearch() {
        _state.update { it.copy(searchResults = null, searching = false) }
    }

    fun cycleWindUnit() {
        val next = _state.value.windUnit.next()
        store.windUnit = next
        _state.update { it.copy(windUnit = next) }
        WearSurfaces.requestUpdate(getApplication())
    }

    fun cycleTemperatureUnit() {
        val next = _state.value.temperatureUnit.next()
        store.temperatureUnit = next
        _state.update { it.copy(temperatureUnit = next) }
        WearSurfaces.requestUpdate(getApplication())
    }

    fun cyclePressureUnit() {
        val next = _state.value.pressureUnit.next()
        store.pressureUnit = next
        _state.update { it.copy(pressureUnit = next) }
    }

    fun cyclePrecipitationUnit() {
        val next = _state.value.precipitationUnit.next()
        store.precipitationUnit = next
        _state.update { it.copy(precipitationUnit = next) }
    }

    fun cycleWaveUnit() {
        val next = _state.value.waveUnit.next()
        store.waveUnit = next
        _state.update { it.copy(waveUnit = next) }
    }

    fun resetUnits() {
        store.resetUnits()
        _state.update {
            it.copy(
                windUnit = store.windUnit,
                temperatureUnit = store.temperatureUnit,
                pressureUnit = store.pressureUnit,
                precipitationUnit = store.precipitationUnit,
                waveUnit = store.waveUnit
            )
        }
        WearSurfaces.requestUpdate(getApplication())
    }

    fun selectPalette(palette: WearPalette) {
        store.palette = palette
        _state.update { it.copy(palette = palette) }
    }

    fun toggleProvider(id: String) {
        val current = _state.value
        val next = WearProviders.toggled(id, current.providers, current.disabledProviderIds)
        if (next == current.disabledProviderIds) return
        store.disabledProviderIds = next
        _state.update { it.copy(disabledProviderIds = next) }
        reloadForSources()
    }

    fun toggleModel(id: String) {
        val current = _state.value
        val next = WearProviders.toggledModel(id, current.modelIds, current.provider)
        if (WearProviders.selectedModels(next, current.provider) == current.selectedModelIds) {
            if (next != current.modelIds) {
                store.modelIds = next
                _state.update { it.copy(modelIds = next) }
            }
            return
        }
        store.modelIds = next
        _state.update { it.copy(modelIds = next) }
        reloadForSources()
    }

    private fun reloadForSources() {
        cache.clear()
        _state.update { it.copy(forecast = null, selectedHour = null) }
        load(force = true)
    }

    private fun rememberName(spotId: String, name: String) {
        if (name.isBlank() || name.startsWith("Spot #")) return
        val spots = _state.value.spots.map { if (it.id == spotId && it.name != name) it.copy(name = name) else it }
        if (spots == _state.value.spots) return
        store.spots = spots
        _state.update { it.copy(spots = spots) }
    }
}

data class CachedForecast(val forecast: SpotForecast, val fetchedAtMillis: Long) {
    fun isFresh(nowMillis: Long = System.currentTimeMillis()): Boolean =
        nowMillis - fetchedAtMillis in 0 until WearSnapshot.MAX_AGE_MILLIS
}

package org.forescoop.ventus

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import org.forescoop.ventus.data.model.SpotForecast
import org.forescoop.ventus.data.provider.CombinedForecastProvider
import org.forescoop.ventus.data.provider.ForecastLocation
import org.forescoop.ventus.data.provider.ForecastModelInfo
import org.forescoop.ventus.data.provider.ForecastProvider
import org.forescoop.ventus.data.provider.ForecastProviderRegistry
import org.forescoop.ventus.data.provider.ProviderApiKeys
import org.forescoop.ventus.data.remote.RemoteSettings

object EnabledForecastProviders {
    const val KEY_DISABLED = "disabled_forecast_providers"
    const val KEY_ENABLED = "enabled_forecast_providers"
    const val KEY_DEFAULT_OFF_APPLIED = "default_off_forecast_providers"

    val defaultOffIds: Set<String> = setOf(org.forescoop.ventus.weatherkit.WeatherKitForecastProvider.ID)

    private val disabled = MutableStateFlow<Set<String>>(emptySet())
    val disabledIds: StateFlow<Set<String>> = disabled

    private val optedIn = MutableStateFlow<Set<String>>(emptySet())
    val optedInIds: StateFlow<Set<String>> = optedIn

    private val keys = MutableStateFlow(0)
    val keyRevision: StateFlow<Int> = keys

    val remotelyOff: Flow<List<ForecastProvider>> = combine(RemoteSettings.live, disabled, optedIn, keys) { settings, off, on, _ ->
        turnedOffRemotely(settings.disabledProviderIds, off = off, on = on)
    }

    private val remoteChanges = RemoteSettings.live
        .map { settings -> turnedOffRemotely(settings.disabledProviderIds).map { it.id } }
        .distinctUntilChanged()

    val changes: Flow<Unit> = combine(disabled, optedIn, keys, remoteChanges) { _, _, _, _ -> }.drop(1)

    fun decode(raw: String?): Set<String> = raw.orEmpty().split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()

    fun encode(ids: Set<String>): String = ids.sorted().joinToString(",")

    val allowsChoosing: Boolean get() = ForecastProviderRegistry.providers.size > 1

    private fun regularOn(all: List<ForecastProvider>, off: Set<String>): Set<String> {
        val regular = all.filter { !it.requiresApiKey }
        return regular.filter { it.id !in off }
            .ifEmpty { regular.filter { it.id == RemoteSettings.ALWAYS_ON_PROVIDER } }
            .ifEmpty { regular }
            .map { it.id }.toSet()
    }

    fun turnedOffRemotely(
        remote: Set<String>,
        all: List<ForecastProvider> = ForecastProviderRegistry.allProviders,
        off: Set<String> = disabled.value,
        on: Set<String> = optedIn.value,
        hasKey: (String) -> Boolean = ProviderApiKeys::hasApiKey
    ): List<ForecastProvider> = all.filter { provider ->
        provider.id in remote && if (provider.requiresApiKey) provider.id in on && hasKey(provider.id) else provider.id !in off
    }

    fun enabled(
        all: List<ForecastProvider> = ForecastProviderRegistry.providers,
        off: Set<String> = disabled.value,
        on: Set<String> = optedIn.value,
        hasKey: (String) -> Boolean = ProviderApiKeys::hasApiKey
    ): List<ForecastProvider> {
        val regular = regularOn(all, off)
        return all.filter { provider ->
            if (provider.requiresApiKey) provider.id in on && hasKey(provider.id) else provider.id in regular
        }
    }

    fun isOn(
        id: String,
        all: List<ForecastProvider> = ForecastProviderRegistry.providers,
        off: Set<String> = disabled.value,
        on: Set<String> = optedIn.value
    ): Boolean {
        val provider = all.firstOrNull { it.id == id } ?: return false
        return if (provider.requiresApiKey) id in on else id in regularOn(all, off)
    }

    fun canTurnOff(
        id: String,
        all: List<ForecastProvider> = ForecastProviderRegistry.providers,
        off: Set<String> = disabled.value
    ): Boolean {
        val provider = all.firstOrNull { it.id == id } ?: return false
        return provider.requiresApiKey || regularOn(all, off) != setOf(id)
    }

    fun toggled(id: String, all: List<ForecastProvider> = ForecastProviderRegistry.allProviders, off: Set<String> = disabled.value): Set<String> {
        val regular = all.filter { !it.requiresApiKey }
        if (regular.none { it.id == id }) return off.filter { disabledId -> regular.any { it.id == disabledId } }.toSet()
        val enabledIds = regularOn(all, off)
        val next = when {
            id !in enabledIds -> off - id
            enabledIds.size <= 1 -> off
            else -> off + id
        }
        return next.filter { disabledId -> regular.any { it.id == disabledId } }.toSet()
    }

    fun toggledOptIn(id: String, all: List<ForecastProvider> = ForecastProviderRegistry.allProviders, on: Set<String> = optedIn.value): Set<String> {
        val keyed = all.filter { it.requiresApiKey }
        val next = when {
            keyed.none { it.id == id } -> on
            id in on -> on - id
            else -> on + id
        }
        return next.filter { optedInId -> keyed.any { it.id == optedInId } }.toSet()
    }

    fun withDefaultsOff(
        off: Set<String>,
        applied: Set<String>,
        all: List<ForecastProvider> = ForecastProviderRegistry.allProviders,
        defaultOff: Set<String> = defaultOffIds
    ): Pair<Set<String>, Set<String>> {
        val pending = defaultOff.filter { id -> id !in applied && all.any { it.id == id && !it.requiresApiKey } }
        return (off + pending) to (applied + pending)
    }

    fun setDisabled(ids: Set<String>) {
        disabled.value = ids
    }

    fun setOptedIn(ids: Set<String>) {
        optedIn.value = ids
    }

    fun keysChanged() {
        keys.value += 1
    }

    private fun current(): ForecastProvider = enabled().let {
        when (it.size) {
            0 -> ForecastProviderRegistry.current
            1 -> it.first()
            else -> CombinedForecastProvider(it)
        }
    }

    val provider: ForecastProvider = object : ForecastProvider {
        override val id: String get() = current().id
        override val name: String get() = current().name
        override val models: List<ForecastModelInfo> get() = current().models
        override val defaultModelIds: List<String> get() = current().defaultModelIds
        override val shortName: String get() = current().shortName

        override suspend fun forecast(location: ForecastLocation, modelIds: List<String>): SpotForecast {
            val provider = current()
            val available = provider.models.map { it.id }.toSet()
            val requested = modelIds.filter { it in available }.ifEmpty { provider.models.map { it.id } }
            return provider.forecast(location, requested)
        }

        override suspend fun searchPlaces(query: String, languageCode: String): List<ForecastLocation> =
            current().searchPlaces(query, languageCode)

        override fun model(id: String): ForecastModelInfo? = current().model(id)
        override fun recognizes(modelId: String): Boolean = current().recognizes(modelId)
        override fun sourceShortNames(modelIds: Collection<String>): List<String> = current().sourceShortNames(modelIds)
    }
}

package org.forescoop.ventus

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.forescoop.ventus.data.model.SpotForecast
import org.forescoop.ventus.data.provider.CombinedForecastProvider
import org.forescoop.ventus.data.provider.ForecastLocation
import org.forescoop.ventus.data.provider.ForecastModelInfo
import org.forescoop.ventus.data.provider.ForecastProvider
import org.forescoop.ventus.data.provider.ForecastProviderRegistry

object EnabledForecastProviders {
    const val KEY_DISABLED = "disabled_forecast_providers"

    private val disabled = MutableStateFlow<Set<String>>(emptySet())
    val disabledIds: StateFlow<Set<String>> = disabled

    fun decode(raw: String?): Set<String> = raw.orEmpty().split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()

    fun encode(ids: Set<String>): String = ids.sorted().joinToString(",")

    val allowsChoosing: Boolean get() = ForecastProviderRegistry.providers.size > 1

    fun enabled(all: List<ForecastProvider> = ForecastProviderRegistry.providers, off: Set<String> = disabled.value): List<ForecastProvider> =
        all.filter { it.id !in off }.ifEmpty { all }

    fun toggled(id: String, all: List<ForecastProvider> = ForecastProviderRegistry.providers, off: Set<String> = disabled.value): Set<String> {
        val enabledIds = enabled(all, off).map { it.id }.toSet()
        val next = when {
            id !in enabledIds -> off - id
            enabledIds.size <= 1 -> off
            else -> off + id
        }
        return next.filter { disabledId -> all.any { it.id == disabledId } }.toSet()
    }

    fun setDisabled(ids: Set<String>) {
        disabled.value = ids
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

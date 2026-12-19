package org.forescoop.ventus.wear

import org.forescoop.ventus.data.provider.CombinedForecastProvider
import org.forescoop.ventus.data.provider.ForecastModelSelection
import org.forescoop.ventus.data.provider.ForecastProvider
import org.forescoop.ventus.data.provider.UnavailableForecastProvider

object WearProviders {
    fun decode(raw: String?): Set<String> = raw.orEmpty().split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()

    fun encode(ids: Set<String>): String = ids.sorted().joinToString(",")

    fun enabled(all: List<ForecastProvider>, off: Set<String>): List<ForecastProvider> =
        all.filter { it.id !in off }.ifEmpty { all }

    fun toggled(id: String, all: List<ForecastProvider>, off: Set<String>): Set<String> {
        val enabledIds = enabled(all, off).map { it.id }.toSet()
        val next = when {
            id !in enabledIds -> off - id
            enabledIds.size <= 1 -> off
            else -> off + id
        }
        return next.filter { disabledId -> all.any { it.id == disabledId } }.toSet()
    }

    fun provider(all: List<ForecastProvider>, off: Set<String>): ForecastProvider = enabled(all, off).let {
        when (it.size) {
            0 -> UnavailableForecastProvider
            1 -> it.first()
            else -> CombinedForecastProvider(it)
        }
    }

    fun defaultModels(provider: ForecastProvider): List<String> {
        val available = provider.models.map { it.id }
        return ForecastModelSelection.startingModelIds(provider).filter { it in available }.ifEmpty { available }
    }

    fun selectedModels(stored: Set<String>, provider: ForecastProvider): List<String> =
        provider.models.map { it.id }.filter { it in stored }.ifEmpty { defaultModels(provider) }

    fun toggledModel(id: String, stored: Set<String>, provider: ForecastProvider): Set<String> {
        val available = provider.models.map { it.id }.toSet()
        if (id !in available) return stored
        val current = selectedModels(stored, provider).toSet()
        val next = when {
            id !in current -> current + id
            current.size <= 1 -> current
            else -> current - id
        }
        val hidden = stored - available
        return if (hidden.isEmpty() && next == defaultModels(provider).toSet()) emptySet() else hidden + next
    }
}

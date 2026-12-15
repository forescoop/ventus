package org.forescoop.ventus

import org.forescoop.ventus.data.model.SpotForecast
import org.forescoop.ventus.data.provider.ForecastLocation
import org.forescoop.ventus.data.provider.ForecastModelInfo
import org.forescoop.ventus.data.provider.ForecastProvider
import org.junit.Assert.assertEquals
import org.junit.Test

class EnabledForecastProvidersTest {
    private class Fake(override val id: String) : ForecastProvider {
        override val name = id
        override val models = emptyList<ForecastModelInfo>()
        override val defaultModelIds = emptyList<String>()
        override suspend fun forecast(location: ForecastLocation, modelIds: List<String>): SpotForecast = error("unused")
        override suspend fun searchPlaces(query: String, languageCode: String) = emptyList<ForecastLocation>()
    }

    private val all = listOf(Fake("openmeteo"), Fake("metno"))

    @Test
    fun turnsOffAndBackOn() {
        val off = EnabledForecastProviders.toggled("metno", all, emptySet())
        assertEquals(setOf("metno"), off)
        assertEquals(listOf("openmeteo"), EnabledForecastProviders.enabled(all, off).map { it.id })
        assertEquals(emptySet<String>(), EnabledForecastProviders.toggled("metno", all, off))
    }

    @Test
    fun keepsTheLastOneOn() {
        assertEquals(setOf("metno"), EnabledForecastProviders.toggled("openmeteo", all, setOf("metno")))
    }

    @Test
    fun ignoresUnknownIds() {
        assertEquals(listOf("openmeteo", "metno"), EnabledForecastProviders.enabled(all, setOf("windguru")).map { it.id })
        assertEquals(setOf("metno"), EnabledForecastProviders.toggled("metno", all, setOf("windguru")))
        assertEquals(setOf("a", "b"), EnabledForecastProviders.decode(EnabledForecastProviders.encode(setOf("b", "a"))))
    }
}

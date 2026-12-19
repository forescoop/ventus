package org.forescoop.ventus

import org.forescoop.ventus.data.model.SpotForecast
import org.forescoop.ventus.data.provider.ForecastLocation
import org.forescoop.ventus.data.provider.ForecastModelInfo
import org.forescoop.ventus.data.provider.ForecastProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EnabledForecastProvidersTest {
    private class Fake(override val id: String, override val requiresApiKey: Boolean = false) : ForecastProvider {
        override val name = id
        override val models = emptyList<ForecastModelInfo>()
        override val defaultModelIds = emptyList<String>()
        override suspend fun forecast(location: ForecastLocation, modelIds: List<String>): SpotForecast = error("unused")
        override suspend fun searchPlaces(query: String, languageCode: String) = emptyList<ForecastLocation>()
    }

    private val all = listOf(Fake("openmeteo"), Fake("metno"))
    private val withKeyed = all + Fake("accuweather", requiresApiKey = true)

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

    @Test
    fun keyProvidersStayOffUntilOptedInWithAKey() {
        val noKey = { _: String -> false }
        val key = { _: String -> true }
        assertEquals(listOf("openmeteo", "metno"), EnabledForecastProviders.enabled(withKeyed, emptySet(), emptySet(), key).map { it.id })
        assertEquals(listOf("openmeteo", "metno"), EnabledForecastProviders.enabled(withKeyed, emptySet(), setOf("accuweather"), noKey).map { it.id })
        assertEquals(listOf("openmeteo", "metno", "accuweather"), EnabledForecastProviders.enabled(withKeyed, emptySet(), setOf("accuweather"), key).map { it.id })
        assertFalse(EnabledForecastProviders.isOn("accuweather", withKeyed, emptySet(), emptySet()))
        assertTrue(EnabledForecastProviders.isOn("accuweather", withKeyed, emptySet(), setOf("accuweather")))
    }

    @Test
    fun theLastRegularProviderStaysOnWhateverTheKeyProviders() {
        val key = { _: String -> true }
        val off = EnabledForecastProviders.toggled("openmeteo", withKeyed, setOf("metno"))
        assertEquals(setOf("metno"), off)
        assertFalse(EnabledForecastProviders.canTurnOff("openmeteo", withKeyed, off))
        assertTrue(EnabledForecastProviders.canTurnOff("accuweather", withKeyed, off))
        assertEquals(listOf("openmeteo", "accuweather"), EnabledForecastProviders.enabled(withKeyed, off, setOf("accuweather"), key).map { it.id })
        assertEquals(setOf("metno"), EnabledForecastProviders.toggled("accuweather", withKeyed, setOf("metno")))
    }

    @Test
    fun togglesTheOptInOfKeyProvidersOnly() {
        val on = EnabledForecastProviders.toggledOptIn("accuweather", withKeyed, emptySet())
        assertEquals(setOf("accuweather"), on)
        assertEquals(emptySet<String>(), EnabledForecastProviders.toggledOptIn("accuweather", withKeyed, on))
        assertEquals(emptySet<String>(), EnabledForecastProviders.toggledOptIn("metno", withKeyed, emptySet()))
        assertEquals(emptySet<String>(), EnabledForecastProviders.toggledOptIn("metno", withKeyed, setOf("gone")))
    }

    @Test
    fun turnsDefaultOffProvidersOffOnce() {
        val withWeatherKit = all + Fake("weatherkit")
        val (off, applied) = EnabledForecastProviders.withDefaultsOff(emptySet(), emptySet(), withWeatherKit, setOf("weatherkit"))
        assertEquals(setOf("weatherkit"), off)
        assertEquals(setOf("weatherkit"), applied)
        assertEquals(listOf("openmeteo", "metno"), EnabledForecastProviders.enabled(withWeatherKit, off, emptySet()) { false }.map { it.id })
        val turnedOn = EnabledForecastProviders.toggled("weatherkit", withWeatherKit, off)
        assertEquals(turnedOn to applied, EnabledForecastProviders.withDefaultsOff(turnedOn, applied, withWeatherKit, setOf("weatherkit")))
        assertEquals(emptySet<String>() to emptySet<String>(), EnabledForecastProviders.withDefaultsOff(emptySet(), emptySet(), all, setOf("weatherkit")))
    }

    @Test
    fun onlyProvidersInUseAreReportedWhenTurnedOffRemotely() {
        val remote = setOf("metno", "accuweather")
        fun off(disabled: Set<String>, on: Set<String>, hasKey: Boolean) =
            EnabledForecastProviders.turnedOffRemotely(remote, withKeyed, disabled, on) { hasKey }.map { it.id }
        assertEquals(listOf("metno", "accuweather"), off(emptySet(), setOf("accuweather"), true))
        assertEquals(listOf("metno"), off(emptySet(), setOf("accuweather"), false))
        assertEquals(emptyList<String>(), off(setOf("metno"), emptySet(), true))
    }

    @Test
    fun openMeteoTakesOverWhenNothingElseIsLeft() {
        val left = listOf(Fake("open-meteo"), Fake("weatherkit"))
        assertEquals(listOf("open-meteo"), EnabledForecastProviders.enabled(left, setOf("open-meteo", "weatherkit"), emptySet()) { false }.map { it.id })
    }
}

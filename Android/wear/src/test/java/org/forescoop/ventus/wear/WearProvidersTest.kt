package org.forescoop.ventus.wear

import java.util.Locale
import org.forescoop.ventus.data.model.SpotForecast
import org.forescoop.ventus.data.provider.CombinedForecastProvider
import org.forescoop.ventus.data.provider.ForecastLocation
import org.forescoop.ventus.data.provider.ForecastModelInfo
import org.forescoop.ventus.data.provider.ForecastProvider
import org.forescoop.ventus.ui.common.PrecipitationUnit
import org.forescoop.ventus.ui.common.PressureUnit
import org.forescoop.ventus.ui.common.WaveHeightUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class WearProvidersTest {
    private class FakeProvider(override val id: String, modelIds: List<String>, override val defaultModelIds: List<String>) : ForecastProvider {
        override val name: String = id
        override val models: List<ForecastModelInfo> = modelIds.map { ForecastModelInfo(it, it.uppercase(), id) }
        override suspend fun forecast(location: ForecastLocation, modelIds: List<String>): SpotForecast = SpotForecast()
        override suspend fun searchPlaces(query: String, languageCode: String): List<ForecastLocation> = emptyList()
    }

    private val a = FakeProvider("a", listOf("a1", "a2", "a3"), listOf("a1", "a2"))
    private val b = FakeProvider("b", listOf("b1"), listOf("b1"))
    private val all = listOf(a, b)

    @Test
    fun theLastEnabledProviderStaysOn() {
        val off = WearProviders.toggled("a", all, emptySet())
        assertEquals(setOf("a"), off)
        assertEquals(off, WearProviders.toggled("b", all, off))
        assertEquals(emptySet<String>(), WearProviders.toggled("a", all, off))
    }

    @Test
    fun unknownDisabledProvidersAreIgnored() {
        assertEquals(all, WearProviders.enabled(all, setOf("a", "b")))
        assertEquals(setOf("a"), WearProviders.toggled("a", all, setOf("gone")))
    }

    @Test
    fun oneEnabledProviderIsUsedDirectly() {
        assertSame(b, WearProviders.provider(all, setOf("a")))
        assertTrue(WearProviders.provider(all, emptySet()) is CombinedForecastProvider)
    }

    @Test
    fun modelsFallBackToTheDefaults() {
        assertEquals(listOf("a1", "a2"), WearProviders.selectedModels(emptySet(), a))
        assertEquals(listOf("a1", "a2"), WearProviders.selectedModels(setOf("b1"), a))
        assertEquals(listOf("a3"), WearProviders.selectedModels(setOf("a3", "b1"), a))
    }

    @Test
    fun theLastSelectedModelStaysOn() {
        val one = WearProviders.toggledModel("a2", emptySet(), a)
        assertEquals(setOf("a1"), one)
        assertEquals(one, WearProviders.toggledModel("a1", one, a))
        assertEquals(emptySet<String>(), WearProviders.toggledModel("a2", one, a))
    }

    @Test
    fun hiddenModelsAreKept() {
        assertEquals(setOf("b1", "a1", "a2", "a3"), WearProviders.toggledModel("a3", setOf("b1"), a))
    }

    @Test
    fun formatsRainPressureAndWaves() {
        assertEquals("1.5 mm", precipitationText(1.5, PrecipitationUnit.MILLIMETERS, Locale.US))
        assertEquals("0.06 in", precipitationText(1.5, PrecipitationUnit.INCHES, Locale.US))
        assertEquals("0.0 mm", precipitationText(0.0, PrecipitationUnit.MILLIMETERS, Locale.US))
        assertEquals("1013 hPa", pressureText(1013.2, PressureUnit.HECTOPASCALS, Locale.US))
        assertEquals("29.92 inHg", pressureText(1013.25, PressureUnit.INCHES_OF_MERCURY, Locale.US))
        assertEquals("760 mmHg", pressureText(1013.25, PressureUnit.MILLIMETERS_OF_MERCURY, Locale.US))
        assertEquals("3.3 ft", waveText(1.0, WaveHeightUnit.FEET, Locale.US))
        assertNull(precipitationText(null, PrecipitationUnit.MILLIMETERS))
        assertNull(pressureText(null, PressureUnit.MILLIBARS))
        assertNull(waveText(null, WaveHeightUnit.METERS))
    }

    @Test
    fun themesUseThePhoneNames() {
        assertEquals(WearPalette.LiquidGlass, WearPalette.from("Liquid Glass"))
        assertEquals(WearPalette.System, WearPalette.from("Unknown"))
        assertNull(WearPalette.System.accent)
    }
}

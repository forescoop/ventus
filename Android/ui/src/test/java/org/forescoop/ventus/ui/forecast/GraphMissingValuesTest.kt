package org.forescoop.ventus.ui.forecast

import androidx.compose.ui.graphics.Color
import java.util.Date
import java.util.Locale
import org.forescoop.ventus.data.model.ForecastGraphPoint
import org.junit.Assert.assertEquals
import org.junit.Test

class GraphMissingValuesTest {
    init {
        Locale.setDefault(Locale.US)
    }

    private val units = ForecastGraphColors(text = Color.Black, secondaryText = Color.Gray, background = Color.White, isDark = false)

    @Test
    fun missingValuesAreBlankInTheHourCard() {
        val values = graphSampleValues(point(rain = null, humidity = null, cloud = null), units, hasWave = true).toMap()
        assertEquals("", values[GraphLayer.RAIN])
        assertEquals("", values[GraphLayer.HUMIDITY])
        assertEquals("", values[GraphLayer.CLOUDS])
        assertEquals("", values[GraphLayer.WAVE])
        assertEquals("10 knots", values[GraphLayer.WIND])
    }

    @Test
    fun realZerosStayZero() {
        val values = graphSampleValues(point(rain = 0.0, humidity = 0.0, cloud = 0.0), units).toMap()
        assertEquals("0.0 mm", values[GraphLayer.RAIN])
        assertEquals("0%", values[GraphLayer.HUMIDITY])
        assertEquals("0%", values[GraphLayer.CLOUDS])
    }

    @Test
    fun waveRowOnlyWhereThePlaceHasWaves() {
        val values = graphSampleValues(point(rain = 0.0, humidity = 50.0, cloud = 10.0), units, hasWave = false).toMap()
        assertEquals(false, GraphLayer.WAVE in values)
    }

    @Test
    fun runsSplitAtMissingValues() {
        assertEquals(listOf(0..1, 3..3), graphRuns(listOf(1.0, 2.0, null, 4.0)))
        assertEquals(emptyList<IntRange>(), graphRuns(listOf(null, null)))
        assertEquals(listOf(0..2), graphRuns(listOf(0.0, 0.0, 0.0)))
    }

    private fun point(rain: Double?, humidity: Double?, cloud: Double?) = ForecastGraphPoint(
        id = "0", date = Date(0), wind = 10.0, gust = 15.0, direction = 90.0,
        cloudCover = cloud, humidity = humidity, pressure = 1015.0, temperature = 18.0, precipitation = rain
    )
}

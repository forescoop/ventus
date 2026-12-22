package org.forescoop.ventus.ui.widget

import org.forescoop.ventus.data.model.Forecast
import org.forescoop.ventus.data.model.TimeWeather
import org.forescoop.ventus.data.model.TypeOfWeather
import org.forescoop.ventus.ui.common.PrecipitationUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Locale

class ForecastWidgetEntryBuilderTest {
    private fun weather(apcp: Map<String, Double> = emptyMap(), apcp1: Map<String, Double> = emptyMap()) = Forecast(
        initStamp = 0,
        weathers = buildMap {
            if (apcp.isNotEmpty()) put(TypeOfWeather.APCP.name, TimeWeather(apcp))
            if (apcp1.isNotEmpty()) put(TypeOfWeather.APCP1.name, TimeWeather(apcp1))
        }
    )

    @Test
    fun dayRainSumsTheDayHours() {
        val forecast = weather(apcp1 = mapOf("0" to 1.0, "1" to 2.5, "2" to 0.5, "30" to 9.0))
        assertEquals(4.0, ForecastWidgetEntryBuilder.dayRainMillimeters(forecast, listOf("0", "1", "2"))!!, 0.0001)
    }

    @Test
    fun dayRainFallsBackToAccumulation() {
        val forecast = weather(apcp = mapOf("0" to 3.0, "3" to 1.0))
        assertEquals(4.0, ForecastWidgetEntryBuilder.dayRainMillimeters(forecast, listOf("0", "3"))!!, 0.0001)
    }

    @Test
    fun dayRainIsMissingWithoutData() {
        assertNull(ForecastWidgetEntryBuilder.dayRainMillimeters(weather(), listOf("0", "1")))
        assertNull(ForecastWidgetEntryBuilder.dayRainMillimeters(null, listOf("0")))
    }

    @Test
    fun dayRainTextFollowsTheUnit() {
        assertEquals("4 mm", ForecastWidgetEntryBuilder.dayRainText(4.2, PrecipitationUnit.MILLIMETERS, Locale.US))
        assertEquals("0.3 mm", ForecastWidgetEntryBuilder.dayRainText(0.3, PrecipitationUnit.MILLIMETERS, Locale.US))
        assertEquals("1.00 ${PrecipitationUnit.INCHES.label}", ForecastWidgetEntryBuilder.dayRainText(25.4, PrecipitationUnit.INCHES, Locale.US))
    }

    @Test
    fun dryOrMissingDayHasNoRainText() {
        assertNull(ForecastWidgetEntryBuilder.dayRainText(0.0, PrecipitationUnit.MILLIMETERS, Locale.US))
        assertNull(ForecastWidgetEntryBuilder.dayRainText(0.01, PrecipitationUnit.MILLIMETERS, Locale.US))
        assertNull(ForecastWidgetEntryBuilder.dayRainText(null, PrecipitationUnit.MILLIMETERS, Locale.US))
    }

    @Test
    fun largeWidgetFitsDaysToItsHeight() {
        assertEquals(8, largeDayRowCount(380f, 1f, 10))
        assertEquals(10, largeDayRowCount(900f, 1f, 14))
        assertEquals(3, largeDayRowCount(380f, 1f, 3))
        assertEquals(0, largeDayRowCount(150f, 1f, 10))
        assertEquals(6, largeDayRowCount(0f, 1f, 10))
    }

    @Test
    fun shortWidgetsDropDetailsInsteadOfCuttingThem() {
        assertEquals(
            listOf(HourlyDetail.FULL, HourlyDetail.FULL, HourlyDetail.COMPACT, HourlyDetail.NO_WIND, HourlyDetail.NO_ICON, HourlyDetail.HIDDEN),
            listOf(0f, 180f, 153f, 140f, 115f, 100f).map { mediumHourlyDetail(it, 1f) }
        )
        assertEquals(
            listOf(HourlyDetail.FULL, HourlyDetail.FULL, HourlyDetail.COMPACT, HourlyDetail.NO_ICON, HourlyDetail.HIDDEN),
            listOf(0f, 172f, 155f, 140f, 125f).map { smallHourlyDetail(it, 1f) }
        )
    }

    @Test
    fun largeTextNeedsTallerWidgets() {
        assertEquals(HourlyDetail.NO_WIND, mediumHourlyDetail(175f, 1.3f))
        assertEquals(HourlyDetail.NO_ICON, smallHourlyDetail(172f, 1.3f))
    }
}

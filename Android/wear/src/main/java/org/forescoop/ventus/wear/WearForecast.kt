package org.forescoop.ventus.wear

import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import org.forescoop.ventus.data.model.SpotForecast
import org.forescoop.ventus.ui.common.AtmosphericPressure
import org.forescoop.ventus.ui.common.Precipitation
import org.forescoop.ventus.ui.common.PrecipitationUnit
import org.forescoop.ventus.ui.common.PressureUnit
import org.forescoop.ventus.ui.common.WaveHeight
import org.forescoop.ventus.ui.common.WaveHeightUnit

data class WearHour(
    val hour: String,
    val windKnots: Double?,
    val gustKnots: Double?,
    val directionDegrees: Double?,
    val directionName: String?,
    val temperatureCelsius: Double?,
    val symbolName: String,
    val precipitationMillimeters: Double? = null,
    val pressureHectopascals: Double? = null,
    val waveMeters: Double? = null
)

fun SpotForecast.upcomingHours(limit: Int = 24): List<WearHour> {
    val hours = availableForecastHours
    val start = currentForecastHour?.let { hours.indexOf(it) }?.takeIf { it >= 0 } ?: 0
    val weather = forecast
    return hours.drop(start).take(limit).map { hour ->
        WearHour(
            hour = hour,
            windKnots = weather?.windSpeed(hour),
            gustKnots = weather?.windGustsKnots(hour),
            directionDegrees = weather?.windDirection(hour),
            directionName = weather?.windDirectionName(hour),
            temperatureCelsius = weather?.temperatureReal(hour) ?: weather?.temperature(hour),
            symbolName = weatherSymbolName(hour),
            precipitationMillimeters = (weather?.precipitation(hour) ?: weather?.precipitation1(hour))?.takeIf { it.isFinite() && it >= 0 },
            pressureHectopascals = weather?.seaLevelPressure(hour)?.takeIf { it.isFinite() && it > 0 },
            waveMeters = weather?.waveHeight(hour)?.takeIf { it.isFinite() && it >= 0 }
        )
    }
}

fun SpotForecast.hourLabel(hour: String, use24Hour: Boolean, locale: Locale = Locale.getDefault()): String {
    val date = forecastDate(hour) ?: return hour
    val pattern = android.text.format.DateFormat.getBestDateTimePattern(locale, if (use24Hour) "EEEHm" else "EEEhm")
    return SimpleDateFormat(pattern, locale).apply {
        tz?.let { timeZone = TimeZone.getTimeZone(it) }
    }.format(date)
}

fun precipitationText(millimeters: Double?, unit: PrecipitationUnit, locale: Locale = Locale.getDefault()): String? {
    val value = millimeters ?: return null
    val precision = if (unit == PrecipitationUnit.INCHES) 2 else 1
    return String.format(locale, "%.${precision}f %s", Precipitation(value).value(unit), unit.label)
}

fun pressureText(hectopascals: Double?, unit: PressureUnit, locale: Locale = Locale.getDefault()): String? {
    val value = hectopascals ?: return null
    val precision = if (unit == PressureUnit.INCHES_OF_MERCURY) 2 else 0
    return String.format(locale, "%.${precision}f %s", AtmosphericPressure(value).value(unit), unit.label)
}

fun waveText(meters: Double?, unit: WaveHeightUnit, locale: Locale = Locale.getDefault()): String? {
    val value = meters ?: return null
    return String.format(locale, "%.1f %s", WaveHeight(value).value(unit), unit.label)
}

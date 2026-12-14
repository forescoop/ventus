package org.forescoop.ventus.ui.widget

import org.forescoop.ventus.ui.R as UiR
import android.content.Context
import java.util.Locale
import org.forescoop.ventus.R
import org.forescoop.ventus.data.model.Forecast
import org.forescoop.ventus.data.model.ForecastWidgetDay
import org.forescoop.ventus.data.model.ForecastWidgetEntry
import org.forescoop.ventus.data.model.ForecastWidgetHour
import org.forescoop.ventus.data.model.SpotForecast
import org.forescoop.ventus.ui.common.ForecastDateFormatter
import org.forescoop.ventus.ui.common.ForecastIntelligence
import org.forescoop.ventus.ui.common.ForecastUnitPreferences
import org.forescoop.ventus.ui.common.Knots
import org.forescoop.ventus.ui.common.Precipitation
import org.forescoop.ventus.ui.common.PrecipitationUnit
import org.forescoop.ventus.ui.common.Temperature
import org.forescoop.ventus.ui.common.formatPrecipitation
import org.forescoop.ventus.ui.common.formatPressure
import org.forescoop.ventus.ui.overview.overviewDays
import org.forescoop.ventus.ui.overview.overviewHours

object WidgetCondition {
    fun labelRes(symbols: List<String>): Int = when {
        symbols.any { it.contains("snow") } -> R.string.widget_cond_snow
        symbols.any { it.contains("rain") || it.contains("drizzle") } -> R.string.widget_cond_rain
        symbols.any { it.contains("fog") } -> R.string.widget_cond_fog
        "cloud.fill" in symbols -> R.string.widget_cond_overcast
        symbols.any { it.startsWith("cloud.sun") || it.startsWith("cloud.moon") } -> R.string.widget_cond_partly
        "cloud" in symbols -> R.string.widget_cond_cloudy
        symbols.any { it.startsWith("wind") || it.startsWith("tornado") || it.startsWith("tropicalstorm") || it.startsWith("hurricane") } -> R.string.widget_cond_windy
        else -> R.string.widget_cond_clear
    }
}

object ForecastWidgetEntryBuilder {

    fun dayRainMillimeters(weather: Forecast?, hours: List<String>): Double? {
        val amounts = hours.mapNotNull { weather?.precipitation1(it) ?: weather?.precipitation(it) }
        return if (amounts.isEmpty()) null else amounts.sum()
    }

    fun dayRainText(millimeters: Double?, unit: PrecipitationUnit, locale: Locale = Locale.getDefault()): String? {
        val value = millimeters?.let { Precipitation(it).value(unit) } ?: return null
        val text = when {
            unit == PrecipitationUnit.INCHES -> String.format(locale, "%.2f", value)
            value < 1 -> String.format(locale, "%.1f", value)
            else -> String.format(locale, "%.0f", value)
        }
        if ((text.replace(',', '.').toDoubleOrNull() ?: 0.0) <= 0.0) return null
        return "$text ${unit.label}"
    }

    fun build(
        context: Context,
        forecast: SpotForecast,
        prefs: ForecastUnitPreferences,
        updatedAtMillis: Long = System.currentTimeMillis(),
        use24Hour: Boolean = android.text.format.DateFormat.is24HourFormat(context)
    ): ForecastWidgetEntry {
        val hour = forecast.currentForecastHour ?: forecast.availableForecastHours.firstOrNull() ?: "0"
        val weather = forecast.forecast
        val locale = Locale.getDefault()
        val tempUnit = prefs.temperatureUnit
        fun degrees(celsius: Double) = String.format(locale, "%.0f°", Temperature(celsius).value(tempUnit))

        val tempReading = weather?.temperatureReal(hour) ?: weather?.temperature(hour)
        val tempValue = tempReading ?: 0.0
        val windValue = weather?.windSpeed(hour)
        val gustValue = weather?.windGustsKnots(hour)
        val rainValue = weather?.precipitation(hour) ?: weather?.precipitation1(hour)
        val range = forecast.dailyTemperatureRange(hour)

        fun windText(knots: Double) = String.format(locale, "%.0f %s", Knots(knots).value(prefs.windSpeedUnit), prefs.windSpeedUnit.label)
        val zone = java.util.TimeZone.getTimeZone(forecast.tz ?: "UTC")
        fun middayHour(hours: List<String>): String? = hours.minByOrNull { h ->
            val calendar = java.util.Calendar.getInstance(zone)
            forecast.forecastDate(h)?.let { calendar.time = it }
            kotlin.math.abs(calendar.get(java.util.Calendar.HOUR_OF_DAY) - 12)
        }

        val hourly = forecast.overviewHours(limit = 11).drop(1).map { h ->
            val t = weather?.temperatureReal(h) ?: weather?.temperature(h) ?: 0.0
            ForecastWidgetHour(
                label = ForecastDateFormatter.formatHour(forecast.forecastDate(h), forecast.tz, use24Hour),
                symbolName = forecast.weatherSymbolName(h),
                temperature = degrees(t),
                temperatureCelsius = t,
                wind = weather?.windSpeed(h)?.let(::windText),
                windDirectionDegrees = weather?.windDirection(h)
            )
        }

        val daily = forecast.overviewDays(context.getString(UiR.string.today), locale, maxDays = 11).map { day ->
            val midday = middayHour(day.hours)
            val rainTotal = dayRainMillimeters(weather, day.hours)
            ForecastWidgetDay(
                wind = midday?.let { weather?.windSpeed(it) }?.let(::windText),
                gust = midday?.let { weather?.windGustsKnots(it) }?.let(::windText),
                windDirectionDegrees = midday?.let { weather?.windDirection(it) },
                label = day.label,
                symbolName = day.symbolName,
                low = degrees(day.low),
                high = degrees(day.high),
                lowValue = day.low,
                highValue = day.high,
                rain = dayRainText(rainTotal, prefs.precipitationUnit, locale),
                rainMillimeters = rainTotal
            )
        }

        val updated = ForecastDateFormatter.formatTime(java.util.Date(updatedAtMillis), null, use24Hour)

        return ForecastWidgetEntry(
            locationName = forecast.displayName,
            temperature = tempReading?.let { String.format(locale, "%.0f%s", Temperature(it).value(tempUnit), tempUnit.label) } ?: "—",
            temperatureCelsius = tempValue,
            wind = windValue?.let(::windText) ?: "—",
            gust = gustValue?.let(::windText) ?: "—",
            windDirection = weather?.windDirectionName(hour) ?: "—",
            windDirectionDegrees = weather?.windDirection(hour) ?: 0.0,
            rain = rainValue?.let { formatPrecipitation(it, prefs.precipitationUnit, locale) } ?: "—",
            humidity = weather?.relativeHumidity(hour)?.let { "$it%" } ?: "—",
            cloudCover = weather?.cloudCoverTotal(hour)?.let { "$it%" } ?: "—",
            pressure = weather?.seaLevelPressure(hour)?.let { formatPressure(it, prefs.pressureUnit, locale) } ?: "—",
            symbolName = forecast.weatherSymbolName(hour),
            condition = context.getString(WidgetCondition.labelRes(forecast.weatherSymbolNames(hour))),
            high = range?.let { degrees(it.second) } ?: "—",
            low = range?.let { degrees(it.first) } ?: "—",
            insight = ForecastIntelligence.summary(context, forecast, hour, prefs, locale),
            hourly = hourly,
            daily = daily,
            spotId = forecast.idSpot,
            updated = context.getString(R.string.widget_updated, updated)
        )
    }
}

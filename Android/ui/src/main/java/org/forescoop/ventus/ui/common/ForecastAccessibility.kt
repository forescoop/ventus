package org.forescoop.ventus.ui.common

import android.content.Context
import org.forescoop.ventus.ui.R
import org.forescoop.ventus.data.model.SpotForecast
import kotlin.math.roundToInt

object ForecastAccessibility {
    fun summary(
        context: Context,
        forecast: SpotForecast,
        hour: String?,
        temperatureUnit: TemperatureUnit = TemperatureUnit.CELSIUS,
        windUnit: WindSpeedUnit = WindSpeedUnit.KNOTS,
        precipitationUnit: PrecipitationUnit = PrecipitationUnit.MILLIMETERS
    ): String {
        val selectedHour = hour ?: forecast.currentForecastHour
        val weather = forecast.forecast
        val temperature = weather?.temperatureReal(selectedHour) ?: weather?.temperature(selectedHour)
        val wind = weather?.windSpeed(selectedHour)
        val rain = weather?.precipitation1(selectedHour) ?: weather?.precipitation(selectedHour)

        val values = mutableListOf<String>()
        values.add(forecast.displayName)
        
        temperature?.let {
            values.add(context.getString(R.string.accessibility_temp_label, "${Temperature(it).value(temperatureUnit).roundToInt()}${temperatureUnit.label}"))
        }
        
        wind?.let {
            values.add(context.getString(R.string.accessibility_wind_label, formatWindSpeed(it, windUnit)))
        }
        
        rain?.let {
            values.add(context.getString(R.string.accessibility_rain_label, formatPrecipitation(it, precipitationUnit)))
        }
        
        return values.joinToString(", ")
    }
}

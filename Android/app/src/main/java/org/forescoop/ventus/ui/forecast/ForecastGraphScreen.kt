//
//  ForecastGraphScreen.kt
//  Ventus
//
//  Created by Javier Fuchs on 2026-08-20.
//  Copyright © 2026 Mobile Patagonia. All rights reserved.
//

package org.forescoop.ventus.ui.forecast

import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.*
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import org.forescoop.ventus.R
import org.forescoop.ventus.data.model.CustomColor
import org.forescoop.ventus.data.model.ForecastGraphPoint
import org.forescoop.ventus.data.model.ForecastMoonCalendar
import org.forescoop.ventus.data.model.SpotForecast
import org.forescoop.ventus.ui.common.Temperature
import java.util.*

import org.forescoop.ventus.ui.common.*

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalPermissionsApi::class)
@Composable
fun ForecastGraphScreen(
    spotForecast: SpotForecast,
    onOpenModels: (() -> Unit)? = null,
    tempUnit: TemperatureUnit = TemperatureUnit.CELSIUS,
    windUnit: WindSpeedUnit = WindSpeedUnit.KNOTS,
    pressureUnit: PressureUnit = PressureUnit.HECTOPASCALS,
    precipitationUnit: PrecipitationUnit = PrecipitationUnit.MILLIMETERS,
    waveUnit: WaveHeightUnit = WaveHeightUnit.METERS,
    windColors: List<CustomColor> = emptyList(),
    temperatureColors: List<CustomColor> = emptyList(),
    hourStep: Int = 1,
    selectedHour: String? = null,
    onSelectHour: (String) -> Unit = {},
    onNavigateToDashboard: () -> Unit,
    onNavigateToGrid: () -> Unit,
    onNavigateToGraph: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToSearch: () -> Unit,
    onCurrentLocationClick: () -> Unit,
    onNavigateBack: () -> Unit,
    lastUpdatedAt: Long? = null,
    onRefresh: () -> Unit = {},
    isUpdating: Boolean = false,
    onStopUpdating: (() -> Unit)? = null
) {
    val points = remember(spotForecast, tempUnit, hourStep) { createPoints(spotForecast, tempUnit, hourStep) }
    val morph = remember { androidx.compose.animation.core.Animatable(1f) }
    var fromPoints by remember { mutableStateOf(points) }
    var lastPoints by remember { mutableStateOf(points) }
    LaunchedEffect(points) {
        if (points != lastPoints) {
            fromPoints = blendGraphPoints(fromPoints, lastPoints, morph.value)
            lastPoints = points
            morph.snapTo(0f)
            morph.animateTo(1f, androidx.compose.animation.core.tween(600, easing = androidx.compose.animation.core.FastOutSlowInEasing))
        }
    }
    val shownPoints = if (morph.value >= 1f) points else blendGraphPoints(fromPoints, points, morph.value)
    val windStops = remember(windColors) { ForecastGraphScale.stopsFrom(windColors, thresholdScale = 1 / 1.852) }
    val temperatureStops = remember(temperatureColors) { ForecastGraphScale.stopsFrom(temperatureColors, thresholdScale = 1.0) }
    val locationPermissionState = rememberPermissionState(
        android.Manifest.permission.ACCESS_COARSE_LOCATION
    )
    
    Surface(
        modifier = Modifier
            .fillMaxSize()
            .forecastAccessibilityContainer(
                label = ForecastAccessibility.summary(LocalContext.current, spotForecast, null, tempUnit, windUnit, precipitationUnit),
                hint = "",
                identifier = "forecast_graph_root"
            ),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
            val headerInline = org.forescoop.ventus.ui.dashboard.isPhoneLandscapeLayout()
            VentusTopBar(
                currentRoute = "graph",
                center = if (headerInline) {
                    {
                        org.forescoop.ventus.ui.dashboard.ForecastContextHeader(
                            spotForecast = spotForecast,
                            lastUpdatedAt = lastUpdatedAt,
                            onSelectLocation = onNavigateToSearch,
                            isUpdating = isUpdating,
                            onStopUpdating = onStopUpdating,
                            onRefresh = onRefresh,
                            inline = true
                        )
                    }
                } else null,
                onRefresh = onRefresh,
                onOpenModels = onOpenModels,
                onNavigateToDashboard = onNavigateToDashboard,
                onNavigateToGrid = onNavigateToGrid,
                onNavigateToGraph = onNavigateToGraph,
                onNavigateToSettings = onNavigateToSettings,
                onNavigateToSearch = onNavigateToSearch,
                onCurrentLocationClick = {
                    if (locationPermissionState.status.isGranted) {
                        onCurrentLocationClick()
                    } else {
                        locationPermissionState.launchPermissionRequest()
                    }
                },
            )
            
            if (!headerInline) org.forescoop.ventus.ui.dashboard.ForecastContextHeader(
                spotForecast = spotForecast,
                lastUpdatedAt = lastUpdatedAt,
                onSelectLocation = onNavigateToSearch,
                isUpdating = isUpdating,
                onStopUpdating = onStopUpdating,
                onRefresh = onRefresh
            )

            if (points.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.graph_unavailable))
                }
            } else {
                ForecastGraphContent(
                    shownPoints, tempUnit, windStops, temperatureStops,
                    timeZone = spotForecast.tz,
                    windUnit = windUnit,
                    pressureUnit = pressureUnit,
                    precipitationUnit = precipitationUnit,
                    waveUnit = waveUnit,
                    selectedHour = selectedHour,
                    onSelectHour = onSelectHour
                )
            }
        }
    }
}

private fun blendGraphPoints(from: List<ForecastGraphPoint>, to: List<ForecastGraphPoint>, t: Float): List<ForecastGraphPoint> {
    if (t >= 1f || from.isEmpty()) return to
    val old = from.associateBy { it.id }
    fun mix(a: Double?, b: Double?) = if (a != null && b != null) a + (b - a) * t else b
    return to.map { point ->
        val start = old[point.id] ?: return@map point
        point.copy(
            wind = mix(start.wind, point.wind),
            gust = mix(start.gust, point.gust),
            cloudCover = mix(start.cloudCover, point.cloudCover),
            humidity = mix(start.humidity, point.humidity),
            pressure = mix(start.pressure, point.pressure),
            temperature = mix(start.temperature, point.temperature),
            precipitation = mix(start.precipitation, point.precipitation),
            wave = mix(start.wave, point.wave),
            cloudCoverLow = mix(start.cloudCoverLow, point.cloudCoverLow),
            cloudCoverMid = mix(start.cloudCoverMid, point.cloudCoverMid),
            cloudCoverHigh = mix(start.cloudCoverHigh, point.cloudCoverHigh)
        )
    }
}

private fun createPoints(source: SpotForecast, tempUnit: TemperatureUnit = TemperatureUnit.CELSIUS, hourStep: Int = 1): List<ForecastGraphPoint> {
    val weather = source.forecast ?: return emptyList()
    val basePoints = source.graphHours(hourStep).mapNotNull { hour ->
        val date = source.forecastDate(hour) ?: return@mapNotNull null
        
        val windKts = weather.windSpeed(hour)
        val gustKts = weather.windGustsKnots(hour) ?: windKts
        
        ForecastGraphPoint(
            id = hour,
            date = date,
            wind = windKts,
            gust = gustKts,
            direction = weather.windDirection(hour),
            cloudCover = weather.cloudCoverTotal(hour)?.toDouble(),
            humidity = weather.relativeHumidity(hour)?.toDouble(),
            pressure = weather.seaLevelPressure(hour),
            temperature = (weather.temperatureReal(hour) ?: weather.temperature(hour))?.let { Temperature(it).value(tempUnit) },
            precipitation = weather.precipitation1(hour) ?: weather.precipitation(hour),
            wave = weather.waveHeight(hour),
            cloudCoverLow = weather.cloudCoverLow(hour)?.toDouble(),
            cloudCoverMid = weather.cloudCoverMid(hour)?.toDouble(),
            cloudCoverHigh = weather.cloudCoverHigh(hour)?.toDouble(),
            isNight = !source.isDaylight(date)
        )
    }
    
    if (basePoints.size < 2) return basePoints
    
    val daylightPoints = source.insertingDaylightEvents<ForecastGraphPoint>(
        items = basePoints,
        dateProvider = { it.date },
        makeEvent = { prev, next, eventDate, symbolName ->
            ForecastGraphPoint(
                id = "sun:$symbolName:${prev.id}:${next.id}",
                date = eventDate,
                wind = midpoint(prev.wind, next.wind),
                gust = midpoint(prev.gust, next.gust),
                direction = prev.direction?.let { p -> next.direction?.let { n -> circularMean(p, n) } } ?: prev.direction ?: next.direction,
                cloudCover = midpoint(prev.cloudCover, next.cloudCover),
                humidity = midpoint(prev.humidity, next.humidity),
                pressure = midpoint(prev.pressure, next.pressure),
                temperature = midpoint(prev.temperature, next.temperature),
                precipitation = midpoint(prev.precipitation, next.precipitation)
            )
        }
    )
    
    if (daylightPoints.isEmpty()) return daylightPoints
    
    val firstDate = daylightPoints.first().date
    val lastDate = daylightPoints.last().date
    val moonEvents = ForecastMoonCalendar.events(source, firstDate, lastDate)
    
    val moonPoints = moonEvents.mapNotNull { event ->
        val nearest = daylightPoints.minByOrNull { Math.abs(it.date.time - event.first.time) } ?: return@mapNotNull null
        ForecastGraphPoint(
            id = "moon:${event.second}:${nearest.id}",
            date = event.first,
            wind = nearest.wind,
            gust = nearest.gust,
            direction = nearest.direction,
            cloudCover = nearest.cloudCover,
            humidity = nearest.humidity,
            pressure = nearest.pressure,
            temperature = nearest.temperature,
            precipitation = nearest.precipitation
        )
    }
    
    return (daylightPoints + moonPoints).sortedBy { it.date }
}

internal fun midpoint(first: Double?, second: Double?): Double? =
    if (first != null && second != null) (first + second) / 2 else first ?: second

internal fun circularMean(first: Double, second: Double): Double {
    val a = Math.toRadians(first)
    val b = Math.toRadians(second)
    val degrees = Math.toDegrees(Math.atan2(Math.sin(a) + Math.sin(b), Math.cos(a) + Math.cos(b)))
    return (degrees + 360.0) % 360.0
}

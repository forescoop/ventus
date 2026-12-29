package org.forescoop.ventus.ui.widget

import org.forescoop.ventus.ui.R as UiR
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.currentState
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.forescoop.ventus.MainActivity
import org.forescoop.ventus.R
import org.forescoop.ventus.VentusApplication
import org.forescoop.ventus.data.local.PreferenceStore
import org.forescoop.ventus.data.model.ForecastPrecipitationSettings
import org.forescoop.ventus.data.model.ForecastWidgetDay
import org.forescoop.ventus.data.model.PrecipitationMixMode
import org.forescoop.ventus.data.model.restrictedTo
import org.forescoop.ventus.data.model.withMix
import org.forescoop.ventus.data.model.ForecastWidgetEntry
import org.forescoop.ventus.data.model.ForecastWidgetHour
import org.forescoop.ventus.ui.common.ForecastSelection
import org.forescoop.ventus.data.provider.ForecastLocation
import org.forescoop.ventus.data.provider.ForecastModelSelection
import org.forescoop.ventus.data.provider.SavedLimitedDataOnly
import org.forescoop.ventus.ui.common.ForecastUnitDefaults
import org.forescoop.ventus.ui.common.ForecastUnitPreferences
import org.forescoop.ventus.ui.common.TemperatureUnit
import org.forescoop.ventus.ui.common.PrecipitationUnit
import org.forescoop.ventus.ui.common.FreezingLevelUnit
import org.forescoop.ventus.ui.common.PressureUnit
import org.forescoop.ventus.ui.common.WaveHeightUnit
import org.forescoop.ventus.ui.common.WeatherColorScale
import org.forescoop.ventus.ui.common.WindSpeedUnit
import org.forescoop.ventus.ui.common.conditionDrawable
import org.forescoop.ventus.ui.common.formatWindDirection
import org.forescoop.ventus.ui.theme.SecondaryLabelDark
import org.forescoop.ventus.ui.theme.SecondaryLabelLight
import org.forescoop.ventus.ui.theme.VentusPalette

object ForecastWidgetUpdater {
    const val EXTRA_SPOT_ID = "org.forescoop.ventus.widget.SPOT_ID"
    val spotKey = ActionParameters.Key<String>(EXTRA_SPOT_ID)

    suspend fun refresh(context: Context) {
        refresh(context, ForecastWidget())
        refresh(context, MediumForecastWidget())
        refresh(context, LargeForecastWidget())
    }

    suspend fun refresh(context: Context, widget: GlanceAppWidget) {
        val now = System.currentTimeMillis()
        GlanceAppWidgetManager(context).getGlanceIds(widget.javaClass).forEach { id ->
            updateAppWidgetState(context, id) { it[WIDGET_REFRESH_KEY] = now }
            widget.update(context, id)
        }
    }
}

data class WidgetColors(
    val background: ColorProvider,
    val text: ColorProvider,
    val secondary: ColorProvider,
    val accent: ColorProvider,
    val divider: ColorProvider,
    val tint: ColorProvider
) {
    companion object {
        fun from(palette: VentusPalette) = WidgetColors(
            background = ColorProvider(day = palette.background(false), night = palette.background(true)),
            text = ColorProvider(day = palette.primaryText(false), night = palette.primaryText(true)),
            secondary = if (palette.isSystem) ColorProvider(day = SecondaryLabelLight, night = SecondaryLabelDark)
            else ColorProvider(day = palette.primaryText(false).copy(alpha = 0.7f), night = palette.primaryText(true).copy(alpha = 0.7f)),
            accent = ColorProvider(day = palette.accent(false), night = palette.accent(true)),
            divider = ColorProvider(day = palette.primaryText(false).copy(alpha = 0.15f), night = palette.primaryText(true).copy(alpha = 0.2f)),
            tint = ColorProvider(day = palette.accent(false).copy(alpha = 0.12f), night = palette.accent(true).copy(alpha = 0.2f))
        )
    }
}

enum class WidgetKind { SMALL, MEDIUM, LARGE }

class MediumForecastWidget : ForecastWidget(WidgetKind.MEDIUM)
class LargeForecastWidget : ForecastWidget(WidgetKind.LARGE)

open class ForecastWidget(private val kind: WidgetKind = WidgetKind.SMALL) : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val initial = loadEntry(context)
        provideContent {
            val refreshedAt = currentState(WIDGET_REFRESH_KEY)
            var loaded by remember { mutableStateOf(initial) }
            LaunchedEffect(refreshedAt) {
                if (refreshedAt != null) loaded = loadEntry(context)
            }
            GlanceTheme {
                ForecastWidgetContent(loaded.first, WidgetColors.from(loaded.second), kind)
            }
        }
    }

    private suspend fun loadEntry(context: Context): Pair<ForecastWidgetEntry, VentusPalette> {
        val app = context.applicationContext as VentusApplication
        val provider = app.forecastProvider
        val prefs = PreferenceStore(context)
        val (spotId, place) = ForecastSelection.current(prefs)
        val unitDefaults = ForecastUnitDefaults.system(context)
        val windUnit = WindSpeedUnit.fromWindguruPreference(prefs.getString(PreferenceStore.KEY_WIND_UNIT).first()) ?: unitDefaults.wind
        val tempUnit = TemperatureUnit.fromWindguruPreference(prefs.getString(PreferenceStore.KEY_TEMP_UNIT).first()) ?: unitDefaults.temperature
        val unitPreferences = ForecastUnitPreferences(
            temperatureUnit = tempUnit,
            windSpeedUnit = windUnit,
            precipitationUnit = PrecipitationUnit.fromPreference(prefs.getString(PreferenceStore.KEY_PRECIP_UNIT).first(), unitDefaults.precipitation),
            freezingLevelUnit = FreezingLevelUnit.fromPreference(prefs.getString(PreferenceStore.KEY_FREEZING_LEVEL_UNIT).first(), unitDefaults.freezingLevel),
            pressureUnit = PressureUnit.fromPreference(prefs.getString(PreferenceStore.KEY_PRESSURE_UNIT).first(), unitDefaults.pressure),
            waveHeightUnit = WaveHeightUnit.fromPreference(prefs.getString(PreferenceStore.KEY_WAVE_HEIGHT_UNIT).first(), unitDefaults.waveHeight)
        )
        val palette = VentusPalette.from(prefs.getString(PreferenceStore.KEY_THEME_TYPE).first())
        val entry = try {
            requireNotNull(place)
            val mixMode = PrecipitationMixMode.from(prefs.getString(ForecastPrecipitationSettings.KEY_MIX_MODE).first())
            val selectedModels = ForecastModelSelection.selection(prefs.getString(place.modelSelectionKey).first())
            val location = ForecastLocation(place.latitude, place.longitude, place.name, country = place.country, spotId = place.spotId)
            val forecast = withContext(SavedLimitedDataOnly) { provider.forecast(location) }
                .withMix(mixMode)
                .restrictedTo(selectedModels)
                .withMix(mixMode)
            val built = ForecastWidgetEntryBuilder.build(context, forecast, unitPreferences)
            val name = place.name?.takeIf { it.isNotBlank() }
            val sourced = built.copy(sources = provider.sourceShortNames(selectedModels))
            if (name != null) sourced.copy(locationName = name, insight = sourced.insight.replace(sourced.locationName, name)) else sourced
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            ForecastWidgetEntry.placeholder.copy(errorMessage = context.getString(UiR.string.forecast_unavailable), spotId = spotId)
        }
        return entry to palette
    }
}

@Composable
fun ForecastWidgetContent(entry: ForecastWidgetEntry, colors: WidgetColors, kind: WidgetKind = WidgetKind.SMALL) {
    val open = entry.spotId?.let { actionStartActivity<MainActivity>(actionParametersOf(ForecastWidgetUpdater.spotKey to it)) }
        ?: actionStartActivity<MainActivity>()
    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(20.dp)
            .background(colors.background)
            .clickable(open)
    ) {
        when {
            entry.errorMessage != null -> ErrorWidget(entry, colors)
            kind == WidgetKind.LARGE -> LargeWidget(entry, colors)
            kind == WidgetKind.MEDIUM -> MediumWidget(entry, colors)
            else -> SmallWidget(entry, colors)
        }
    }
}

@Composable
private fun ErrorWidget(entry: ForecastWidgetEntry, colors: WidgetColors) {
    Column(
        modifier = GlanceModifier.fillMaxSize().padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(ImageProvider(org.forescoop.ventus.ui.R.drawable.ic_cond_cloud), null, GlanceModifier.size(28.dp), colorFilter = ColorFilter.tint(colors.secondary))
        Text(entry.errorMessage.orEmpty(), style = TextStyle(fontSize = 12.sp, color = colors.secondary))
    }
}

@Composable
private fun ConditionImage(symbol: String, size: androidx.compose.ui.unit.Dp, colors: WidgetColors) {
    Image(
        provider = ImageProvider(conditionDrawable(symbol)),
        contentDescription = null,
        modifier = GlanceModifier.size(size),
        colorFilter = ColorFilter.tint(colors.accent)
    )
}

@Composable
private fun TemperaturePill(text: String, celsius: Double, fontSize: Int) {
    Box(
        modifier = GlanceModifier
            .cornerRadius(8.dp)
            .background(ColorProvider(WeatherColorScale.temperatureColor(celsius)))
            .padding(horizontal = 6.dp, vertical = 1.dp)
    ) {
        Text(text, maxLines = 1, style = TextStyle(fontSize = fontSize.sp, fontWeight = FontWeight.Bold, color = ColorProvider(Color.Black)))
    }
}

@Composable
private fun Divider(colors: WidgetColors) {
    Box(modifier = GlanceModifier.fillMaxWidth().height(1.dp).background(colors.divider)) {}
}

@Composable
private fun PlaceTitle(entry: ForecastWidgetEntry, colors: WidgetColors, iconSize: androidx.compose.ui.unit.Dp, fontSize: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        ConditionImage(entry.symbolName, iconSize, colors)
        Spacer(GlanceModifier.width(6.dp))
        Text(entry.locationName, maxLines = 1, style = TextStyle(fontWeight = FontWeight.Bold, fontSize = fontSize.sp, color = colors.text))
    }
}

@Composable
private fun TemperatureWithRange(entry: ForecastWidgetEntry, colors: WidgetColors, fontSize: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        TemperaturePill(entry.temperature, entry.temperatureCelsius, fontSize)
        if (entry.low != entry.high) {
            Spacer(GlanceModifier.width(4.dp))
            Column {
                Text("↓ ${entry.low}", maxLines = 1, style = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Medium, color = colors.secondary))
                Text("↑ ${entry.high}", maxLines = 1, style = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Medium, color = colors.secondary))
            }
        }
    }
}

private fun splitMeasurement(text: String): Pair<String, String?> {
    val parts = text.trim().split(Regex("\\s+"))
    val value = parts.firstOrNull()?.takeIf { it.isNotEmpty() } ?: return "" to null
    return value to parts.drop(1).joinToString(" ").ifEmpty { null }
}

@Composable
private fun WindGusts(entry: ForecastWidgetEntry, colors: WidgetColors) {
    val context = LocalContext.current
    Column {
        WindLine(context.getString(R.string.overview_wind), formatWindDirection(entry.windDirectionDegrees, false), entry.wind, colors)
        WindLine(context.getString(R.string.overview_gusts), null, entry.gust, colors)
    }
}

@Composable
private fun WindLine(label: String, arrow: String?, measurement: String, colors: WidgetColors) {
    val (value, unit) = splitMeasurement(measurement)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, maxLines = 1, style = TextStyle(fontSize = 10.sp, color = colors.secondary))
        Spacer(GlanceModifier.width(4.dp))
        arrow?.let {
            Text(it, maxLines = 1, style = TextStyle(fontSize = 13.sp, color = colors.secondary))
            Spacer(GlanceModifier.width(3.dp))
        }
        Text(value, maxLines = 1, style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.text))
        unit?.let {
            Spacer(GlanceModifier.width(2.dp))
            Text(it, maxLines = 1, style = TextStyle(fontSize = 10.sp, color = colors.secondary))
        }
    }
}

@Composable
private fun SymbolMetric(symbol: String, value: String, colors: WidgetColors) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Image(ImageProvider(conditionDrawable(symbol)), null, GlanceModifier.size(12.dp), colorFilter = ColorFilter.tint(colors.secondary))
        Spacer(GlanceModifier.width(3.dp))
        Text(value, maxLines = 1, style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium, color = colors.text))
    }
}

@Composable
private fun RainCloud(entry: ForecastWidgetEntry, colors: WidgetColors) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        SymbolMetric("cloud.rain.fill", entry.rain, colors)
        Dot(colors)
        SymbolMetric("cloud.fill", entry.cloudCover, colors)
    }
}

@Composable
private fun Dot(colors: WidgetColors) {
    Text(" · ", maxLines = 1, style = TextStyle(fontSize = 11.sp, color = colors.secondary))
}

@Composable
private fun Header(entry: ForecastWidgetEntry, colors: WidgetColors, showsRainCloud: Boolean = false, spacing: androidx.compose.ui.unit.Dp = 4.dp) {
    Column(modifier = GlanceModifier.fillMaxWidth()) {
        PlaceTitle(entry, colors, 22.dp, 15)
        Spacer(GlanceModifier.height(spacing))
        Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TemperatureWithRange(entry, colors, 20)
            Spacer(GlanceModifier.defaultWeight())
            if (showsRainCloud) {
                RainCloud(entry, colors)
                Spacer(GlanceModifier.defaultWeight())
            }
            WindGusts(entry, colors)
        }
    }
}

@Composable
private fun InsightBox(text: String, colors: WidgetColors, maxLines: Int) {
    Box(
        modifier = GlanceModifier.fillMaxWidth().cornerRadius(10.dp).background(colors.tint)
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Text(text, maxLines = maxLines, style = TextStyle(fontSize = 12.sp, color = colors.text))
    }
}

private fun hourWind(hour: ForecastWidgetHour): String {
    val wind = hour.wind ?: return ""
    val arrow = hour.windDirectionDegrees?.let { formatWindDirection(it, false) }
    return listOfNotNull(arrow, splitMeasurement(wind).first).joinToString(" ")
}

@Composable
private fun HourlyRow(hours: List<ForecastWidgetHour>, colors: WidgetColors, labelSize: Int = 11, iconSize: androidx.compose.ui.unit.Dp = 22.dp, temperatureSize: Int = 13, showsWind: Boolean = false, showsIcon: Boolean = true, spacing: androidx.compose.ui.unit.Dp = 3.dp) {
    Row(modifier = GlanceModifier.fillMaxWidth()) {
        hours.forEach { hour ->
            Column(modifier = GlanceModifier.defaultWeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(hour.label, maxLines = 1, style = TextStyle(fontSize = labelSize.sp, fontWeight = FontWeight.Medium, color = colors.secondary))
                if (showsIcon) {
                    Spacer(GlanceModifier.height(spacing))
                    ConditionImage(hour.symbolName, iconSize, colors)
                    Spacer(GlanceModifier.height(spacing))
                }
                Text(hour.temperature, maxLines = 1, style = TextStyle(fontSize = temperatureSize.sp, fontWeight = FontWeight.Bold, color = ColorProvider(WeatherColorScale.temperatureColor(hour.temperatureCelsius))))
                if (showsWind) {
                    Text(hourWind(hour), maxLines = 1, style = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Medium, color = colors.secondary))
                }
            }
        }
    }
}

@Composable
private fun DailyRows(days: List<ForecastWidgetDay>, colors: WidgetColors, track: Float, compact: Boolean, showsRain: Boolean = false) {
    val low = days.minOfOrNull { it.lowValue } ?: 0.0
    val high = days.maxOfOrNull { it.highValue } ?: 1.0
    val span = (high - low).coerceAtLeast(1.0)
    val fontSize = if (compact) 10 else 11
    days.forEach { day ->
        Row(modifier = GlanceModifier.fillMaxWidth().padding(vertical = if (compact) 1.dp else 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(day.label, maxLines = 1, modifier = GlanceModifier.width(if (compact) 40.dp else 44.dp), style = TextStyle(fontSize = fontSize.sp, fontWeight = FontWeight.Medium, color = colors.text))
            ConditionImage(day.symbolName, if (compact) 15.dp else 18.dp, colors)
            Spacer(GlanceModifier.width(4.dp))
            Text(day.low, maxLines = 1, modifier = GlanceModifier.width(28.dp), style = TextStyle(fontSize = fontSize.sp, color = colors.secondary))
            val start = ((day.lowValue - low) / span * track).toFloat().coerceIn(0f, track - 6f)
            val width = ((day.highValue - day.lowValue) / span * track).toFloat().coerceIn(6f, track - start)
            Box(modifier = GlanceModifier.width(track.dp).height(5.dp).cornerRadius(3.dp).background(colors.divider)) {
                Row {
                    Spacer(GlanceModifier.width(start.dp))
                    Box(
                        modifier = GlanceModifier.width(width.dp).height(5.dp).cornerRadius(3.dp)
                            .background(ColorProvider(WeatherColorScale.temperatureColor((day.lowValue + day.highValue) / 2)))
                    ) {}
                }
            }
            Text(day.high, maxLines = 1, modifier = GlanceModifier.width(30.dp).padding(start = 4.dp), style = TextStyle(fontSize = fontSize.sp, fontWeight = FontWeight.Bold, color = colors.text))
            if (showsRain) {
                Text(day.rain ?: "", maxLines = 1, modifier = GlanceModifier.width((RAIN_COLUMN_WIDTH * fontScale()).dp).padding(start = 4.dp), style = TextStyle(fontSize = fontSize.sp, color = if (day.rain != null) colors.accent else colors.secondary))
            }
            Spacer(GlanceModifier.defaultWeight())
            DayWind(day, colors, fontSize)
        }
    }
}

@Composable
private fun DayWind(day: ForecastWidgetDay, colors: WidgetColors, fontSize: Int) {
    val wind = day.wind ?: return
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(formatWindDirection(day.windDirectionDegrees, false), maxLines = 1, style = TextStyle(fontSize = (fontSize + 2).sp, color = colors.secondary))
        Spacer(GlanceModifier.width(3.dp))
        Text(splitMeasurement(wind).first, maxLines = 1, style = TextStyle(fontSize = fontSize.sp, fontWeight = FontWeight.Medium, color = colors.text))
        day.gust?.let {
            Text(" / ${splitMeasurement(it).first}", maxLines = 1, style = TextStyle(fontSize = fontSize.sp, color = colors.secondary))
        }
    }
}

@Composable
private fun SourceLabel(entry: ForecastWidgetEntry, colors: WidgetColors) {
    Text(entry.sources.joinToString("-"), maxLines = 1, style = TextStyle(fontSize = 9.sp, fontWeight = FontWeight.Medium, color = colors.secondary))
}

@Composable
private fun fontScale(): Float = LocalContext.current.resources.configuration.fontScale.coerceAtLeast(1f)

internal fun largeDayRowCount(heightDp: Float, fontScale: Float, available: Int): Int {
    if (heightDp <= 0f) return minOf(6, available)
    val fixed = 202f * fontScale
    val row = 22f * fontScale
    return ((heightDp - fixed) / row).toInt().coerceIn(0, minOf(available, MAX_GLANCE_CHILDREN))
}

internal fun largeTrackWidth(widthDp: Float, fontScale: Float = 1f): Float =
    if (widthDp <= 0f) 60f else (widthDp - 212f - RAIN_COLUMN_WIDTH * fontScale).coerceIn(24f, 60f)

private const val RAIN_COLUMN_WIDTH = 58
private const val MAX_GLANCE_CHILDREN = 10

internal enum class HourlyDetail { FULL, COMPACT, NO_WIND, NO_ICON, HIDDEN }

internal fun mediumHourlyDetail(heightDp: Float, fontScale: Float): HourlyDetail = when {
    heightDp <= 0f || heightDp >= 64f + 110f * fontScale -> HourlyDetail.FULL
    heightDp >= 44f + 108f * fontScale -> HourlyDetail.COMPACT
    heightDp >= 44f + 94f * fontScale -> HourlyDetail.NO_WIND
    heightDp >= 22f + 92f * fontScale -> HourlyDetail.NO_ICON
    else -> HourlyDetail.HIDDEN
}

internal fun smallHourlyDetail(heightDp: Float, fontScale: Float): HourlyDetail = when {
    heightDp <= 0f || heightDp >= 56f + 116f * fontScale -> HourlyDetail.FULL
    heightDp >= 43f + 111f * fontScale -> HourlyDetail.COMPACT
    heightDp >= 25f + 111f * fontScale -> HourlyDetail.NO_ICON
    else -> HourlyDetail.HIDDEN
}

internal fun mediumInsightLines(heightDp: Float, fontScale: Float): Int = when {
    heightDp >= 224f * fontScale -> 2
    heightDp >= 206f * fontScale -> 1
    else -> 0
}

@Composable
private fun SmallWidget(entry: ForecastWidgetEntry, colors: WidgetColors) {
    val size = LocalSize.current
    val detail = smallHourlyDetail(size.height.value, fontScale())
    val isCompact = detail != HourlyDetail.FULL
    val isWide = size.width.value >= 200f * fontScale()
    Column(
        modifier = GlanceModifier.fillMaxSize().padding(horizontal = 12.dp, vertical = if (isCompact) 10.dp else 12.dp)
            .semantics { contentDescription = "${entry.locationName}, ${entry.temperature}, ${entry.condition}" }
    ) {
        PlaceTitle(entry, colors, 18.dp, 14)
        Spacer(GlanceModifier.height(if (isCompact) 3.dp else 6.dp))
        TemperatureWithRange(entry, colors, if (isCompact) 18 else 20)
        Spacer(GlanceModifier.height(2.dp))
        if (isWide) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(entry.condition, maxLines = 1, style = TextStyle(fontSize = 12.sp, color = colors.text))
                Dot(colors)
                RainCloud(entry, colors)
            }
        } else {
            RainCloud(entry, colors)
        }
        Spacer(GlanceModifier.defaultWeight())
        if (detail != HourlyDetail.HIDDEN) {
            HourlyRow(
                entry.hourly.take(3), colors, labelSize = 10, iconSize = if (isCompact) 16.dp else 18.dp, temperatureSize = 12,
                showsIcon = detail != HourlyDetail.NO_ICON, spacing = if (isCompact) 1.dp else 3.dp
            )
            Spacer(GlanceModifier.defaultWeight())
        }
        WindLine(LocalContext.current.getString(R.string.overview_wind), formatWindDirection(entry.windDirectionDegrees, false), "${splitMeasurement(entry.wind).first}/${entry.gust}", colors)
    }
}

@Composable
private fun MediumWidget(entry: ForecastWidgetEntry, colors: WidgetColors) {
    val size = LocalSize.current
    val insightLines = if (entry.insight.isBlank()) 0 else mediumInsightLines(size.height.value, fontScale())
    val detail = mediumHourlyDetail(size.height.value, fontScale())
    val isCompact = detail != HourlyDetail.FULL
    Column(modifier = GlanceModifier.fillMaxSize().padding(horizontal = 14.dp, vertical = if (isCompact) 10.dp else 14.dp)) {
        Header(
            entry, colors, showsRainCloud = size.width.value <= 0f || size.width.value >= 300f * fontScale(),
            spacing = if (isCompact) 2.dp else 4.dp
        )
        if (insightLines > 0) {
            Spacer(GlanceModifier.height(6.dp))
            InsightBox(entry.insight, colors, insightLines)
        }
        Spacer(GlanceModifier.defaultWeight())
        if (detail != HourlyDetail.HIDDEN) {
            HourlyRow(
                entry.hourly.take(6), colors, labelSize = if (isCompact) 11 else 12, iconSize = if (isCompact) 20.dp else 26.dp,
                temperatureSize = if (isCompact) 13 else 15, showsWind = detail == HourlyDetail.FULL || detail == HourlyDetail.COMPACT,
                showsIcon = detail != HourlyDetail.NO_ICON, spacing = if (isCompact) 1.dp else 3.dp
            )
        }
    }
}

@Composable
private fun LargeWidget(entry: ForecastWidgetEntry, colors: WidgetColors) {
    Column(modifier = GlanceModifier.fillMaxSize().padding(14.dp)) {
        Header(entry, colors)
        Spacer(GlanceModifier.height(10.dp))
        HourlyRow(entry.hourly.take(6), colors, labelSize = 12, iconSize = 24.dp, temperatureSize = 14)
        Spacer(GlanceModifier.height(10.dp))
        Divider(colors)
        Spacer(GlanceModifier.height(6.dp))
        val size = LocalSize.current
        val days = entry.daily.drop(1)
        Column(modifier = GlanceModifier.fillMaxWidth()) {
            DailyRows(days.take(largeDayRowCount(size.height.value, fontScale(), days.size)), colors, track = largeTrackWidth(size.width.value, fontScale()), compact = false, showsRain = true)
        }
        Spacer(GlanceModifier.defaultWeight())
        Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            RainCloud(entry, colors)
            Spacer(GlanceModifier.defaultWeight())
            SourceLabel(entry, colors)
        }
    }
}

internal val WIDGET_REFRESH_KEY = longPreferencesKey("widget_refreshed_at")

open class ClockAwareWidgetReceiver(override val glanceAppWidget: GlanceAppWidget) : GlanceAppWidgetReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action != Intent.ACTION_TIME_CHANGED && intent.action != Intent.ACTION_TIMEZONE_CHANGED) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                runCatching { ForecastWidgetUpdater.refresh(context, glanceAppWidget) }
            } finally {
                pending.finish()
            }
        }
    }
}

class ForecastWidgetReceiver : ClockAwareWidgetReceiver(ForecastWidget())

class MediumForecastWidgetReceiver : ClockAwareWidgetReceiver(MediumForecastWidget())

class LargeForecastWidgetReceiver : ClockAwareWidgetReceiver(LargeForecastWidget())

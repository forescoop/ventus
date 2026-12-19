package org.forescoop.ventus.ui.forecast

import androidx.compose.foundation.layout.fillMaxWidth
import org.forescoop.ventus.ui.common.ForecastDateFormatter
import androidx.compose.material.icons.filled.Close
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.drawText
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.forescoop.ventus.ui.R
import org.forescoop.ventus.data.model.ForecastGraphPoint
import java.text.SimpleDateFormat
import java.util.TimeZone
import java.util.*
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight

import org.forescoop.ventus.ui.common.*

private val GraphHourWidth = 16.dp
private val GraphHorizontalInset = 14.dp

@Composable
fun ForecastGraphContent(
    points: List<ForecastGraphPoint>,
    tempUnit: TemperatureUnit = TemperatureUnit.CELSIUS,
    windStops: List<ForecastGraphColorStop> = ForecastGraphScale.windKnots,
    temperatureStops: List<ForecastGraphColorStop> = ForecastGraphScale.temperatureCelsius,
    timeZone: String? = null,
    windUnit: WindSpeedUnit = WindSpeedUnit.KNOTS,
    pressureUnit: PressureUnit = PressureUnit.HECTOPASCALS,
    precipitationUnit: PrecipitationUnit = PrecipitationUnit.MILLIMETERS,
    waveUnit: WaveHeightUnit = WaveHeightUnit.METERS,
    selectedHour: String? = null,
    onSelectHour: (String) -> Unit = {}
) {
    val textMeasurer = rememberTextMeasurer()
    val scrollState = rememberScrollState()
    val density = LocalDensity.current
    val samples = remember(points) { points.filterNot { it.isAstronomyEvent } }
    val events = remember(points) { points.filter { it.isAstronomyEvent } }
    val hourSpan = remember(samples) {
        if (samples.size < 2) 1.0 else ((samples.last().date.time - samples.first().date.time) / 3_600_000.0).coerceAtLeast(1.0)
    }
    val graphWidth = GraphHorizontalInset * 2 + GraphHourWidth * hourSpan.toFloat()
    val hasWave = samples.any { it.wave != null }
    val colors = ForecastGraphColors(
        text = MaterialTheme.colorScheme.onSurface,
        secondaryText = MaterialTheme.colorScheme.onSurfaceVariant,
        background = MaterialTheme.colorScheme.background,
        isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f,
        windStops = windStops.takeIf { it.size > 1 } ?: ForecastGraphScale.windKnots,
        temperatureStops = temperatureStops.takeIf { it.size > 1 } ?: ForecastGraphScale.temperatureCelsius,
        tempUnit = tempUnit,
        windUnit = windUnit,
        pressureUnit = pressureUnit,
        precipitationUnit = precipitationUnit,
        waveUnit = waveUnit
    )

    val sharedIndex = remember(samples, selectedHour) { selectedHour?.let { hour -> samples.indexOfFirst { it.id == hour }.takeIf { it >= 0 } } }
    var viewportWidth by remember { mutableStateOf(0) }
    LaunchedEffect(samples, viewportWidth > 0) {
        val first = samples.firstOrNull() ?: return@LaunchedEffect
        val focus = sharedIndex?.let { samples[it].date } ?: Date()
        val hoursAhead = ((focus.time - first.date.time) / 3_600_000.0).coerceAtLeast(0.0)
        val lead = if (sharedIndex != null) viewportWidth / 3f else 40f
        val target = with(density) { (GraphHorizontalInset + GraphHourWidth * hoursAhead.toFloat()).toPx() } - lead
        scrollState.scrollTo(target.toInt().coerceIn(0, scrollState.maxValue.coerceAtLeast(0)))
    }

    val allLayers = remember(samples) { GraphLayerSelection.available(samples) }
    var visibleLayers by rememberSaveable(stateSaver = GraphLayerSaver) { mutableStateOf(GraphLayer.entries.toSet()) }
    var selectedIndex by rememberSaveable(samples.size) { mutableStateOf(sharedIndex) }
    val opensCard = androidx.compose.ui.platform.LocalConfiguration.current.smallestScreenWidthDp >= 600
    var showsCard by rememberSaveable { mutableStateOf(opensCard) }
    val context = LocalContext.current
    val seriesSummary = remember(samples, visibleLayers, colors) { graphSeriesSummary(context, samples, visibleLayers, colors) }

    Column(modifier = Modifier.fillMaxSize()) {
        ForecastGraphLegend(
            hasWave = hasWave,
            colors = colors,
            visibleLayers = visibleLayers,
            onToggle = { visibleLayers = GraphLayerSelection.toggle(visibleLayers, it) },
            onShowOnly = { visibleLayers = GraphLayerSelection.showOnly(visibleLayers, it, allLayers) }
        )
        var chipWidth by remember { mutableStateOf(0) }
        val scope = rememberCoroutineScope()
        val selectedSample = selectedIndex?.let { samples.getOrNull(it) }
        val use24Hour = use24HourClock()
        val selectedLabel = selectedSample?.let { ForecastDateFormatter.formatHour(it.date, timeZone, use24Hour) }
        val zoneLabel = remember(timeZone) { ForecastDateFormatter.zoneLabel(timeZone) }
        var zoneLabelWidth by remember { mutableStateOf(0) }
        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { viewportWidth = it.width }
                .horizontalScroll(scrollState)
                .padding(vertical = 8.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .width(graphWidth)
                    .fillMaxHeight()
                    .heightIn(min = if (hasWave) 340.dp else 260.dp)
                    .semantics { contentDescription = seriesSummary }
                    .pointerInput(samples) {
                        detectTapGestures { offset ->
                            val first = samples.firstOrNull() ?: return@detectTapGestures
                            val hours = (offset.x - GraphHorizontalInset.toPx()) / GraphHourWidth.toPx()
                            val date = Date(first.date.time + (hours * 3_600_000f).toLong())
                            val index = GraphLayerSelection.nearestIndex(samples, date)
                            if (showsCard && selectedIndex != null) {
                                showsCard = false
                            } else {
                                selectedIndex = index
                                showsCard = index != null
                                index?.let { samples.getOrNull(it) }?.let { onSelectHour(it.id) }
                            }
                        }
                    }
            ) {
                val hourLabelStart = if (zoneLabel != null) scrollState.value + zoneLabelWidth + 4.dp.toPx() else 0f
                drawForecastGraph(samples, events, textMeasurer, colors, visibleLayers, selectedIndex, selectedLabel, use24Hour, timeZone, hourLabelStart)
            }
            selectedSample?.takeIf { showsCard }?.let { sample ->
                val first = samples.first()
                val cardWidth = 236.dp
                val gap = 14.dp
                val markerX = GraphHorizontalInset + GraphHourWidth * ((sample.date.time - first.date.time) / 3_600_000f)
                val visibleLeft = with(density) { scrollState.value.toDp() }
                val visibleRight = visibleLeft + with(density) { viewportWidth.toDp() }
                val proposed = if (markerX + gap + cardWidth <= visibleRight) markerX + gap else markerX - gap - cardWidth
                val cardX = proposed.coerceIn(visibleLeft + 4.dp, maxOf(visibleRight - cardWidth - 4.dp, visibleLeft + 4.dp))
                if (viewportWidth > 0 && (markerX < visibleLeft || markerX > visibleRight)) {
                    val isLeading = markerX < visibleLeft
                    val chipX = if (isLeading) visibleLeft + 4.dp else visibleRight - 4.dp - with(density) { chipWidth.toDp() }
                    GraphOffscreenChip(
                        label = "${ForecastDateFormatter.formatDayTitle(sample.date, timeZone, compact = true)} ${ForecastDateFormatter.formatHour(sample.date, timeZone, use24Hour)} ${sample.wind?.let { " · " + formatWindSpeed(it, windUnit) } ?: ""}",
                        isLeading = isLeading,
                        modifier = Modifier.offset(x = chipX, y = 44.dp).onSizeChanged { chipWidth = it.width },
                        onClick = {
                            val target = with(density) { markerX.toPx() } - viewportWidth / 3f
                            scope.launch { scrollState.animateScrollTo(target.toInt().coerceIn(0, scrollState.maxValue.coerceAtLeast(0))) }
                        }
                    )
                } else {
                    GraphValuesCard(
                        sample, timeZone, visibleLayers, colors, hasWave,
                        modifier = Modifier.offset(x = cardX, y = 44.dp).width(cardWidth),
                        onClose = { showsCard = false }
                    )
                }
            }
        }
        zoneLabel?.let {
            Text(
                text = it,
                style = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = colors.secondaryText),
                maxLines = 1,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset(y = 28.dp)
                    .background(colors.background.copy(alpha = 0.9f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 4.dp)
                    .onSizeChanged { size -> zoneLabelWidth = size.width }
                    .semantics { contentDescription = it }
            )
        }
        }
    }
}

data class ForecastGraphColors(
    val text: Color,
    val secondaryText: Color,
    val background: Color,
    val isDark: Boolean,
    val windStops: List<ForecastGraphColorStop> = ForecastGraphScale.windKnots,
    val temperatureStops: List<ForecastGraphColorStop> = ForecastGraphScale.temperatureCelsius,
    val tempUnit: TemperatureUnit = TemperatureUnit.CELSIUS,
    val windUnit: WindSpeedUnit = WindSpeedUnit.KNOTS,
    val pressureUnit: PressureUnit = PressureUnit.HECTOPASCALS,
    val precipitationUnit: PrecipitationUnit = PrecipitationUnit.MILLIMETERS,
    val waveUnit: WaveHeightUnit = WaveHeightUnit.METERS
) {
    fun celsius(value: Double): Double =
        if (tempUnit == TemperatureUnit.FAHRENHEIT) (value - 32) * 5 / 9 else value

    fun windNumber(knots: Double): String = Knots(knots).value(windUnit).roundToInt().toString()

    fun pressureNumber(hectopascals: Double): String {
        val value = AtmosphericPressure(hectopascals).value(pressureUnit)
        return if (pressureUnit == PressureUnit.INCHES_OF_MERCURY) String.format(Locale.getDefault(), "%.2f", value) else value.roundToInt().toString()
    }

    fun precipitationNumber(millimeters: Double): String =
        String.format(Locale.getDefault(), if (precipitationUnit == PrecipitationUnit.INCHES) "%.2f" else "%.1f", Precipitation(millimeters).value(precipitationUnit))

    fun waveNumber(meters: Double): String = String.format(Locale.getDefault(), "%.1f", WaveHeight(meters).value(waveUnit))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ForecastGraphLegend(
    hasWave: Boolean = false,
    colors: ForecastGraphColors? = null,
    visibleLayers: Set<GraphLayer> = GraphLayer.entries.toSet(),
    onToggle: (GraphLayer) -> Unit = {},
    onShowOnly: (GraphLayer) -> Unit = {}
) {
    val tempLabel = (colors?.tempUnit ?: TemperatureUnit.CELSIUS).label
    val windLabel = (colors?.windUnit ?: WindSpeedUnit.KNOTS).label
    val layers = GraphLayer.entries.filter { hasWave || it != GraphLayer.WAVE }
    Row(
        modifier = Modifier
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        layers.forEach { layer ->
            val brush = graphLayerBrush(layer, colors)
            val name = stringResource(layer.labelRes)
            val label = when (layer) {
                GraphLayer.WIND -> "$name ($windLabel)"
                GraphLayer.TEMPERATURE -> "$name ($tempLabel)"
                else -> name
            }
            LegendItem(label, brush, layer in visibleLayers, onClick = { onToggle(layer) }, onLongClick = { onShowOnly(layer) })
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun LegendItem(
    label: String,
    brush: Brush,
    isVisible: Boolean = true,
    onClick: () -> Unit = {},
    onLongClick: () -> Unit = {}
) {
    val state = stringResource(if (isVisible) R.string.graph_layer_shown else R.string.graph_layer_hidden)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .combinedClickable(
                onClickLabel = stringResource(R.string.graph_layer_toggle),
                onLongClickLabel = stringResource(R.string.graph_layer_show_only),
                onClick = onClick,
                onLongClick = onLongClick
            )
            .semantics { stateDescription = state; selected = isVisible }
            .alpha(if (isVisible) 1f else 0.4f)
            .padding(horizontal = 6.dp)
    ) {
        Box(modifier = Modifier.size(width = 18.dp, height = 10.dp).background(brush, RoundedCornerShape(2.dp)))
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textDecoration = if (isVisible) null else androidx.compose.ui.text.style.TextDecoration.LineThrough
        )
    }
}

private val GraphHumidityColor = Color(0xFF4CAF50)
private val GraphPressureColor = Color(0xFF2F6FE0)
private val GraphWaveColor = Color(0xFF3F51B5)

private val GraphLayerSaver = androidx.compose.runtime.saveable.Saver<Set<GraphLayer>, String>(
    save = { set -> set.joinToString(",") { it.name } },
    restore = { value -> value.split(",").mapNotNull { name -> GraphLayer.entries.firstOrNull { it.name == name } }.toSet() }
)

@Composable
private fun GraphValuesCard(
    sample: ForecastGraphPoint,
    timeZone: String?,
    visibleLayers: Set<GraphLayer>,
    colors: ForecastGraphColors,
    hasWave: Boolean,
    modifier: Modifier = Modifier,
    onClose: () -> Unit
) {
    val values = graphSampleValues(sample, colors, hasWave).filter { it.first in visibleLayers }
    androidx.compose.material3.Surface(
        modifier = modifier
            .clickable(onClick = onClose)
            .semantics(mergeDescendants = true) { liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite },
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        shadowElevation = 6.dp
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(
                ForecastDateFormatter.formatDay(sample.date, timeZone) + " · " + ForecastDateFormatter.formatHour(sample.date, timeZone, use24HourClock()),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            values.forEach { (layer, value) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(width = 14.dp, height = 8.dp).background(graphLayerBrush(layer, colors), RoundedCornerShape(2.dp)))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(layer.labelRes), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                    Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun graphLayerBrush(layer: GraphLayer, colors: ForecastGraphColors?): Brush {
    val windStops = colors?.windStops ?: ForecastGraphScale.windKnots
    val temperatureStops = colors?.temperatureStops ?: ForecastGraphScale.temperatureCelsius
    return when (layer) {
        GraphLayer.WIND -> SolidColor(MaterialTheme.colorScheme.onSurface)
        GraphLayer.GUSTS -> Brush.horizontalGradient(*ForecastGraphScale.gradientStops(windStops, 0.0, 35.0))
        GraphLayer.CLOUDS -> SolidColor(Color.Gray.copy(alpha = 0.55f))
        GraphLayer.HUMIDITY -> SolidColor(GraphHumidityColor)
        GraphLayer.PRESSURE -> SolidColor(GraphPressureColor)
        GraphLayer.TEMPERATURE -> Brush.horizontalGradient(*ForecastGraphScale.gradientStops(temperatureStops, 5.0, 30.0))
        GraphLayer.RAIN -> SolidColor(GraphPressureColor.copy(alpha = 0.6f))
        GraphLayer.WAVE -> SolidColor(GraphWaveColor)
    }
}

internal fun graphSampleValues(
    sample: ForecastGraphPoint,
    units: ForecastGraphColors,
    hasWave: Boolean = sample.wave != null
): List<Pair<GraphLayer, String>> =
    listOfNotNull(
        GraphLayer.WIND to (sample.wind?.let { "${units.windNumber(it)} ${units.windUnit.label}" } ?: ""),
        GraphLayer.GUSTS to (sample.gust?.let { "${units.windNumber(it)} ${units.windUnit.label}" } ?: ""),
        GraphLayer.TEMPERATURE to (sample.temperature?.let { "${it.roundToInt()}${units.tempUnit.label}" } ?: ""),
        GraphLayer.CLOUDS to (sample.cloudCover?.let { "${it.roundToInt()}%" } ?: ""),
        GraphLayer.HUMIDITY to (sample.humidity?.let { "${it.roundToInt()}%" } ?: ""),
        GraphLayer.PRESSURE to (sample.pressure?.takeIf { it > 0 }?.let { "${units.pressureNumber(it)} ${units.pressureUnit.label}" } ?: ""),
        GraphLayer.RAIN to (sample.precipitation?.let { "${units.precipitationNumber(it)} ${units.precipitationUnit.label}" } ?: ""),
        if (hasWave) GraphLayer.WAVE to (sample.wave?.let { "${units.waveNumber(it)} ${units.waveUnit.label}" } ?: "") else null
    )

internal fun graphSeriesSummary(
    context: android.content.Context,
    samples: List<ForecastGraphPoint>,
    visible: Set<GraphLayer>,
    units: ForecastGraphColors
): String {
    if (samples.isEmpty()) return ""
    fun line(layer: GraphLayer, values: List<Double>, format: (Double) -> String): String? {
        if (layer !in visible || values.isEmpty()) return null
        return context.getString(R.string.graph_series_summary, context.getString(layer.labelRes), format(values.min()), format(values.max()))
    }
    return listOfNotNull(
        line(GraphLayer.WIND, samples.mapNotNull { it.wind }) { "${units.windNumber(it)} ${units.windUnit.label}" },
        line(GraphLayer.GUSTS, samples.mapNotNull { it.gust }) { "${units.windNumber(it)} ${units.windUnit.label}" },
        line(GraphLayer.TEMPERATURE, samples.mapNotNull { it.temperature }) { "${it.roundToInt()}${units.tempUnit.label}" },
        line(GraphLayer.CLOUDS, samples.mapNotNull { it.cloudCover }) { "${it.roundToInt()}%" },
        line(GraphLayer.HUMIDITY, samples.mapNotNull { it.humidity }) { "${it.roundToInt()}%" },
        line(GraphLayer.PRESSURE, samples.mapNotNull { it.pressure }.filter { it > 0 }) { "${units.pressureNumber(it)} ${units.pressureUnit.label}" },
        line(GraphLayer.RAIN, samples.mapNotNull { it.precipitation }) { "${units.precipitationNumber(it)} ${units.precipitationUnit.label}" },
        line(GraphLayer.WAVE, samples.mapNotNull { it.wave }) { "${units.waveNumber(it)} ${units.waveUnit.label}" }
    ).joinToString(". ")
}

private fun DrawScope.drawForecastGraph(
    samples: List<ForecastGraphPoint>,
    events: List<ForecastGraphPoint>,
    textMeasurer: TextMeasurer,
    colors: ForecastGraphColors,
    visible: Set<GraphLayer> = GraphLayer.entries.toSet(),
    selectedIndex: Int? = null,
    selectedLabel: String? = null,
    use24Hour: Boolean = true,
    timeZone: String? = null,
    hourLabelStart: Float = 0f
) {
    if (samples.isEmpty()) return
    val zone = if (timeZone != null) TimeZone.getTimeZone(timeZone) else TimeZone.getDefault()
    val inset = GraphHorizontalInset.toPx()
    val hourWidth = GraphHourWidth.toPx()
    val start = samples.first().date.time
    val end = samples.last().date.time
    fun x(date: Date): Float = inset + ((date.time - start) / 3_600_000f) * hourWidth
    fun xAt(millis: Long): Float = inset + ((millis - start) / 3_600_000f) * hourWidth
    val xs = samples.map { x(it.date) }
    val hasWave = samples.any { it.wave != null }

    val axisHeight = 36.dp.toPx()
    val waveHeight = if (hasWave) 90.dp.toPx() else 0f
    val available = (size.height - axisHeight - waveHeight - (if (hasWave) 24.dp.toPx() else 0f) - 8.dp.toPx()).coerceAtLeast(180.dp.toPx())
    val gap = 26.dp.toPx()
    val windHeight = (available - gap) * 0.5f
    val windTop = axisHeight + 6.dp.toPx()
    val windBottom = windTop + windHeight
    val weatherTop = windBottom + gap
    val weatherBottom = weatherTop + (available - gap - windHeight)
    val waveTop = weatherBottom + 24.dp.toPx()
    val bottom = if (hasWave) waveTop + waveHeight else weatherBottom

    val steps = samples.zipWithNext { a, b -> (b.date.time - a.date.time) / 3_600_000.0 }.sorted()
    val typicalStep = if (steps.isEmpty()) 1.0 else steps[steps.size / 2].coerceAtLeast(0.25)
    val labelStride = (3 / typicalStep).roundToInt().coerceAtLeast(1)
    val calendar = Calendar.getInstance(zone)
    fun hourOf(date: Date): Int { calendar.time = date; return calendar.get(Calendar.HOUR_OF_DAY) }
    val anchor = samples.indexOfFirst { hourOf(it.date) % 3 == 0 }.coerceAtLeast(0)
    fun labelIndices(offset: Int = 0, every: Int = 1): List<Int> {
        val stride = labelStride * every
        return samples.indices.filter { index ->
            val distance = index - anchor - offset * labelStride
            distance >= 0 && distance % stride == 0
        }
    }

    fun drawCentered(text: String, center: Offset, style: TextStyle) {
        val layout = textMeasurer.measure(text, style)
        drawText(layout, topLeft = Offset(center.x - layout.size.width / 2f, center.y - layout.size.height / 2f))
    }

    fun smoothPath(values: List<Double>, y: (Double) -> Float, path: Path = Path(), continuing: Boolean = false, xsIn: List<Float> = xs): Path {
        if (values.isEmpty()) return path
        fun point(i: Int) = Offset(xsIn[i], y(values[i]))
        if (continuing) path.lineTo(point(0).x, point(0).y) else path.moveTo(point(0).x, point(0).y)
        for (i in 0 until values.size - 1) {
            val p0 = point(maxOf(i - 1, 0))
            val p1 = point(i)
            val p2 = point(i + 1)
            val p3 = point(minOf(i + 2, values.size - 1))
            path.cubicTo(
                p1.x + (p2.x - p0.x) / 6, p1.y + (p2.y - p0.y) / 6,
                p2.x - (p3.x - p1.x) / 6, p2.y - (p3.y - p1.y) / 6,
                p2.x, p2.y
            )
        }
        return path
    }

    fun segments(values: List<Double?>, y: (Double) -> Float): List<Path> =
        graphRuns(values).map { run -> smoothPath(run.map { values[it]!! }, y, xsIn = run.map { xs[it] }) }

    val nightShade = colors.secondaryText.copy(alpha = 0.09f)
    var nightStart: Long? = null
    var nightEnd: Long? = null
    fun flushNight() {
        val s = nightStart ?: return
        val e = nightEnd ?: return
        val minX = xAt(s - 1_800_000).coerceAtLeast(inset)
        val maxX = xAt(e + 1_800_000).coerceAtMost(xAt(end))
        drawRect(nightShade, topLeft = Offset(minX, 0f), size = Size((maxX - minX).coerceAtLeast(0f), bottom))
        nightStart = null
        nightEnd = null
    }
    samples.forEach { sample ->
        if (!sample.isNight) return@forEach
        val last = nightEnd
        if (last != null && sample.date.time - last <= 3 * 3_600_000L) {
            nightEnd = sample.date.time
        } else {
            flushNight()
            nightStart = sample.date.time
            nightEnd = sample.date.time
        }
    }
    flushNight()

    val dayFormat = SimpleDateFormat("EEE d/M", Locale.getDefault()).apply { this.timeZone = zone }
    val dayCalendar = Calendar.getInstance(zone).apply {
        timeInMillis = start
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }
    while (dayCalendar.timeInMillis <= end) {
        val dayX = xAt(dayCalendar.timeInMillis)
        if (dayCalendar.timeInMillis > start) {
            drawLine(
                color = colors.secondaryText.copy(alpha = 0.45f),
                start = Offset(dayX, 0f),
                end = Offset(dayX, bottom),
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
            )
        }
        val labelX = maxOf(dayX, inset) + 4.dp.toPx()
        if (labelX < xAt(end) - 30.dp.toPx()) {
            drawText(
                textMeasurer.measure(dayFormat.format(dayCalendar.time), TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.text)),
                topLeft = Offset(labelX, 1.dp.toPx())
            )
        }
        dayCalendar.add(Calendar.DAY_OF_MONTH, 1)
    }
    val hourCalendar = Calendar.getInstance(zone).apply {
        timeInMillis = start
        set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }
    while (hourCalendar.timeInMillis <= end) {
        val hour = hourCalendar.get(Calendar.HOUR_OF_DAY)
        if (hourCalendar.timeInMillis >= start && hour % 3 == 0) {
            val hourStyle = TextStyle(fontSize = 10.sp, color = colors.secondaryText)
            val hourText = ClockFormat.formatHour(hourCalendar.time, hourCalendar.timeZone, use24Hour)
            val hourX = xAt(hourCalendar.timeInMillis)
            if (hourX - textMeasurer.measure(hourText, hourStyle).size.width / 2f >= hourLabelStart) {
                drawCentered(hourText, Offset(hourX, 27.dp.toPx()), hourStyle)
            }
        }
        hourCalendar.add(Calendar.HOUR_OF_DAY, 1)
    }

    events.forEach { event ->
        val eventX = x(event.date)
        if (eventX < inset || eventX > xAt(end)) return@forEach
        val isMoon = event.id.startsWith("moon:")
        val symbol = when {
            event.id.contains("sunrise") -> "☀︎↑"
            event.id.contains("sunset") -> "☀︎↓"
            isMoon && event.id.contains("rise") -> "☾↑"
            isMoon -> "☾↓"
            else -> return@forEach
        }
        drawCentered(symbol, Offset(eventX, windTop + 6.dp.toPx()), TextStyle(fontSize = 10.sp, color = if (isMoon) Color(0xFF5C6BC0) else Color(0xFFFF9800)))
    }

    val maxGust = ((samples.mapNotNull { it.gust }.maxOrNull() ?: 1.0) * 1.18).coerceAtLeast(10.0)
    val plotTop = windTop + 18.dp.toPx()
    val windY: (Double) -> Float = { windBottom - (it.coerceAtLeast(0.0) / maxGust).toFloat() * (windBottom - plotTop) }
    val gusts = samples.map { it.gust }
    if (GraphLayer.GUSTS in visible) graphRuns(gusts).forEach { run ->
        val gustArea = smoothPath(run.map { gusts[it]!! }, windY, xsIn = run.map { xs[it] })
        gustArea.lineTo(xs[run.last], windBottom)
        gustArea.lineTo(xs[run.first], windBottom)
        gustArea.close()
        drawPath(
            gustArea,
            brush = Brush.verticalGradient(
                *ForecastGraphScale.gradientStops(colors.windStops, 0.0, maxGust, if (colors.isDark) 0.72f else 0.85f, dimsBrightColors = colors.isDark),
                startY = windBottom,
                endY = plotTop
            )
        )
    }
    drawLine(colors.secondaryText.copy(alpha = 0.35f), Offset(xs.first(), windBottom), Offset(xs.last(), windBottom), 1.dp.toPx())
    if (GraphLayer.WIND in visible) segments(samples.map { it.wind }, windY).forEach { drawPath(it, colors.text, style = Stroke(width = 2.dp.toPx())) }

    val halo = Shadow(color = if (colors.isDark) Color.Black.copy(alpha = 0.9f) else Color.White, blurRadius = 4f)
    labelIndices().forEach { index ->
        val sample = samples[index]
        val gust = sample.gust
        val wind = sample.wind
        val gustY = gust?.let(windY)
        val windPointY = wind?.let(windY)
        if (GraphLayer.GUSTS in visible && gust != null && gustY != null && (GraphLayer.WIND !in visible || windPointY == null || windPointY - gustY >= 14.dp.toPx())) {
            drawCentered(colors.windNumber(gust), Offset(xs[index], gustY - 8.dp.toPx()), TextStyle(fontSize = 10.sp, color = colors.secondaryText))
        }
        if (GraphLayer.WIND !in visible || wind == null || windPointY == null) return@forEach
        drawCentered(
            colors.windNumber(wind),
            Offset(xs[index], windPointY - 9.dp.toPx()),
            TextStyle(fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = colors.text, shadow = halo)
        )
        sample.direction?.let { direction ->
            val center = Offset(xs[index], minOf(windPointY + 14.dp.toPx(), windBottom + 14.dp.toPx()))
            rotate(direction.toFloat(), pivot = center) {
                drawCentered("↓", center, TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.text, shadow = halo))
            }
        }
    }

    val weatherHeight = weatherBottom - weatherTop
    val layerHeight = weatherHeight * 0.32f
    fun fraction(value: Double?) = ((value ?: 0.0).coerceIn(0.0, 100.0) / 100.0)
    val hasLayers = samples.any { it.cloudCoverLow != null || it.cloudCoverMid != null || it.cloudCoverHigh != null }
    val cloudPresence = samples.map { if (it.cloudCover != null || it.cloudCoverLow != null || it.cloudCoverMid != null || it.cloudCoverHigh != null) 0.0 else null }
    if (GraphLayer.CLOUDS in visible) graphRuns(cloudPresence).forEach { run ->
        val runSamples = run.map { samples[it] }
        val runXs = run.map { xs[it] }
        if (hasLayers) {
            val high = Path().apply { moveTo(runXs.first(), weatherTop) }
            smoothPath(runSamples.map { fraction(it.cloudCoverHigh) }, { weatherTop + it.toFloat() * layerHeight }, high, continuing = true, xsIn = runXs)
            high.lineTo(runXs.last(), weatherTop); high.close()
            drawPath(high, Color.Gray.copy(alpha = 0.22f))

            val midY = weatherTop + weatherHeight / 2
            val midValues = runSamples.map { fraction(it.cloudCoverMid) }
            val mid = smoothPath(midValues, { midY - it.toFloat() * layerHeight / 2 }, xsIn = runXs)
            smoothPath(midValues.reversed(), { midY + it.toFloat() * layerHeight / 2 }, mid, continuing = true, xsIn = runXs.reversed())
            mid.close()
            drawPath(mid, Color.Gray.copy(alpha = 0.32f))

            val low = Path().apply { moveTo(runXs.first(), weatherBottom) }
            smoothPath(runSamples.map { fraction(it.cloudCoverLow) }, { weatherBottom - it.toFloat() * layerHeight }, low, continuing = true, xsIn = runXs)
            low.lineTo(runXs.last(), weatherBottom); low.close()
            drawPath(low, Color.Gray.copy(alpha = 0.45f))
        } else {
            val total = Path().apply { moveTo(runXs.first(), weatherTop) }
            smoothPath(runSamples.map { fraction(it.cloudCover) }, { weatherTop + it.toFloat() * weatherHeight * 0.5f }, total, continuing = true, xsIn = runXs)
            total.lineTo(runXs.last(), weatherTop); total.close()
            drawPath(total, Color.Gray.copy(alpha = 0.35f))
        }
    }

    val rainColor = Color(0xFF2F6FE0)
    val barWidth = (hourWidth * typicalStep.toFloat() - 3.dp.toPx()).coerceAtLeast(3.dp.toPx())
    val labelSet = labelIndices().toSet()
    samples.forEachIndexed { index, sample ->
        val precipitation = sample.precipitation ?: return@forEachIndexed
        if (GraphLayer.RAIN !in visible || precipitation <= 0.05) return@forEachIndexed
        val barHeight = (precipitation.toFloat() * 14.dp.toPx()).coerceAtMost(weatherHeight * 0.4f)
        drawRect(rainColor.copy(alpha = 0.55f), topLeft = Offset(xs[index] - barWidth / 2, weatherBottom - barHeight), size = Size(barWidth, barHeight))
        if (precipitation >= 1 && index in labelSet) {
            drawCentered(colors.precipitationNumber(precipitation), Offset(xs[index], weatherBottom - barHeight - 7.dp.toPx()), TextStyle(fontSize = 9.sp, color = rainColor))
        }
    }

    val innerTop = weatherTop + 14.dp.toPx()
    val innerBottom = weatherBottom - 14.dp.toPx()
    val innerHeight = innerBottom - innerTop
    val humidityColor = Color(0xFF4CAF50)
    val humidityY: (Double) -> Float = { innerBottom - (it.coerceIn(0.0, 100.0) / 100.0).toFloat() * innerHeight }
    if (GraphLayer.HUMIDITY in visible) segments(samples.map { it.humidity }, humidityY).forEach { drawPath(it, humidityColor, style = Stroke(width = 1.5.dp.toPx())) }
    if (GraphLayer.HUMIDITY in visible) labelIndices(every = 2).forEach { index ->
        val humidity = samples[index].humidity ?: return@forEach
        drawCentered(humidity.roundToInt().toString(), Offset(xs[index], humidityY(humidity) + 9.dp.toPx()), TextStyle(fontSize = 9.sp, color = humidityColor))
    }

    val pressureValues = samples.map { sample -> sample.pressure?.takeIf { it > 0 } }
    val pressures = pressureValues.filterNotNull()
    if (pressures.isNotEmpty() && GraphLayer.PRESSURE in visible) {
        val center = (pressures.min() + pressures.max()) / 2
        val halfSpan = ((pressures.max() - pressures.min()) / 2 + 2).coerceAtLeast(6.0)
        val pressureY: (Double) -> Float = { innerBottom - ((it - (center - halfSpan)) / (halfSpan * 2)).toFloat() * innerHeight }
        val pressureColor = Color(0xFF2F6FE0)
        segments(pressureValues, pressureY).forEach { drawPath(it, pressureColor, style = Stroke(width = 1.5.dp.toPx())) }
        labelIndices(offset = 1, every = 2).forEach { index ->
            val pressure = pressureValues[index] ?: return@forEach
            drawCentered(colors.pressureNumber(pressure), Offset(xs[index], pressureY(pressure) - 8.dp.toPx()), TextStyle(fontSize = 9.sp, color = pressureColor))
        }
    }

    val temperatureValues = samples.map { it.temperature }
    val temperatures = temperatureValues.filterNotNull()
    if (temperatures.isNotEmpty() && GraphLayer.TEMPERATURE in visible) {
        val center = (temperatures.min() + temperatures.max()) / 2
        val halfSpan = ((temperatures.max() - temperatures.min()) / 2 + 1.5).coerceAtLeast(4.0)
        val bandTop = innerTop + 10.dp.toPx()
        val bandBottom = innerBottom - 10.dp.toPx()
        val temperatureY: (Double) -> Float = { bandBottom - ((it - (center - halfSpan)) / (halfSpan * 2)).toFloat() * (bandBottom - bandTop) }
        segments(temperatureValues, temperatureY).forEach { drawPath(it, colors.text.copy(alpha = 0.7f), style = Stroke(width = 1.dp.toPx())) }
        labelIndices().forEach { index ->
            val value = temperatureValues[index] ?: return@forEach
            val point = Offset(xs[index], temperatureY(value))
            drawCircle(ForecastGraphScale.color(colors.celsius(value), colors.temperatureStops), radius = 10.dp.toPx(), center = point)
            drawCircle(Color.Black.copy(alpha = 0.55f), radius = 10.dp.toPx(), center = point, style = Stroke(width = 0.75.dp.toPx()))
            drawCentered(value.roundToInt().toString(), point, TextStyle(fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color.Black))
        }
    }

    if (hasWave && GraphLayer.WAVE in visible) {
        val waveColor = Color(0xFF3F51B5)
        val maxWave = (samples.mapNotNull { it.wave }.maxOrNull() ?: 1.0).coerceAtLeast(1.0)
        val waveBottom = waveTop + waveHeight
        val waveY: (Double) -> Float = { waveBottom - (it / maxWave).toFloat() * (waveHeight - 14.dp.toPx()) }
        val waveValues = samples.map { it.wave }
        graphRuns(waveValues).forEach { run ->
            val area = smoothPath(run.map { waveValues[it]!! }, waveY, xsIn = run.map { xs[it] })
            area.lineTo(xs[run.last], waveBottom); area.lineTo(xs[run.first], waveBottom); area.close()
            drawPath(area, waveColor.copy(alpha = 0.25f))
        }
        segments(waveValues, waveY).forEach { drawPath(it, waveColor, style = Stroke(width = 1.5.dp.toPx())) }
        labelIndices().filter { samples[it].wave != null }.forEach { index ->
            drawCentered(colors.waveNumber(samples[index].wave ?: 0.0), Offset(xs[index], waveY(samples[index].wave ?: 0.0) - 9.dp.toPx()), TextStyle(fontSize = 9.sp, color = colors.text))
        }
    }

    selectedIndex?.let { samples.getOrNull(it) }?.let {
        val markerX = xs[selectedIndex]
        val accent = Color(0xFF2F6FE0)
        drawLine(
            accent, Offset(markerX, axisHeight - 2.dp.toPx()), Offset(markerX, bottom), 1.5.dp.toPx(),
            pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))
        )
        selectedLabel?.let { label ->
            val layout = textMeasurer.measure(label, androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 11.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold))
            val pillWidth = layout.size.width + 16.dp.toPx()
            val pillHeight = layout.size.height + 6.dp.toPx()
            val centerY = 27.dp.toPx()
            drawRoundRect(
                accent,
                topLeft = Offset(markerX - pillWidth / 2, centerY - pillHeight / 2),
                size = androidx.compose.ui.geometry.Size(pillWidth, pillHeight),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(pillHeight / 2)
            )
            drawText(layout, topLeft = Offset(markerX - layout.size.width / 2, centerY - layout.size.height / 2))
        }
    }
}

internal fun graphRuns(values: List<Double?>): List<IntRange> {
    val runs = mutableListOf<IntRange>()
    var start = -1
    values.forEachIndexed { index, value ->
        if (value != null) {
            if (start < 0) start = index
        } else if (start >= 0) {
            runs.add(start until index)
            start = -1
        }
    }
    if (start >= 0) runs.add(start until values.size)
    return runs
}

@Composable
private fun GraphOffscreenChip(label: String, isLeading: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.primary,
        tonalElevation = 3.dp,
        shadowElevation = 2.dp,
        modifier = modifier
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
            if (isLeading) Icon(Icons.Outlined.ChevronLeft, contentDescription = null, modifier = Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
            if (!isLeading) Icon(Icons.Outlined.ChevronRight, contentDescription = null, modifier = Modifier.size(16.dp))
        }
    }
}

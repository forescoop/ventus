package org.forescoop.ventus.ui.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.forescoop.ventus.ui.forecast.ForecastGraphScale

private val shaftWidths = listOf(0.10f, 0.20f, 0.32f, 0.44f)
private val headWidths = listOf(0.46f, 0.58f, 0.72f, 0.86f)

@Composable
fun WindStrengthArrow(direction: Double, knots: Double?, modifier: Modifier = Modifier, size: Dp = 24.dp) {
    val outline = LocalContentColor.current.copy(alpha = 0.7f)
    val fill = knots?.let { ForecastGraphScale.color(it, ForecastGraphScale.windKnots) }
    val strength = WindStrength.of(knots ?: 0.0).ordinal
    Canvas(modifier.size(size).rotate((direction + 180).toFloat())) {
        val side = this.size.minDimension
        val shaft = side * shaftWidths[strength] / 2
        val head = side * headWidths[strength] / 2
        val neck = center.y - side * 0.04f
        val bottom = center.y + side * 0.46f
        val arrow = Path().apply {
            moveTo(center.x, center.y - side * 0.46f)
            lineTo(center.x + head, neck)
            lineTo(center.x + shaft, neck)
            lineTo(center.x + shaft, bottom)
            lineTo(center.x - shaft, bottom)
            lineTo(center.x - shaft, neck)
            lineTo(center.x - head, neck)
            close()
        }
        if (fill != null) drawPath(arrow, fill)
        drawPath(arrow, outline, style = Stroke(width = maxOf(0.75.dp.toPx(), side / 24), join = StrokeJoin.Round))
    }
}

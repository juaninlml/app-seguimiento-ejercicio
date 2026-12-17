package com.saltacuerda.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

data class DayValue(val label: String, val value: Float, val isToday: Boolean)

/**
 * Barras verticales por día con un punto a la altura del valor:
 * verde si se cumplió la meta, amarillo si se avanzó, gris si no hubo actividad.
 */
@Composable
fun WeeklyDots(days: List<DayValue>, goal: Float, modifier: Modifier = Modifier, trackHeight: Dp = 96.dp) {
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    val max = maxOf(goal * 1.2f, days.maxOfOrNull { it.value } ?: 0f, 1f)
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        days.forEach { d ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Canvas(
                    Modifier
                        .width(16.dp)
                        .height(trackHeight),
                ) {
                    val w = size.width
                    drawRoundRect(track, cornerRadius = CornerRadius(w / 2, w / 2))
                    if (d.value > 0f) {
                        val color = if (d.value >= goal) Accent.Jump else Accent.Yellow
                        val y = size.height - w / 2 - (size.height - w) * (d.value / max).coerceIn(0f, 1f)
                        drawCircle(color, radius = w * 0.62f, center = Offset(w / 2, y))
                    }
                }
                Text(
                    d.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (d.isToday) Accent.Heart else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (d.isToday) FontWeight.Bold else FontWeight.Normal,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    }
}

data class Ring(val progress: Float, val color: Color)

/** Anillos concéntricos de progreso (de afuera hacia adentro). */
@Composable
fun ActivityRings(rings: List<Ring>, modifier: Modifier = Modifier, stroke: Dp = 12.dp, gap: Dp = 4.dp) {
    Canvas(modifier) {
        val s = stroke.toPx()
        val g = gap.toPx()
        rings.forEachIndexed { i, ring ->
            val inset = s / 2 + i * (s + g)
            val d = min(size.width, size.height) - inset * 2
            if (d <= 0) return@forEachIndexed
            val topLeft = Offset((size.width - d) / 2, (size.height - d) / 2)
            val arc = Size(d, d)
            val style = Stroke(width = s, cap = StrokeCap.Round)
            drawArc(ring.color.copy(alpha = 0.18f), 0f, 360f, false, topLeft, arc, style = style)
            val sweep = 360f * ring.progress.coerceIn(0f, 1f)
            if (sweep > 0f) drawArc(ring.color, -90f, sweep, false, topLeft, arc, style = style)
        }
    }
}

/** Medidor de 240° con un punto al final, número al centro y una etiqueta de color. */
@Composable
fun Gauge(
    progressIn: Float,
    value: String,
    label: String,
    colorIn: Color,
    modifier: Modifier = Modifier,
    stroke: Dp = 10.dp,
) {
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    // Cambios de zona con transición suave de color y posición.
    val animColor by animateColorAsState(colorIn, tween(700), label = "colorMedidor")
    val animProgress by animateFloatAsState(progressIn, tween(700), label = "progresoMedidor")
    val color = animColor
    val progress = animProgress
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val s = stroke.toPx()
            val d = min(size.width, size.height) - s * 2
            val topLeft = Offset((size.width - d) / 2, (size.height - d) / 2)
            val arc = Size(d, d)
            val start = 150f
            val total = 240f
            val style = Stroke(width = s, cap = StrokeCap.Round)
            drawArc(track, start, total, false, topLeft, arc, style = style)
            val p = progress.coerceIn(0f, 1f)
            if (p > 0f) {
                drawArc(color.copy(alpha = 0.55f), start, total * p, false, topLeft, arc, style = style)
                val angle = Math.toRadians((start + total * p).toDouble())
                val r = d / 2
                val c = Offset(size.width / 2, size.height / 2)
                drawCircle(color, radius = s * 0.95f, center = Offset(c.x + r * cos(angle).toFloat(), c.y + r * sin(angle).toFloat()))
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = color)
        }
    }
}

/** Barra horizontal de progreso redondeada. */
@Composable
fun ProgressBar(progress: Float, color: Color, modifier: Modifier = Modifier) {
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    Canvas(modifier.height(10.dp)) {
        val r = CornerRadius(size.height / 2, size.height / 2)
        drawRoundRect(track, cornerRadius = r)
        val p = progress.coerceIn(0f, 1f)
        if (p > 0f) drawRoundRect(color, size = Size(size.width * p, size.height), cornerRadius = r)
    }
}

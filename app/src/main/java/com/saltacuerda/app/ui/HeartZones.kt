package com.saltacuerda.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/** Zona de ritmo cardiaco (porcentaje de la FC máxima). */
data class Zone(
    val number: Int,
    val label: String,
    val color: Color,
    val fromPct: Float,
    val toPct: Float,
) {
    fun range(maxHr: Int): String {
        val lo = (fromPct * maxHr).roundToInt()
        val hi = (toPct * maxHr).roundToInt()
        return if (number == 5) "$lo+ lpm" else "$lo–$hi lpm"
    }
}

/** Las 5 zonas clásicas (50–100 % de la FC máxima), con los colores de la app. */
fun heartZones(): List<Zone> = listOf(
    Zone(1, "Calentamiento", Accent.Rest, 0.50f, 0.60f),
    Zone(2, "Quema de grasa", Accent.Steps, 0.60f, 0.70f),
    Zone(3, "Aeróbico", Accent.Jump, 0.70f, 0.80f),
    Zone(4, "Anaeróbico", Accent.Calories, 0.80f, 0.90f),
    Zone(5, "Máximo", Accent.Heart, 0.90f, 1.00f),
)

/** Zona para un pulso; por debajo del 50 % se considera reposo (zona 0). */
fun heartZone(hr: Int, maxHr: Int): Zone {
    val pct = hr.toFloat() / maxHr
    return heartZones().lastOrNull { pct >= it.fromPct } ?: Zone(0, "Reposo", Accent.Muted, 0f, 0.50f)
}

/**
 * Tarjeta de pulso del entrenamiento: corazón que late a tu ritmo, color de la zona con transición
 * animada y barra de 5 zonas con un marcador que se desliza.
 */
@Composable
fun HeartZoneCard(heartRate: Int?, maxHr: Int, watchOnline: Boolean, modifier: Modifier = Modifier) {
    val zone = heartRate?.let { heartZone(it, maxHr) }
    val target = zone?.color ?: Accent.Muted
    val color by animateColorAsState(target, tween(700), label = "colorZona")
    // Posición del marcador entre el 50 % y el 100 % de la FC máxima.
    val fraction = heartRate?.let { ((it.toFloat() / maxHr - 0.5f) / 0.5f).coerceIn(0f, 1f) } ?: 0f
    val marker by animateFloatAsState(fraction, tween(700, easing = FastOutSlowInEasing), label = "marcador")

    // Latido: dura lo que un latido real (60 000 / lpm ms).
    val beatMs = heartRate?.takeIf { it in 30..230 }?.let { 60_000 / it } ?: 1_000
    val beat = rememberInfiniteTransition(label = "latido")
    val pulse by beat.animateFloat(
        initialValue = 1f,
        targetValue = if (heartRate != null) 1.18f else 1f,
        animationSpec = infiniteRepeatable(tween(beatMs / 2, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "escala",
    )

    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Backdrop.Card)
            .background(Brush.horizontalGradient(listOf(color.copy(alpha = 0.28f), color.copy(alpha = 0.05f))))
            .border(1.dp, color.copy(alpha = 0.35f), shape)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(52.dp), contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Rounded.Favorite,
                    contentDescription = null,
                    tint = Accent.Heart,
                    modifier = Modifier
                        .size(34.dp)
                        .scale(pulse),
                )
            }
            Spacer(Modifier.width(10.dp))
            Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.weight(1f)) {
                Text(
                    heartRate?.toString() ?: "--",
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    " lpm",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    when {
                        zone == null -> if (watchOnline) "Midiendo…" else "Sin reloj"
                        zone.number == 0 -> "Reposo"
                        else -> "Zona ${zone.number}"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = color,
                )
                Text(
                    zone?.takeIf { it.number > 0 }?.let { "${it.label} · ${it.range(maxHr)}" }
                        ?: if (zone == null && !watchOnline) "Conecta tu Galaxy Watch" else "Menos de ${(maxHr * 0.5f).roundToInt()} lpm",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        ZoneBar(current = zone?.number ?: 0, marker = marker, showMarker = heartRate != null)
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            heartZones().forEach {
                Text(
                    "${it.number}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (it.number == zone?.number) it.color else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (it.number == zone?.number) FontWeight.Bold else FontWeight.Normal,
                    modifier = Modifier.weight(1f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
        }
    }
}

/** Barra de 5 segmentos; el segmento actual se ilumina y un marcador muestra el pulso exacto. */
@Composable
private fun ZoneBar(current: Int, marker: Float, showMarker: Boolean) {
    val zones = heartZones()
    // Cada segmento anima su opacidad al entrar o salir de la zona.
    val alphas = zones.map { z ->
        animateFloatAsState(if (z.number == current) 1f else 0.28f, tween(500), label = "zona${z.number}").value
    }
    val markerColor = MaterialTheme.colorScheme.onSurface
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(16.dp),
    ) {
        val gap = 4.dp.toPx()
        val barH = 8.dp.toPx()
        val top = (size.height - barH) / 2
        val segW = (size.width - gap * (zones.size - 1)) / zones.size
        zones.forEachIndexed { i, z ->
            drawRoundRect(
                color = z.color.copy(alpha = alphas[i]),
                topLeft = Offset(i * (segW + gap), top),
                size = Size(segW, barH),
                cornerRadius = CornerRadius(barH / 2, barH / 2),
            )
        }
        if (showMarker) {
            val x = (marker * size.width).coerceIn(barH / 2, size.width - barH / 2)
            drawCircle(markerColor, radius = size.height / 2, center = Offset(x, size.height / 2))
            drawCircle(zones.getOrNull(current - 1)?.color ?: Accent.Muted, radius = size.height / 2 - 3.dp.toPx(), center = Offset(x, size.height / 2))
        }
    }
}

package com.saltacuerda.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SportsGymnastics
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.saltacuerda.app.data.SessionRecord
import com.saltacuerda.app.domain.Calories
import com.saltacuerda.app.domain.UserProfile
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.roundToInt

/** Detalle de un entrenamiento guardado: métricas, gráfica de pulso, zonas y comparación. */
@Composable
fun SessionDetailScreen(
    record: SessionRecord,
    profile: UserProfile,
    allSessions: List<SessionRecord>,
    onBack: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val maxHr = Calories.maxHeartRate(profile)
    val time = Instant.ofEpochMilli(record.startedAtMs).atZone(ZoneId.systemDefault())
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val completed = record.blocksCompleted >= record.totalBlocks

    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Volver") }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { confirmDelete = true }) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Eliminar", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Column(Modifier.padding(horizontal = 8.dp)) {
            Text("Saltar la cuerda", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(
                time.format(DateTimeFormatter.ofPattern("EEEE d 'de' MMMM · HH:mm", Spanish)).replaceFirstChar { it.titlecase(Spanish) },
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip(record.intensity, Accent.Jump)
                Chip(if (completed) "Completado" else "Terminado antes", if (completed) Accent.Steps else Accent.Yellow)
            }
        }

        // Calorías.
        AppCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(Icons.Rounded.LocalFireDepartment, Accent.Calories, 52.dp)
                Column(Modifier.padding(start = 16.dp).weight(1f)) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text("${record.kcal}", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
                        Text(
                            " kcal",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 6.dp),
                        )
                    }
                    Text(caloriesMethod(record.heartRateShare), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (record.activeSec > 0) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text("%.1f".format(Spanish, record.kcal * 60.0 / record.activeSec), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Accent.Calories)
                        Text("kcal/min", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        // Tiempo y bloques.
        AppCard {
            Row(Modifier.fillMaxWidth()) {
                Metric(Icons.Rounded.SportsGymnastics, Accent.Jump, clock(record.jumpSec.toDouble()), "", "Saltando", Modifier.weight(1f))
                Metric(Icons.Rounded.Pause, Accent.Rest, clock((record.activeSec - record.jumpSec).coerceAtLeast(0).toDouble()), "", "Descanso", Modifier.weight(1f))
                Metric(Icons.Rounded.Timer, Accent.Violet, clock(record.activeSec.toDouble()), "", "Total", Modifier.weight(1f))
            }
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth()) {
                Metric(Icons.Rounded.Repeat, Accent.Jump, "${record.blocksCompleted}/${record.totalBlocks}", "", "Bloques", Modifier.weight(1f))
                val count = record.jumps ?: record.steps
                Metric(
                    Icons.AutoMirrored.Rounded.DirectionsWalk, Accent.Steps,
                    count?.toString() ?: "--", "",
                    if (record.jumps != null) "Saltos" else "Pasos",
                    Modifier.weight(1f),
                )
                val perMin = if (count != null && count > 0 && record.jumpSec > 0) (count * 60.0 / record.jumpSec).roundToInt() else null
                Metric(Icons.Rounded.Speed, Accent.Calories, perMin?.toString() ?: "--", "/min", "Ritmo", Modifier.weight(1f))
            }
        }

        // Pulso.
        SectionTitle("Ritmo cardiaco")
        AppCard {
            if (record.avgHeartRate == null) {
                Text("Sin datos de pulso", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    "Entrena con tu Galaxy Watch para ver aquí la gráfica de tu pulso y el tiempo en cada zona.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Row(Modifier.fillMaxWidth()) {
                    Metric(Icons.Rounded.Favorite, Accent.Heart, "${record.avgHeartRate}", "lpm", "Media", Modifier.weight(1f))
                    Metric(Icons.Rounded.Favorite, Accent.Heart, record.maxHeartRate?.toString() ?: "--", "lpm", "Máxima", Modifier.weight(1f))
                    val pct = record.maxHeartRate?.let { (it * 100f / maxHr).roundToInt() }
                    Metric(Icons.AutoMirrored.Rounded.TrendingUp, Accent.Heart, pct?.toString() ?: "--", "%", "De tu FC máx.", Modifier.weight(1f))
                }
                if (record.hrSamples.count { it > 0 } >= 2) {
                    Spacer(Modifier.height(20.dp))
                    HeartRateChart(record.hrSamples, maxHr, record.avgHeartRate)
                } else {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "La gráfica del pulso se guarda desde esta versión; tus próximos entrenamientos la tendrán.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (record.zoneSec.isNotEmpty()) {
            SectionTitle("Tiempo en cada zona")
            AppCard { ZoneBreakdown(record.zoneSec, maxHr) }
        }

        Comparison(record, allSessions)

        Text(
            "Las calorías son una estimación, no un dato médico.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp),
        )
        Spacer(Modifier.height(24.dp))
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("¿Eliminar este entrenamiento?") },
            text = { Text("Se quitará del historial y de tus estadísticas. No se puede deshacer.") },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDelete() }) { Text("Eliminar", color = Accent.Heart) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun Chip(text: String, color: Color) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = color,
        modifier = Modifier
            .clip(CircleShape)
            .background(color.copy(alpha = 0.15f))
            .padding(horizontal = 12.dp, vertical = 5.dp),
    )
}

private fun caloriesMethod(share: Double): String {
    val pct = (share * 100).roundToInt()
    return when {
        pct >= 90 -> "Calculadas con tu ritmo cardiaco"
        pct > 0 -> "$pct % con tu ritmo cardiaco, el resto con tu perfil"
        else -> "Calculadas con tu perfil e intensidad"
    }
}

/** Línea del pulso coloreada por zona, con bandas de zona de fondo y la media punteada. Se dibuja con animación. */
@Composable
private fun HeartRateChart(samples: List<Int>, maxHr: Int, average: Int?) {
    val valid = samples.filter { it > 0 }
    val lo = ((valid.min() - 10) / 10) * 10
    val hi = ((valid.max() + 15) / 10) * 10
    val zones = heartZones()
    val grid = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
    val progress = remember { Animatable(0f) }
    LaunchedEffect(samples) { progress.animateTo(1f, tween(1100)) }

    Row {
        Column(Modifier.height(170.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Text("$hi", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("${(hi + lo) / 2}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("$lo", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(8.dp))
        Canvas(Modifier.weight(1f).height(170.dp)) {
            fun y(hr: Int) = size.height * (1f - (hr - lo).toFloat() / (hi - lo))
            // Bandas de zona.
            zones.forEach { z ->
                val top = y((z.toPct * maxHr).roundToInt()).coerceIn(0f, size.height)
                val bottom = y((z.fromPct * maxHr).roundToInt()).coerceIn(0f, size.height)
                if (bottom > top) drawRect(z.color.copy(alpha = 0.10f), Offset(0f, top), Size(size.width, bottom - top))
            }
            for (i in 0..2) drawLine(grid, Offset(0f, size.height * i / 2), Offset(size.width, size.height * i / 2), 1f)
            average?.let {
                drawLine(
                    Color.Gray.copy(alpha = 0.7f), Offset(0f, y(it)), Offset(size.width, y(it)), 2f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
                )
            }
            val n = samples.size
            val step = size.width / (n - 1).coerceAtLeast(1)
            val shown = (n * progress.value).toInt()
            for (i in 1 until shown) {
                val a = samples[i - 1]
                val b = samples[i]
                if (a <= 0 || b <= 0) continue
                drawLine(
                    heartZone(b, maxHr).color,
                    Offset((i - 1) * step, y(a)),
                    Offset(i * step, y(b)),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
        }
    }
    val totalMin = samples.size * SessionRecord.HR_SAMPLE_SEC / 60
    Row(Modifier.fillMaxWidth().padding(start = 30.dp, top = 4.dp)) {
        Text("0 min", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.weight(1f))
        Text("${totalMin / 2} min", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.weight(1f))
        Text("$totalMin min", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (average != null) {
        Text(
            "– – media $average lpm",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 30.dp, top = 2.dp),
        )
    }
}

/** Barras por zona (de la 5 a la 1, más reposo) con su tiempo y porcentaje; crecen al abrir. */
@Composable
private fun ZoneBreakdown(zoneSec: List<Int>, maxHr: Int) {
    val total = zoneSec.sum().coerceAtLeast(1)
    val grow = remember { Animatable(0f) }
    LaunchedEffect(zoneSec) { grow.animateTo(1f, tween(900)) }
    val rows = heartZones().reversed() + Zone(0, "Reposo", Accent.Muted, 0f, 0.5f)
    val top = rows.maxBy { zoneSec.getOrElse(it.number) { 0 } }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        rows.forEach { z ->
            val sec = zoneSec.getOrElse(z.number) { 0 }
            val frac = sec.toFloat() / total
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(28.dp).clip(CircleShape).background(z.color.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(if (z.number == 0) "–" else "${z.number}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = z.color)
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Row {
                        Text(z.label, style = MaterialTheme.typography.bodyMedium, fontWeight = if (z == top) FontWeight.Bold else FontWeight.Normal)
                        Spacer(Modifier.weight(1f))
                        Text(
                            if (sec > 0) "${shortClock(sec)} · ${(frac * 100).roundToInt()} %" else "—",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    ProgressBar(frac * grow.value, z.color, Modifier.fillMaxWidth())
                }
            }
        }
    }
    Spacer(Modifier.height(12.dp))
    Text(
        "Más tiempo en ${top.label.lowercase()}" + if (top.number > 0) " (${top.range(maxHr)})." else ".",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

private fun shortClock(sec: Int) = if (sec >= 60) "${sec / 60} min ${sec % 60} s" else "$sec s"

/** Compara con el promedio de tus otros entrenamientos. */
@Composable
private fun Comparison(record: SessionRecord, all: List<SessionRecord>) {
    val others = all.filter { it.startedAtMs != record.startedAtMs }
    if (others.isEmpty()) return
    SectionTitle("Frente a tu promedio")
    AppCard {
        Text(
            "Comparado con tus otros ${others.size} entrenamientos",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))
        CompareRow("Calorías", record.kcal.toDouble(), others.map { it.kcal.toDouble() }, "kcal", Accent.Calories)
        CompareRow("Tiempo saltando", record.jumpSec / 60.0, others.map { it.jumpSec / 60.0 }, "min", Accent.Jump)
        val hrOthers = others.mapNotNull { it.avgHeartRate?.toDouble() }
        if (record.avgHeartRate != null && hrOthers.isNotEmpty()) {
            CompareRow("Pulso medio", record.avgHeartRate.toDouble(), hrOthers, "lpm", Accent.Heart)
        }
    }
}

@Composable
private fun CompareRow(label: String, value: Double, others: List<Double>, unit: String, color: Color) {
    val avg = others.average()
    val diff = if (avg > 0) (value - avg) / avg * 100 else 0.0
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(
                "Promedio: ${avg.roundToInt()} $unit",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text("${value.roundToInt()} $unit", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = color)
        Spacer(Modifier.width(10.dp))
        val up = diff >= 0
        Text(
            if (abs(diff) < 1) "=" else "${if (up) "▲" else "▼"} ${abs(diff).roundToInt()} %",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = if (abs(diff) < 1) Accent.Muted else if (up) Accent.Jump else Accent.Heart,
            modifier = Modifier
                .clip(CircleShape)
                .background((if (up) Accent.Jump else Accent.Heart).copy(alpha = 0.12f))
                .padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

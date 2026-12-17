package com.saltacuerda.app.ui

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
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.SportsGymnastics
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.saltacuerda.app.data.SessionRecord
import com.saltacuerda.app.weekly.WeekStats
import com.saltacuerda.app.weekly.change
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle

/** Resumen de una semana (lunes a domingo), con flechas para ver semanas anteriores. */
@Composable
fun WeeklySummaryScreen(sessions: List<SessionRecord>, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val today = remember { LocalDate.now() }
    val thisMonday = remember { WeekStats.mondayOf(today) }
    var mondayEpoch by rememberSaveable { mutableLongStateOf(thisMonday.toEpochDay()) }
    val monday = LocalDate.ofEpochDay(mondayEpoch)
    val week = WeekStats.of(sessions, monday)
    val prev = WeekStats.of(sessions, monday.minusWeeks(1))
    val isCurrent = monday == thisMonday
    val oldest = sessions.minOfOrNull { it.date() }?.let { WeekStats.mondayOf(it) } ?: thisMonday

    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Volver") }
        }
        Column(Modifier.padding(horizontal = 8.dp)) {
            Text("Resumen semanal", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(
                "Llega cada domingo a las 8 pm",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Selector de semana.
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            IconButton(onClick = { mondayEpoch -= 7 }, enabled = monday > oldest) {
                Icon(Icons.Rounded.ChevronLeft, contentDescription = "Semana anterior")
            }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    if (isCurrent) "Esta semana" else if (monday == thisMonday.minusWeeks(1)) "Semana pasada" else "Semana",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(weekRange(monday), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = { mondayEpoch += 7 }, enabled = !isCurrent) {
                Icon(Icons.Rounded.ChevronRight, contentDescription = "Semana siguiente")
            }
        }

        // Tarjeta principal.
        Box(
            Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.large)
                .background(Brush.linearGradient(listOf(Color(0xFFFF8A3D), Color(0xFFE5486B))))
                .padding(20.dp),
        ) {
            Column {
                Text("Calorías de la semana", style = MaterialTheme.typography.titleSmall, color = Color.White.copy(alpha = 0.9f))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("${week.kcal}", style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold, color = Color.White)
                    Text(" kcal", style = MaterialTheme.typography.titleMedium, color = Color.White.copy(alpha = 0.9f), modifier = Modifier.padding(bottom = 10.dp))
                }
                val diff = change(week.kcal, prev.kcal)
                Text(
                    when {
                        diff == null && week.kcal > 0 -> "¡Mejor que la semana anterior, que estuvo en cero!"
                        diff == null -> "Sin actividad registrada"
                        diff >= 0 -> "▲ $diff % frente a la semana anterior (${prev.kcal} kcal)"
                        else -> "▼ ${-diff} % frente a la semana anterior (${prev.kcal} kcal)"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White,
                )
                Spacer(Modifier.height(14.dp))
                Text(verdict(week), style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.9f))
            }
        }

        AppCard {
            Row(Modifier.fillMaxWidth()) {
                Metric(Icons.Rounded.SportsGymnastics, Accent.Jump, "${week.sessions}", "", "Entrenamientos", Modifier.weight(1f))
                Metric(Icons.Rounded.Timer, Accent.Steps, "${week.minutes}", "min", "Saltando", Modifier.weight(1f))
                Metric(Icons.Rounded.CalendarMonth, Accent.Violet, "${week.activeDays}/7", "", "Días activos", Modifier.weight(1f))
            }
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth()) {
                Metric(Icons.AutoMirrored.Rounded.DirectionsWalk, Accent.Steps, if (week.jumps > 0) "${week.jumps}" else "--", "", "Saltos", Modifier.weight(1f))
                Metric(Icons.Rounded.Favorite, Accent.Heart, week.avgHeartRate?.toString() ?: "--", "lpm", "Pulso medio", Modifier.weight(1f))
                Metric(Icons.Rounded.LocalFireDepartment, Accent.Calories, if (week.activeDays > 0) "${week.kcal / week.activeDays}" else "--", "kcal", "Por día activo", Modifier.weight(1f))
            }
        }

        SectionTitle("Día por día")
        AppCard {
            val labels = listOf("L", "M", "M", "J", "V", "S", "D")
            val days = week.kcalPerDay.mapIndexed { i, kcal ->
                DayValue(labels[i], kcal.toFloat(), isCurrent && monday.plusDays(i.toLong()) == today)
            }
            WeeklyDots(days, goal = Goals.KCAL.toFloat(), modifier = Modifier.align(Alignment.CenterHorizontally))
            Spacer(Modifier.height(12.dp))
            week.bestDay?.let {
                Text(
                    "Tu mejor día: ${it.getDisplayName(TextStyle.FULL, Spanish)} con ${week.kcalPerDay[it.value - 1]} kcal",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                "Meta diaria: ${Goals.KCAL} kcal · la cumpliste ${week.kcalPerDay.count { it >= Goals.KCAL }} de 7 días",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        SectionTitle("Frente a la semana anterior")
        AppCard {
            WeekCompare("Calorías", week.kcal, prev.kcal, "kcal")
            WeekCompare("Minutos saltando", week.minutes, prev.minutes, "min")
            WeekCompare("Entrenamientos", week.sessions, prev.sessions, "")
            WeekCompare("Días activos", week.activeDays, prev.activeDays, "")
        }

        if (isCurrent) {
            AppCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Mascot(MascotStage.forStreak(sessions.streak(today)), worried = false, modifier = Modifier.size(84.dp))
                    Spacer(Modifier.width(12.dp))
                    Column {
                        val streak = sessions.streak(today)
                        Text("Racha actual: $streak ${if (streak == 1) "día" else "días"}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            MascotStage.forStreak(sessions.streak(today)).next?.let { "Kon evoluciona a «${it.title}» a los ${it.minDays} días" }
                                ?: "Kon ya es legendario. ¡Mantén la racha!",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

private fun weekRange(monday: LocalDate): String {
    val sunday = monday.plusDays(6)
    val f = DateTimeFormatter.ofPattern("d 'de' MMMM", Spanish)
    return if (monday.month == sunday.month) "${monday.dayOfMonth} al ${sunday.format(f)}" else "${monday.format(f)} al ${sunday.format(f)}"
}

private fun verdict(w: WeekStats): String = when {
    w.sessions == 0 -> "Una semana de descanso. Empieza la próxima con un entrenamiento corto."
    w.activeDays >= 5 -> "¡Semana increíble! Entrenaste ${w.activeDays} de 7 días."
    w.activeDays >= 3 -> "Buena constancia: ${w.activeDays} días activos. Intenta sumar uno más."
    else -> "Buen comienzo. Con 3 días a la semana notarás el progreso."
}

@Composable
private fun WeekCompare(label: String, now: Int, before: Int, unit: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(
            "$before → ",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text("$now${if (unit.isNotEmpty()) " $unit" else ""}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(8.dp))
        val color = when {
            now > before -> Accent.Jump
            now < before -> Accent.Heart
            else -> Accent.Muted
        }
        Text(
            when {
                now > before -> "▲"
                now < before -> "▼"
                else -> "="
            },
            color = color,
            fontWeight = FontWeight.Bold,
        )
    }
}

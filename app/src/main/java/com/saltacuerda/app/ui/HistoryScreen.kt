package com.saltacuerda.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.SportsGymnastics
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.saltacuerda.app.data.SessionRecord
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun HistoryScreen(
    sessions: List<SessionRecord>,
    onProfile: () -> Unit,
    onOpen: (SessionRecord) -> Unit,
    onWeekly: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val today = remember { LocalDate.now() }
    val month = sessions.filter { it.date().year == today.year && it.date().month == today.month }
    val byDay = sessions.groupBy { it.date() }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { TopBar("Historial", onAvatar = onProfile) }
        item {
            AppCard {
                Text(
                    today.format(DateTimeFormatter.ofPattern("MMMM yyyy", Spanish)).replaceFirstChar { it.titlecase(Spanish) },
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(16.dp))
                Row(Modifier.fillMaxWidth()) {
                    Metric(Icons.Rounded.SportsGymnastics, Accent.Jump, "${month.size}", "", "Entrenamientos", Modifier.weight(1f))
                    Metric(Icons.Rounded.Timer, Accent.Steps, "${month.sumOf { it.jumpSec } / 60}", "min", "Saltando", Modifier.weight(1f))
                    Metric(Icons.Rounded.LocalFireDepartment, Accent.Calories, "${month.sumOf { it.kcal }}", "kcal", "Calorías", Modifier.weight(1f))
                }
                Spacer(Modifier.height(20.dp))
                Text("Últimos 7 días", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                WeeklyDots(sessions.lastSevenDaysKcal(today), goal = Goals.KCAL.toFloat(), modifier = Modifier.align(Alignment.CenterHorizontally))
            }
        }
        item {
            AppCard(onClick = onWeekly, contentPadding = 16.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(Icons.Rounded.CalendarMonth, Accent.Calories, 44.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Resumen semanal", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            "Tu semana frente a la anterior, día por día",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (sessions.isEmpty()) {
            item {
                AppCard {
                    Text("Aún no hay entrenamientos", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Cuando termines tu primera sesión aparecerá aquí.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        byDay.forEach { (day, list) ->
            item(key = "dia-$day") { SectionTitle(dayTitle(day, today)) }
            items(list, key = { it.startedAtMs }) { SessionRow(it, onClick = { onOpen(it) }) }
        }
        item { NavBarSpacer() }
    }
}

private fun dayTitle(day: LocalDate, today: LocalDate): String = when (day) {
    today -> "Hoy"
    today.minusDays(1) -> "Ayer"
    else -> day.format(DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", Spanish)).replaceFirstChar { it.titlecase(Spanish) }
}

@Composable
fun SessionRow(r: SessionRecord, onClick: (() -> Unit)? = null) {
    val time = Instant.ofEpochMilli(r.startedAtMs).atZone(ZoneId.systemDefault())
    AppCard(contentPadding = 16.dp, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Rounded.SportsGymnastics, Accent.Jump, 44.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "Saltar la cuerda · ${time.format(DateTimeFormatter.ofPattern("HH:mm"))}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "${clock(r.jumpSec.toDouble())} · ${r.intensity}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                val extras = listOfNotNull(
                    r.avgHeartRate?.let { "♥ $it lpm" },
                    r.jumps?.let { "$it saltos" },
                    r.steps?.let { "$it pasos" },
                ).joinToString(" · ")
                if (extras.isNotEmpty()) {
                    Text(extras, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(start = 8.dp)) {
                Text("${r.kcal}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Accent.Calories)
                Text("kcal", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (onClick != null) {
                Icon(Icons.Rounded.ChevronRight, contentDescription = "Ver detalle", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

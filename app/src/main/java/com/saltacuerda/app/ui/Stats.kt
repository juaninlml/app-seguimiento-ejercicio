package com.saltacuerda.app.ui

import androidx.compose.ui.graphics.Color
import com.saltacuerda.app.data.SessionRecord
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

val Spanish: Locale = Locale.forLanguageTag("es-MX")

/** Metas diarias (más adelante, configurables). */
object Goals {
    const val KCAL = 300
    const val MINUTES = 20
    const val STEPS = 2000
}

fun SessionRecord.date(zone: ZoneId = ZoneId.systemDefault()): LocalDate =
    Instant.ofEpochMilli(startedAtMs).atZone(zone).toLocalDate()

fun List<SessionRecord>.on(day: LocalDate): List<SessionRecord> = filter { it.date() == day }

/** Últimos 7 días (hoy al final) con las calorías de cada uno. */
fun List<SessionRecord>.lastSevenDaysKcal(today: LocalDate = LocalDate.now()): List<DayValue> =
    (6 downTo 0).map { back ->
        val day = today.minusDays(back.toLong())
        DayValue(day.dayOfMonth.toString(), on(day).sumOf { it.kcal }.toFloat(), back == 0)
    }

/** Días seguidos con al menos un entrenamiento, contando hasta hoy (o hasta ayer si hoy aún no hay). */
fun List<SessionRecord>.streak(today: LocalDate = LocalDate.now()): Int {
    val days = map { it.date() }.toSet()
    var day = if (today in days) today else today.minusDays(1)
    var count = 0
    while (day in days) {
        count++
        day = day.minusDays(1)
    }
    return count
}

data class Zone(val label: String, val color: Color)

/** Zona de ritmo cardiaco según el % de la FC máxima. */
fun heartZone(hr: Int, maxHr: Int): Zone {
    val pct = hr.toFloat() / maxHr
    return when {
        pct < 0.6f -> Zone("Ligero", Accent.Rest)
        pct < 0.7f -> Zone("Moderado", Accent.Jump)
        pct < 0.8f -> Zone("Aeróbico", Accent.Yellow)
        pct < 0.9f -> Zone("Intenso", Accent.Calories)
        else -> Zone("Máximo", Accent.Heart)
    }
}

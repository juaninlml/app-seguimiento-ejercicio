package com.saltacuerda.app.weekly

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.saltacuerda.app.MainActivity
import com.saltacuerda.app.R
import com.saltacuerda.app.data.HistoryRepository
import com.saltacuerda.app.data.SessionRecord
import com.saltacuerda.app.data.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt

/** Totales de una semana (lunes a domingo). */
data class WeekStats(
    val monday: LocalDate,
    val sessions: Int,
    val kcal: Int,
    val jumpSec: Int,
    val jumps: Long,
    /** Calorías de lunes a domingo. */
    val kcalPerDay: List<Int>,
    val avgHeartRate: Int?,
) {
    val activeDays: Int get() = kcalPerDay.count { it > 0 }
    val minutes: Int get() = (jumpSec / 60.0).roundToInt()
    val bestDay: DayOfWeek? get() = kcalPerDay.withIndex().filter { it.value > 0 }.maxByOrNull { it.value }?.let { DayOfWeek.of(it.index + 1) }

    companion object {
        fun mondayOf(day: LocalDate): LocalDate = day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

        fun of(all: List<SessionRecord>, monday: LocalDate, zone: ZoneId = ZoneId.systemDefault()): WeekStats {
            val days = (0..6).map { monday.plusDays(it.toLong()) }
            fun SessionRecord.day() = Instant.ofEpochMilli(startedAtMs).atZone(zone).toLocalDate()
            val week = all.filter { it.day() in days }
            val hr = week.mapNotNull { r -> r.avgHeartRate?.let { it to r.jumpSec.coerceAtLeast(1) } }
            return WeekStats(
                monday = monday,
                sessions = week.size,
                kcal = week.sumOf { it.kcal },
                jumpSec = week.sumOf { it.jumpSec },
                jumps = week.sumOf { it.jumps ?: 0 },
                kcalPerDay = days.map { d -> week.filter { it.day() == d }.sumOf { it.kcal } },
                avgHeartRate = if (hr.isEmpty()) null else (hr.sumOf { it.first * it.second }.toDouble() / hr.sumOf { it.second }).roundToInt(),
            )
        }
    }
}

/** Cambio porcentual entre semanas; null si la anterior fue 0. */
fun change(now: Int, before: Int): Int? = if (before <= 0) null else ((now - before) * 100.0 / before).roundToInt()

/** Aviso del resumen semanal: los domingos a las 20:00. */
object WeeklyReport {
    private const val TAG = "WeeklyReport"
    private const val CHANNEL = "resumen_semanal"
    private const val NOTIFICATION_ID = 2001
    const val ACTION_FIRE = "com.saltacuerda.app.RESUMEN_SEMANAL"
    const val EXTRA_OPEN = "abrir"
    const val OPEN_WEEKLY = "resumen_semanal"
    val HOUR: LocalTime = LocalTime.of(20, 0)

    /** Próximo domingo a las 20:00 (hoy mismo si aún no pasa). */
    fun nextFire(now: LocalDateTime = LocalDateTime.now()): LocalDateTime {
        val sunday = now.toLocalDate().with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY)).atTime(HOUR)
        return if (sunday.isAfter(now)) sunday else sunday.plusWeeks(1)
    }

    fun schedule(context: Context) {
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        val at = nextFire().atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        // Ventana de 10 min: no requiere el permiso de alarmas exactas.
        alarms.setWindow(AlarmManager.RTC_WAKEUP, at, 10 * 60_000L, firePending(context))
        Log.i(TAG, "Resumen semanal programado para ${nextFire()}")
    }

    fun cancel(context: Context) {
        context.getSystemService(AlarmManager::class.java)?.cancel(firePending(context))
    }

    private fun firePending(context: Context) = PendingIntent.getBroadcast(
        context, 0,
        Intent(context, WeeklyReceiver::class.java).setAction(ACTION_FIRE),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    /** Texto del aviso para la semana que termina hoy. */
    fun message(all: List<SessionRecord>, today: LocalDate = LocalDate.now()): Pair<String, String> {
        val monday = WeekStats.mondayOf(today)
        val week = WeekStats.of(all, monday)
        val prev = WeekStats.of(all, monday.minusWeeks(1))
        if (week.sessions == 0) {
            return "Tu semana en Hazumi" to
                "Esta semana no saltaste. Kon te espera el lunes para empezar una nueva racha. 🦊"
        }
        val title = "Tu semana: ${week.kcal} kcal 🔥"
        val lines = buildList {
            add("${week.sessions} entrenamiento${if (week.sessions == 1) "" else "s"} · ${week.minutes} min saltando · ${week.activeDays}/7 días activos")
            if (week.jumps > 0) add("${week.jumps} saltos en total")
            change(week.kcal, prev.kcal)?.let { add(if (it >= 0) "▲ $it % más calorías que la semana pasada" else "▼ ${-it} % menos calorías que la semana pasada") }
            add("Toca para ver tu resumen completo.")
        }
        return title to lines.joinToString("\n")
    }

    fun notifyNow(context: Context) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            Log.w(TAG, "Sin permiso de notificaciones; no se muestra el resumen")
            return
        }
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Resumen semanal", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Tu actividad de la semana, los domingos a las 8 pm"
            },
        )
        val (title, text) = message(HistoryRepository.readAll(context))
        val open = PendingIntent.getActivity(
            context, 1,
            Intent(context, MainActivity::class.java)
                .putExtra(EXTRA_OPEN, OPEN_WEEKLY)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(title)
            .setContentText(text.lineSequence().first())
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification) }
            .onFailure { Log.w(TAG, "No se pudo mostrar el resumen", it) }
    }
}

/** Recibe la alarma del domingo y reprograma tras reiniciar o actualizar la app. */
class WeeklyReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val enabled = SettingsRepository(context).prefs.first().weeklySummary
                if (enabled) {
                    if (intent.action == WeeklyReport.ACTION_FIRE) WeeklyReport.notifyNow(context)
                    WeeklyReport.schedule(context)
                }
            } finally {
                pending.finish()
            }
        }
    }
}

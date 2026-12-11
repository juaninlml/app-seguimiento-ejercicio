package com.saltacuerda.app.ui

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.SportsGymnastics
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.saltacuerda.app.data.SessionRecord
import com.saltacuerda.app.domain.Calories
import com.saltacuerda.app.domain.SegmentType
import com.saltacuerda.app.domain.UserProfile
import com.saltacuerda.app.domain.WorkoutConfig
import com.saltacuerda.app.domain.WorkoutPlan
import com.saltacuerda.app.watch.WatchState
import com.saltacuerda.app.watch.WatchStatus
import kotlinx.coroutines.delay
import java.time.LocalDate
import kotlin.math.roundToInt

@Composable
fun HomeScreen(
    profile: UserProfile,
    config: WorkoutConfig,
    sessions: List<SessionRecord>,
    watch: WatchState,
    onStart: () -> Unit,
    onConfigure: () -> Unit,
    onProfile: () -> Unit,
    onHistory: () -> Unit,
    onRefreshWatch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val today = remember { LocalDate.now() }
    val todays = sessions.on(today)

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { TopBar("Hazumi", onAvatar = onProfile, subtitle = "弾み · saltar la cuerda", logo = true) }
        item { HeroCard(profile, config, onStart, onConfigure) }
        item { WeekCard(sessions, today) }
        item {
            TwoTiles(
                left = { m -> TodayRingsTile(todays, m) },
                right = { m -> HeartTile(profile, sessions, watch, m) },
            )
        }
        item {
            TwoTiles(
                left = { m -> StepsTile(todays, m) },
                right = { m -> WatchTile(watch, onRefreshWatch, m) },
            )
        }
        item { StreakCard(sessions.streak(today)) }
        if (sessions.isNotEmpty()) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SectionTitle("Recientes", Modifier.weight(1f))
                    TextButton(onClick = onHistory) { Text("Ver todo", color = Accent.Jump) }
                }
            }
            items(sessions.take(3), key = { it.startedAtMs }) { SessionRow(it) }
        }
        item { NavBarSpacer() }
    }
}

@Composable
private fun TwoTiles(
    left: @Composable (Modifier) -> Unit,
    right: @Composable (Modifier) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Max),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        left(Modifier.weight(1f).fillMaxHeight())
        right(Modifier.weight(1f).fillMaxHeight())
    }
}

@Composable
private fun TileTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f))
}

@Composable
private fun HeroCard(profile: UserProfile, config: WorkoutConfig, onStart: () -> Unit, onConfigure: () -> Unit) {
    val plan = remember(config) { WorkoutPlan(config) }
    val rests = plan.segments.count { it.type == SegmentType.REST }
    AppCard(contentPadding = 22.dp) {
        Text(
            "SALTAR LA CUERDA",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.ExtraBold,
        )
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "${config.jumpMinutes} min de salto · ${config.intensity.label.lowercase()}",
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                    if (rests == 0) "Sin descansos" else "Descanso de ${shortDuration(config.restSeconds)} cada ${config.blockMinutes} min",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "≈ ${plan.estimatedKcal(profile).roundToInt()} kcal · ${(plan.totalSec - WorkoutPlan.PREP_SEC + 59) / 60} min",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(12.dp))
            Box(
                Modifier
                    .size(104.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Brush.linearGradient(listOf(Accent.JumpDeep, Accent.Steps))),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.SportsGymnastics, contentDescription = null, tint = Color.White, modifier = Modifier.size(64.dp))
            }
        }
        Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = onStart,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.onSurface, contentColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp),
            ) { Text("Empezar", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            Button(
                onClick = onConfigure,
                colors = ButtonDefaults.buttonColors(containerColor = Backdrop.Subtle, contentColor = MaterialTheme.colorScheme.onSurface),
                modifier = Modifier.height(52.dp),
            ) {
                Icon(Icons.Rounded.Tune, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Ajustar")
            }
        }
    }
}

@Composable
private fun WeekCard(sessions: List<SessionRecord>, today: LocalDate) {
    val days = sessions.lastSevenDaysKcal(today)
    val total = days.sumOf { it.value.toInt() }
    val activeDays = days.count { it.value > 0f }
    AppCard {
        TileTitle("Calorías de la semana")
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                Text("$total", style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (activeDays >= 4) "Muy bien" else if (activeDays > 0) "Sigue así" else "Empieza hoy",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (activeDays > 0) Accent.Jump else Accent.Yellow,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "$activeDays/7 días",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            WeeklyDots(days, goal = Goals.KCAL.toFloat())
        }
    }
}

@Composable
private fun TodayRingsTile(todays: List<SessionRecord>, modifier: Modifier) {
    val kcal = todays.sumOf { it.kcal }
    val minutes = todays.sumOf { it.jumpSec } / 60
    val steps = todays.sumOf { it.steps ?: 0 }
    AppCard(modifier) {
        TileTitle("Actividad de hoy")
        Spacer(Modifier.height(14.dp))
        ActivityRings(
            rings = listOf(
                Ring(kcal / Goals.KCAL.toFloat(), Accent.Jump),
                Ring(minutes / Goals.MINUTES.toFloat(), Accent.Steps),
                Ring(steps / Goals.STEPS.toFloat(), Accent.Violet),
            ),
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .padding(horizontal = 8.dp),
        )
        Spacer(Modifier.height(12.dp))
        Legend(Accent.Jump, "$kcal/${Goals.KCAL} kcal")
        Legend(Accent.Steps, "$minutes/${Goals.MINUTES} min")
        Legend(Accent.Violet, "$steps/${Goals.STEPS} pasos")
    }
}

@Composable
private fun Legend(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
        Box(
            Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color),
        )
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun HeartTile(profile: UserProfile, sessions: List<SessionRecord>, watch: WatchState, modifier: Modifier) {
    val now by tickingNow()
    val live = watch.freshHeartRate(now)
    val last = sessions.firstNotNullOfOrNull { it.avgHeartRate }
    val hr = live ?: last
    val maxHr = Calories.maxHeartRate(profile)
    AppCard(modifier) {
        TileTitle(if (live != null) "Ritmo cardiaco" else "FC media")
        Spacer(Modifier.height(14.dp))
        if (hr != null) {
            val zone = heartZone(hr, maxHr)
            Gauge(
                progress = hr / maxHr.toFloat(),
                value = "$hr",
                label = zone.label,
                color = zone.color,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f),
            )
            Text(
                if (live != null) "En vivo desde tu reloj" else "Último entrenamiento",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Gauge(0f, "--", "Sin datos", Accent.Muted, Modifier.fillMaxWidth().aspectRatio(1f))
            Text(
                "Conecta tu reloj para medirlo",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun StepsTile(todays: List<SessionRecord>, modifier: Modifier) {
    val steps = todays.sumOf { it.steps ?: 0 }
    AppCard(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TileTitle("Pasos")
            Spacer(Modifier.weight(1f))
            Icon(Icons.AutoMirrored.Rounded.DirectionsWalk, contentDescription = null, tint = Accent.Violet)
        }
        Spacer(Modifier.height(16.dp))
        Text("$steps", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
        Text("de ${Goals.STEPS} hoy", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(14.dp))
        ProgressBar(steps / Goals.STEPS.toFloat(), Accent.Violet, Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        Text(
            "Contados por el reloj o, si no está, por el teléfono en tu bolsillo",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun WatchTile(watch: WatchState, onRefresh: () -> Unit, modifier: Modifier) {
    val now by tickingNow()
    val online = watch.isOnline(now)
    val (status, color, hint) = when {
        online && watch.status == WatchStatus.ERROR -> Triple("Error", Accent.Heart, watch.message ?: "Revisa los permisos")
        online -> Triple("Conectado", Accent.Jump, "Listo para medir")
        watch.installed -> Triple("En espera", Accent.Yellow, "Abre Hazumi en el reloj")
        else -> Triple("Sin reloj", Accent.Muted, "Instala la app en tu Galaxy Watch")
    }
    AppCard(modifier, onClick = onRefresh) {
        TileTitle("Reloj")
        Spacer(Modifier.height(16.dp))
        Box(
            Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(color.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Watch, contentDescription = null, tint = color, modifier = Modifier.size(38.dp))
        }
        Spacer(Modifier.height(12.dp))
        Text(status, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = color)
        Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun StreakCard(streak: Int) {
    val shape = MaterialTheme.shapes.large
    Box(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.linearGradient(listOf(Color(0xFFB06AD9), Color(0xFFE56BB0)))),
    ) {
        // Círculos decorativos
        Box(
            Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 20.dp)
                .size(96.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFE040A0)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = Color.White, modifier = Modifier.size(34.dp))
            }
        }
        Column(Modifier.padding(22.dp)) {
            Text("Racha", style = MaterialTheme.typography.titleMedium, color = Color.White)
            Spacer(Modifier.height(6.dp))
            Text(
                if (streak == 1) "1 día" else "$streak días",
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
            Text(
                when {
                    streak == 0 -> "Salta hoy para empezar tu racha"
                    streak < 3 -> "¡Buen comienzo! No la rompas mañana"
                    else -> "¡Vas muy bien, sigue así!"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.9f),
            )
        }
    }
}

/** Valor de reloj que se actualiza cada pocos segundos para recalcular estados "en vivo". */
@Composable
fun tickingNow() = produceState(SystemClock.elapsedRealtime()) {
    while (true) {
        delay(3_000)
        value = SystemClock.elapsedRealtime()
    }
}

package com.saltacuerda.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

@Composable
fun SummaryScreen(session: Session, onDone: () -> Unit, modifier: Modifier = Modifier) {
    val completed = session.elapsedSec >= session.plan.totalSec

    Column(modifier.fillMaxSize()) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LargeHeader(
                title = if (completed) "¡Lo lograste!" else "Buen trabajo",
                subtitle = "Saltar la cuerda · ${session.plan.config.intensity.label.lowercase()}",
            )

            AppCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(Icons.Rounded.LocalFireDepartment, Accent.Calories, 52.dp)
                    Column(Modifier.padding(start = 16.dp)) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                "${session.kcal.roundToInt()}",
                                style = MaterialTheme.typography.displayMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                " kcal",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 8.dp),
                            )
                        }
                        Text(methodText(session), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            AppCard {
                Row(Modifier.fillMaxWidth()) {
                    Metric(Icons.Rounded.Timer, Accent.Jump, clock(session.jumpSec), "", "Saltando", Modifier.weight(1f))
                    Metric(Icons.Rounded.Timer, Accent.Rest, clock(session.activeSec), "", "Tiempo total", Modifier.weight(1f))
                    Metric(
                        Icons.Rounded.Repeat, Accent.Jump,
                        "${session.blocksCompleted}/${session.plan.totalBlocks}", "", "Bloques",
                        Modifier.weight(1f),
                    )
                }
            }

            if (session.avgHeartRate != null || session.steps != null || session.jumps != null) {
                SectionTitle("Desde tu reloj")
                AppCard {
                    Row(Modifier.fillMaxWidth()) {
                        Metric(Icons.Rounded.Favorite, Accent.Heart, session.avgHeartRate?.toString() ?: "--", "lpm", "FC media", Modifier.weight(1f))
                        Metric(Icons.Rounded.Favorite, Accent.Heart, session.maxHeartRate?.toString() ?: "--", "lpm", "FC máxima", Modifier.weight(1f))
                        val count = session.jumps ?: session.steps
                        Metric(
                            Icons.AutoMirrored.Rounded.DirectionsWalk, Accent.Steps,
                            count?.toString() ?: "--", "",
                            if (session.jumps != null) "Saltos" else "Pasos",
                            Modifier.weight(1f),
                        )
                    }
                }
            }

            Text(
                "Las calorías son una estimación, no un dato médico.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
            Spacer(Modifier.height(8.dp))
        }

        Button(
            onClick = onDone,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .height(56.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
        ) { Text("Listo", style = MaterialTheme.typography.titleMedium) }
    }
}

private fun methodText(s: Session): String {
    val pct = (s.heartRateShare * 100).roundToInt()
    return when {
        pct >= 90 -> "Calculadas con tu ritmo cardiaco"
        pct > 0 -> "$pct % calculado con tu ritmo cardiaco, el resto con tu perfil"
        else -> "Calculadas con tu perfil e intensidad"
    }
}

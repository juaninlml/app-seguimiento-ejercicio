package com.saltacuerda.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.saltacuerda.app.domain.Intensity
import com.saltacuerda.app.domain.SegmentType
import com.saltacuerda.app.domain.UserProfile
import com.saltacuerda.app.domain.WorkoutConfig
import com.saltacuerda.app.domain.WorkoutPlan
import kotlin.math.roundToInt

private val PRESETS = listOf(5, 10, 15, 20, 30)

@Composable
fun SetupScreen(
    profile: UserProfile,
    config: WorkoutConfig,
    onConfigChange: (WorkoutConfig) -> Unit,
    onStart: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val plan = remember(config) { WorkoutPlan(config) }
    val rests = plan.segments.count { it.type == SegmentType.REST }

    Column(modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LargeHeader(title = "Configurar", subtitle = "Saltar la cuerda") {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Atrás")
                }
                Spacer(Modifier.weight(1f))
            }

            SectionTitle("Duración")
            AppCard {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PRESETS.forEach { min ->
                        FilterChip(
                            selected = config.jumpMinutes == min,
                            onClick = { onConfigChange(config.copy(jumpMinutes = min)) },
                            label = { Text("$min") },
                            shape = MaterialTheme.shapes.small,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Stepper(
                    label = "Tiempo de salto",
                    caption = "Sin contar los descansos",
                    valueText = "${config.jumpMinutes} min",
                    onMinus = { onConfigChange(config.copy(jumpMinutes = config.jumpMinutes - 1)) },
                    onPlus = { onConfigChange(config.copy(jumpMinutes = config.jumpMinutes + 1)) },
                    minusEnabled = config.jumpMinutes > 1,
                    plusEnabled = config.jumpMinutes < 120,
                )
            }

            SectionTitle("Descansos")
            AppCard {
                Stepper(
                    label = "Descansar cada",
                    valueText = "${config.blockMinutes} min",
                    onMinus = { onConfigChange(config.copy(blockMinutes = config.blockMinutes - 1)) },
                    onPlus = { onConfigChange(config.copy(blockMinutes = config.blockMinutes + 1)) },
                    minusEnabled = config.blockMinutes > 1,
                    plusEnabled = config.blockMinutes < 30,
                )
                HorizontalDivider(Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                Stepper(
                    label = "Duración",
                    valueText = if (config.restSeconds == 0) "Sin" else shortDuration(config.restSeconds),
                    onMinus = { onConfigChange(config.copy(restSeconds = config.restSeconds - 15)) },
                    onPlus = { onConfigChange(config.copy(restSeconds = config.restSeconds + 15)) },
                    minusEnabled = config.restSeconds > 0,
                    plusEnabled = config.restSeconds < 300,
                )
            }

            SectionTitle("Intensidad")
            AppCard {
                Intensity.entries.forEachIndexed { i, intensity ->
                    if (i > 0) HorizontalDivider(Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    IntensityRow(intensity, selected = config.intensity == intensity) {
                        onConfigChange(config.copy(intensity = intensity))
                    }
                }
            }

            SectionTitle("Resumen")
            AppCard {
                Row(Modifier.fillMaxWidth()) {
                    Metric(Icons.Rounded.Repeat, Accent.Jump, "${plan.totalBlocks}", "bloques", "$rests descansos", Modifier.weight(1f))
                    Metric(
                        Icons.Rounded.Timer, Accent.Rest,
                        "${(plan.totalSec - WorkoutPlan.PREP_SEC + 59) / 60}", "min", "Duración total",
                        Modifier.weight(1f),
                    )
                    Metric(
                        Icons.Rounded.LocalFireDepartment, Accent.Calories,
                        "${plan.estimatedKcal(profile).roundToInt()}", "kcal", "Estimadas",
                        Modifier.weight(1f),
                    )
                }
            }
            Text(
                "Avisos por voz al empezar cada bloque, un minuto antes del descanso, al empezar el descanso " +
                    "y con una cuenta regresiva antes de volver a saltar.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
            Spacer(Modifier.height(8.dp))
        }

        Button(
            onClick = onStart,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .height(56.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
        ) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Empezar", style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun IntensityRow(intensity: Intensity, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(intensity.label, style = MaterialTheme.typography.bodyLarge, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
            Text(intensity.pace, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        androidx.compose.material3.RadioButton(
            selected = selected,
            onClick = onClick,
            colors = androidx.compose.material3.RadioButtonDefaults.colors(selectedColor = Accent.Jump),
        )
    }
}

package com.saltacuerda.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saltacuerda.app.domain.SegmentType
import kotlin.math.roundToInt

@Composable
fun WorkoutScreen(
    session: Session,
    watchOnline: Boolean,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // La pantalla no se apaga mientras entrenas.
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    var confirmStop by remember { mutableStateOf(false) }
    // Si pausamos al abrir el diálogo, "Seguir" reanuda.
    var pausedByDialog by remember { mutableStateOf(false) }
    val askStop = {
        if (!session.paused) {
            onPause()
            pausedByDialog = true
        }
        confirmStop = true
    }
    val keepGoing = {
        confirmStop = false
        if (pausedByDialog) onResume()
        pausedByDialog = false
    }
    val segment = session.segment

    val (title, target) = when (segment?.type) {
        SegmentType.JUMP -> "Salta" to Accent.Jump
        SegmentType.REST -> "Descansa" to Accent.Rest
        else -> "Prepárate" to Accent.Muted
    }
    val color by animateColorAsState(if (session.paused) Accent.Muted else target, label = "fase")

    GradientBackground(modifier) {
        run {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Fase actual
                Text(
                    if (session.paused) "En pausa" else title,
                    color = color,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 16.dp),
                )
                val sub = when (segment?.type) {
                    SegmentType.JUMP -> "Bloque ${segment.block} de ${session.plan.totalBlocks}"
                    SegmentType.REST -> "Después: bloque ${segment.block + 1} de ${session.plan.totalBlocks}"
                    else -> "Empezamos en unos segundos"
                }
                Text(sub, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)

                Spacer(Modifier.weight(1f))

                ProgressRing(
                    progress = session.segmentProgress,
                    color = color,
                    stroke = 16.dp,
                    modifier = Modifier
                        .fillMaxWidth(0.82f)
                        .aspectRatio(1f),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            clock(session.segmentRemainingSec),
                            fontSize = 76.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        val next = session.nextSegment
                        val nextText = when (next?.type) {
                            SegmentType.REST -> "Luego: descanso ${shortDuration(next.durationSec)}"
                            SegmentType.JUMP -> "Luego: saltar ${shortDuration(next.durationSec)}"
                            else -> "Último tramo"
                        }
                        Text(nextText, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                    }
                }

                Spacer(Modifier.weight(1f))

                // Métricas
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricTile(
                        Icons.Rounded.Favorite, Accent.Heart,
                        session.heartRate?.toString() ?: "--", "lpm",
                        if (watchOnline) "Ritmo cardiaco" else "Sin reloj",
                        Modifier.weight(1f),
                    )
                    MetricTile(
                        Icons.Rounded.LocalFireDepartment, Accent.Calories,
                        "${session.kcal.roundToInt()}", "kcal", "Calorías",
                        Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val counts = session.jumps ?: session.steps
                    MetricTile(
                        Icons.AutoMirrored.Rounded.DirectionsWalk, Accent.Steps,
                        counts?.toString() ?: "--", "",
                        when {
                            session.jumps != null -> "Saltos (reloj)"
                            session.stepsSource != null -> "Pasos (${session.stepsSource})"
                            else -> "Pasos"
                        },
                        Modifier.weight(1f),
                    )
                    MetricTile(
                        Icons.Rounded.Timer, Accent.Rest,
                        clock(session.totalRemainingSec), "", "Tiempo restante",
                        Modifier.weight(1f),
                    )
                }

                Spacer(Modifier.height(24.dp))

                // Controles
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilledIconButton(
                        onClick = askStop,
                        modifier = Modifier.size(64.dp),
                        colors = IconButtonDefaults.filledIconButtonColors(containerColor = Backdrop.Subtle),
                    ) { Icon(Icons.Rounded.Stop, contentDescription = "Terminar", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(30.dp)) }

                    FilledIconButton(
                        onClick = if (session.paused) onResume else onPause,
                        modifier = Modifier.size(84.dp),
                        shape = CircleShape,
                        colors = IconButtonDefaults.filledIconButtonColors(containerColor = color),
                    ) {
                        Icon(
                            if (session.paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                            contentDescription = if (session.paused) "Continuar" else "Pausa",
                            tint = Color.White,
                            modifier = Modifier.size(42.dp),
                        )
                    }
                    // Mantiene centrado el botón principal.
                    Box(Modifier.size(64.dp))
                }
                Spacer(Modifier.height(8.dp))
            }

            if (confirmStop) {
                AlertDialog(
                    onDismissRequest = keepGoing,
                    title = { Text("¿Terminar el entrenamiento?") },
                    text = { Text("Verás el resumen de lo que llevas y se guardará en tu historial.") },
                    confirmButton = {
                        TextButton(onClick = { confirmStop = false; pausedByDialog = false; onStop() }) {
                            Text("Terminar", color = Accent.Heart)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = keepGoing) { Text("Seguir") }
                    },
                )
            }
        }
    }
}

@Composable
private fun MetricTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color,
    value: String,
    unit: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .background(Backdrop.Card, RoundedCornerShape(22.dp))
            .padding(16.dp),
    ) {
        Metric(icon, color, value, unit, label, valueColor = MaterialTheme.colorScheme.onSurface)
    }
}

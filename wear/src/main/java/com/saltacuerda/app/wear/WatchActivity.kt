package com.saltacuerda.app.wear

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text
import kotlinx.coroutines.delay

class WatchActivity : ComponentActivity() {

    private val permissions: Array<String>
        get() = buildList {
            add(if (Build.VERSION.SDK_INT >= 36) "android.permission.health.READ_HEART_RATE" else Manifest.permission.BODY_SENSORS)
            add(Manifest.permission.ACTIVITY_RECOGNITION)
            add(Manifest.permission.POST_NOTIFICATIONS)
        }.toTypedArray()

    private val requestPermissions =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { startIfAllowed() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { WatchScreen() } }
    }

    override fun onResume() {
        super.onResume()
        val missing = permissions.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        when {
            missing.isEmpty() -> startIfAllowed()
            // Solo una vez por apertura, para no entrar en bucle si el usuario los rechaza.
            !askedPermissions -> {
                askedPermissions = true
                requestPermissions.launch(missing.toTypedArray())
            }
        }
    }

    private var askedPermissions = false

    /** Algunos relojes mandan el botón físico como "stem" en lugar de Atrás. */
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        val stem = keyCode == KeyEvent.KEYCODE_STEM_PRIMARY || keyCode == KeyEvent.KEYCODE_STEM_1
        if (stem && event?.repeatCount == 0 && workoutActive()) {
            ExerciseService.requestTogglePause()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun startIfAllowed() {
        val sensorsOk = permissions.take(2).all {
            ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
        }
        if (sensorsOk) ExerciseService.start(this)
    }
}

private fun workoutActive(): Boolean =
    ExerciseService.state.value.status.let { it == WatchStatus.RUNNING || it == WatchStatus.PAUSED }

private val Heart = Color(0xFFFF4B5C)
private val Jump = Color(0xFF3DDC84)
private val Rest = Color(0xFF4DA3FF)

@Composable
private fun WatchScreen() {
    val state by ExerciseService.state.collectAsStateWithLifecycle()
    val active = state.status == WatchStatus.RUNNING || state.status == WatchStatus.PAUSED

    // Botón inferior (Atrás) durante el entrenamiento: pausar / continuar en lugar de salir.
    BackHandler(enabled = active) { ExerciseService.requestTogglePause() }

    // Reloj interno para la cuenta regresiva de la fase.
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = SystemClock.elapsedRealtime()
            delay(250)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        val (title, color) = when {
            state.status == WatchStatus.ERROR -> "Error" to Heart
            state.status == WatchStatus.ENDED -> "Terminado" to Jump
            state.status == WatchStatus.PAUSED -> "En pausa" to Color.LightGray
            state.phase == "JUMP" -> "¡Salta! ${state.block}/${state.totalBlocks}" to Jump
            state.phase == "REST" -> "Descansa" to Rest
            state.phase == "PREP" -> "Prepárate" to Color.LightGray
            state.status == WatchStatus.READY -> "Listo" to Jump
            else -> "Preparando…" to Color.LightGray
        }
        Text(title, color = color, fontWeight = FontWeight.Bold, fontSize = 18.sp)

        if (state.phase != null && state.status == WatchStatus.RUNNING) {
            val left = ((state.phaseEndsAt - now) / 1000).coerceAtLeast(0)
            Text("%d:%02d".format(left / 60, left % 60), fontSize = 30.sp, fontWeight = FontWeight.Bold)
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("♥ ", color = Heart, fontSize = 26.sp)
            Text(state.heartRate?.toString() ?: "--", fontSize = 40.sp, fontWeight = FontWeight.Bold)
            Text(" lpm", fontSize = 14.sp, color = Color.LightGray)
        }

        val counts = listOfNotNull(
            state.steps?.let { "$it pasos" },
            state.reps?.let { "$it saltos" },
        ).joinToString(" · ")
        if (counts.isNotEmpty()) Text(counts, fontSize = 14.sp, color = Color.LightGray)

        val hint = when (state.status) {
            WatchStatus.READY -> "Empieza el entrenamiento en el teléfono"
            WatchStatus.ERROR -> state.message ?: "Revisa los permisos del sensor"
            WatchStatus.ENDED -> "Abre la app de nuevo para otra sesión"
            WatchStatus.PREPARING -> "Activando el sensor de ritmo cardiaco"
            WatchStatus.RUNNING -> "Botón inferior: pausa"
            WatchStatus.PAUSED -> "Botón inferior: continuar"
            else -> null
        }
        if (hint != null) {
            Text(
                hint,
                fontSize = 12.sp,
                color = Color.LightGray,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

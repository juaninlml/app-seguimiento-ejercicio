package com.saltacuerda.app.wear

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.VibratorManager
import android.util.Log
import androidx.health.services.client.ExerciseUpdateCallback
import androidx.health.services.client.HealthServices
import androidx.health.services.client.data.Availability
import androidx.health.services.client.data.BatchingMode
import androidx.health.services.client.data.DataType
import androidx.health.services.client.data.DeltaDataType
import androidx.health.services.client.data.ExerciseConfig
import androidx.health.services.client.data.ExerciseLapSummary
import androidx.health.services.client.data.ExerciseType
import androidx.health.services.client.data.ExerciseUpdate
import androidx.health.services.client.data.WarmUpConfig
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.google.android.gms.wearable.MessageClient
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

data class WatchUiState(
    val status: WatchStatus = WatchStatus.PREPARING,
    val message: String? = null,
    val heartRate: Int? = null,
    val steps: Long? = null,
    val reps: Long? = null,
    val phase: String? = null,
    val block: Int = 0,
    val totalBlocks: Int = 0,
    /** SystemClock.elapsedRealtime() en que termina la fase actual. */
    val phaseEndsAt: Long = 0,
)

/**
 * Servicio en primer plano que mide ritmo cardiaco, pasos y saltos con Health Services
 * y los envía al teléfono. Arranca en modo calentamiento (el sensor ya mide) y empieza
 * el ejercicio cuando el teléfono manda START.
 */
class ExerciseService : LifecycleService() {

    private val exerciseClient by lazy { HealthServices.getClient(this).exerciseClient }
    private val messageClient by lazy { Wearable.getMessageClient(this) }

    private var exerciseType = ExerciseType.JUMP_ROPE
    private var dataTypes: Set<DataType<*, *>> = emptySet()
    private var batching: Set<BatchingMode> = emptySet()
    private var lastSentAt = 0L
    private var lastActivityAt = SystemClock.elapsedRealtime()

    override fun onCreate() {
        super.onCreate()
        instance = this
        running = true
        startForeground(
            NOTIFICATION_ID,
            buildNotification(),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH,
        )
        messageClient.addListener(messageListener)
        exerciseClient.setUpdateCallback(updateCallback)
        lifecycleScope.launch { prepare() }
        lifecycleScope.launch { heartbeat() }
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        running = false
        messageClient.removeListener(messageListener)
        runCatching { exerciseClient.clearUpdateCallbackAsync(updateCallback) }
        super.onDestroy()
    }

    private suspend fun prepare() {
        setState { it.copy(status = WatchStatus.PREPARING, message = null) }
        try {
            val caps = exerciseClient.getCapabilitiesAsync().await()
            exerciseType = listOf(ExerciseType.JUMP_ROPE, ExerciseType.HIGH_INTENSITY_INTERVAL_TRAINING, ExerciseType.WORKOUT)
                .firstOrNull { it in caps.supportedExerciseTypes }
                ?: error("Este reloj no admite sesiones de ejercicio")
            val supported = caps.getExerciseTypeCapabilities(exerciseType).supportedDataTypes
            dataTypes = listOf(DataType.HEART_RATE_BPM, DataType.STEPS_TOTAL, DataType.REP_COUNT_TOTAL)
                .filter { it in supported }
                .toSet()
            // Galaxy Watch6 Classic: JUMP_ROPE ofrece FC y Rep Count (saltos), pero no pasos.
            Log.i(TAG, "Ejercicio ${exerciseType.name} con ${dataTypes.joinToString { it.name }}")
            batching = setOf(BatchingMode.HEART_RATE_5_SECONDS)
                .intersect(caps.supportedBatchingModeOverrides)

            val warmUpTypes = dataTypes.filterIsInstance<DeltaDataType<*, *>>().toSet()
            exerciseClient.prepareExerciseAsync(WarmUpConfig(exerciseType, warmUpTypes)).await()
            setState { it.copy(status = WatchStatus.READY) }
        } catch (e: Exception) {
            Log.w(TAG, "No se pudo preparar el ejercicio", e)
            setState { it.copy(status = WatchStatus.ERROR, message = e.message ?: "Error del sensor") }
        }
        sendStatus()
    }

    private suspend fun startExercise() {
        try {
            val config = ExerciseConfig.builder(exerciseType)
                .setDataTypes(dataTypes)
                .setIsAutoPauseAndResumeEnabled(false)
                .setIsGpsEnabled(false)
                .setBatchingModeOverrides(batching)
                .build()
            exerciseClient.startExerciseAsync(config).await()
            setState { it.copy(status = WatchStatus.RUNNING, steps = null, reps = null) }
        } catch (e: Exception) {
            Log.w(TAG, "No se pudo iniciar el ejercicio", e)
            setState { it.copy(status = WatchStatus.ERROR, message = e.message ?: "No se pudo iniciar") }
        }
        sendStatus()
    }

    private suspend fun endExercise() {
        runCatching { exerciseClient.endExerciseAsync().await() }
        // Normalmente llega una actualización con estado "terminado"; si no (p. ej. el ejercicio
        // no había empezado), cerramos igual tras unos segundos.
        delay(3_000)
        if (_state.value.status != WatchStatus.ENDED) finish()
    }

    private fun finish() {
        setState { it.copy(status = WatchStatus.ENDED, phase = null) }
        lifecycleScope.launch {
            sendStatus()
            sendMetrics(force = true)
            stopSelf()
        }
    }

    /** Avisa al teléfono que el reloj sigue listo y corta el calentamiento si nadie lo usa. */
    private suspend fun heartbeat() {
        while (true) {
            delay(5_000)
            sendStatus()
            val idleMin = (SystemClock.elapsedRealtime() - lastActivityAt) / 60_000
            if (_state.value.status == WatchStatus.READY && idleMin >= IDLE_MINUTES) {
                Log.i(TAG, "Sin entrenamiento en $IDLE_MINUTES min; se detiene el sensor")
                endExercise()
                stopSelf()
                return
            }
        }
    }

    private val updateCallback = object : ExerciseUpdateCallback {
        override fun onExerciseUpdateReceived(update: ExerciseUpdate) {
            val metrics = update.latestMetrics
            val hr = metrics.getData(DataType.HEART_RATE_BPM).lastOrNull()?.value?.toInt()
            val steps = metrics.getData(DataType.STEPS_TOTAL)?.total
            val reps = metrics.getData(DataType.REP_COUNT_TOTAL)?.total
            setState {
                it.copy(
                    heartRate = hr ?: it.heartRate,
                    steps = steps ?: it.steps,
                    reps = reps ?: it.reps,
                )
            }
            if (update.exerciseStateInfo.state.isEnded) {
                finish()
            } else {
                lifecycleScope.launch { sendMetrics(force = false) }
            }
        }

        override fun onAvailabilityChanged(dataType: DataType<*, *>, availability: Availability) = Unit
        override fun onLapSummaryReceived(lapSummary: ExerciseLapSummary) = Unit
        override fun onRegistered() = Unit
        override fun onRegistrationFailed(throwable: Throwable) {
            Log.w(TAG, "Registro de callback fallido", throwable)
        }
    }

    private val messageListener = MessageClient.OnMessageReceivedListener { event: MessageEvent ->
        lastActivityAt = SystemClock.elapsedRealtime()
        lifecycleScope.launch {
            when (event.path) {
                WearProtocol.START -> startExercise()
                WearProtocol.PAUSE -> {
                    runCatching { exerciseClient.pauseExerciseAsync().await() }
                    setState { it.copy(status = WatchStatus.PAUSED) }
                    sendStatus()
                }
                WearProtocol.RESUME -> {
                    runCatching { exerciseClient.resumeExerciseAsync().await() }
                    setState { it.copy(status = WatchStatus.RUNNING) }
                    sendStatus()
                }
                WearProtocol.STOP -> endExercise()
                WearProtocol.PHASE -> onPhase(String(event.data))
                WearProtocol.PING -> {
                    sendStatus()
                    sendMetrics(force = true)
                }
            }
        }
    }

    private fun onPhase(payload: String) {
        val p = payload.split("|")
        val phase = p.getOrNull(0) ?: return
        val remaining = p.getOrNull(3)?.toIntOrNull() ?: 0
        val changed = phase != _state.value.phase
        setState {
            it.copy(
                phase = phase,
                block = p.getOrNull(1)?.toIntOrNull() ?: 0,
                totalBlocks = p.getOrNull(2)?.toIntOrNull() ?: 0,
                phaseEndsAt = SystemClock.elapsedRealtime() + remaining * 1000L,
            )
        }
        if (changed && phase != "PREP") vibrate(if (phase == "JUMP") LONG_BUZZ else DOUBLE_BUZZ)
    }

    private fun vibrate(pattern: LongArray) {
        val vibrator = getSystemService(VibratorManager::class.java)?.defaultVibrator ?: return
        vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
    }

    private suspend fun sendStatus() {
        val s = _state.value
        val payload = s.status.name + (s.message?.let { "|$it" } ?: "")
        send(WearProtocol.STATUS, payload.toByteArray())
    }

    private suspend fun sendMetrics(force: Boolean) {
        val now = SystemClock.elapsedRealtime()
        if (!force && now - lastSentAt < 1_000) return
        lastSentAt = now
        val s = _state.value
        send(WearProtocol.METRICS, WearProtocol.encodeMetrics(s.heartRate, s.steps, s.reps))
    }

    private suspend fun send(path: String, data: ByteArray) {
        try {
            val nodes = Wearable.getNodeClient(this).connectedNodes.await()
            nodes.forEach { messageClient.sendMessage(it.id, path, data).await() }
        } catch (e: Exception) {
            Log.w(TAG, "No se pudo enviar $path", e)
        }
    }

    private fun buildNotification(): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Entrenamiento", NotificationManager.IMPORTANCE_LOW),
        )
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, WatchActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        return Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("Hazumi")
            .setContentText("Midiendo ritmo cardiaco")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentIntent(open)
            .setOngoing(true)
            .build()
    }

    companion object {
        private const val TAG = "SaltaCuerdaWatch"
        private const val CHANNEL_ID = "entrenamiento"
        private const val NOTIFICATION_ID = 1
        private const val IDLE_MINUTES = 15L
        private val LONG_BUZZ = longArrayOf(0, 500)
        private val DOUBLE_BUZZ = longArrayOf(0, 200, 150, 200)
        private val TAP_BUZZ = longArrayOf(0, 60)

        private val _state = MutableStateFlow(WatchUiState())
        val state: StateFlow<WatchUiState> = _state.asStateFlow()

        @Volatile
        var running = false
            private set

        private fun setState(transform: (WatchUiState) -> WatchUiState) = _state.update(transform)

        private var instance: ExerciseService? = null

        /** Botón inferior: pide al teléfono pausar o continuar; el teléfono responde con PAUSE o RESUME. */
        fun requestTogglePause() {
            val service = instance ?: return
            val s = _state.value
            if (s.status != WatchStatus.RUNNING && s.status != WatchStatus.PAUSED) return
            service.vibrate(TAP_BUZZ)
            service.lifecycleScope.launch { service.send(WearProtocol.TOGGLE_PAUSE, ByteArray(0)) }
        }

        fun start(context: Context) {
            if (!running) context.startForegroundService(Intent(context, ExerciseService::class.java))
        }
    }
}

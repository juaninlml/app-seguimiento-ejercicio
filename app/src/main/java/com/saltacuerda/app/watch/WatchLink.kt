package com.saltacuerda.app.watch

import android.content.Context
import android.os.SystemClock
import android.util.Log
import com.google.android.gms.wearable.CapabilityClient
import com.google.android.gms.wearable.MessageClient
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

data class WatchState(
    /** Hay un reloj vinculado con la app SaltaCuerda instalada. */
    val installed: Boolean = false,
    val watchName: String? = null,
    val status: WatchStatus? = null,
    val message: String? = null,
    val heartRate: Int? = null,
    val steps: Long? = null,
    val reps: Long? = null,
    /** SystemClock.elapsedRealtime() del último mensaje del reloj. */
    val lastStatusAt: Long = 0,
    val lastHeartRateAt: Long = 0,
) {
    /** La app del reloj está abierta y respondió hace poco. */
    fun isOnline(now: Long = SystemClock.elapsedRealtime()): Boolean =
        status != null && status != WatchStatus.ENDED && now - lastStatusAt < ONLINE_MS

    fun freshHeartRate(now: Long = SystemClock.elapsedRealtime()): Int? =
        heartRate?.takeIf { now - lastHeartRateAt < FRESH_HR_MS }

    companion object {
        const val ONLINE_MS = 15_000L
        const val FRESH_HR_MS = 12_000L
    }
}

/** Comunicación con la app del Galaxy Watch por la Wearable Data Layer API. */
class WatchLink(context: Context, private val scope: CoroutineScope) : MessageClient.OnMessageReceivedListener {

    private val app = context.applicationContext
    private val messageClient = Wearable.getMessageClient(app)
    private val capabilityClient = Wearable.getCapabilityClient(app)

    private val _state = MutableStateFlow(WatchState())
    val state: StateFlow<WatchState> = _state.asStateFlow()

    private var nodeIds: List<String> = emptyList()

    fun start() {
        messageClient.addListener(this)
        refresh()
    }

    fun close() {
        messageClient.removeListener(this)
    }

    /** Busca el reloj y le pregunta su estado. */
    fun refresh() {
        scope.launch {
            try {
                val nodes = capabilityClient
                    .getCapability(WearProtocol.CAPABILITY, CapabilityClient.FILTER_REACHABLE)
                    .await()
                    .nodes
                nodeIds = nodes.map { it.id }
                _state.update { it.copy(installed = nodes.isNotEmpty(), watchName = nodes.firstOrNull()?.displayName) }
                if (nodes.isNotEmpty()) send(WearProtocol.PING)
            } catch (e: Exception) {
                // Sin Google Play Services de Wear o sin reloj vinculado.
                Log.i(TAG, "Reloj no disponible: ${e.message}")
                nodeIds = emptyList()
                _state.update { it.copy(installed = false) }
            }
        }
    }

    /** Reinicia los conteos al empezar un entrenamiento. */
    fun resetCounts() = _state.update { it.copy(steps = null, reps = null) }

    fun send(path: String, payload: String = "") {
        val ids = nodeIds
        if (ids.isEmpty()) return
        scope.launch {
            ids.forEach { id ->
                runCatching { messageClient.sendMessage(id, path, payload.toByteArray()).await() }
                    .onFailure { Log.w(TAG, "No se pudo enviar $path", it) }
            }
        }
    }

    /** Se llama cuando el usuario pulsa el botón inferior del reloj durante un entrenamiento. */
    var onTogglePause: (() -> Unit)? = null

    override fun onMessageReceived(event: MessageEvent) {
        val now = SystemClock.elapsedRealtime()
        when (event.path) {
            WearProtocol.TOGGLE_PAUSE -> scope.launch(Dispatchers.Main) { onTogglePause?.invoke() }
            WearProtocol.STATUS -> {
                val parts = String(event.data).split("|", limit = 2)
                val status = runCatching { WatchStatus.valueOf(parts[0]) }.getOrNull() ?: return
                if (event.sourceNodeId !in nodeIds) nodeIds = nodeIds + event.sourceNodeId
                _state.update {
                    it.copy(installed = true, status = status, message = parts.getOrNull(1), lastStatusAt = now)
                }
            }
            WearProtocol.METRICS -> {
                val (hr, steps, reps) = WearProtocol.decodeMetrics(event.data)
                _state.update {
                    it.copy(
                        heartRate = hr ?: it.heartRate,
                        lastHeartRateAt = if (hr != null) now else it.lastHeartRateAt,
                        steps = steps ?: it.steps,
                        reps = reps ?: it.reps,
                        lastStatusAt = now,
                    )
                }
            }
        }
    }

    private companion object {
        const val TAG = "WatchLink"
    }
}

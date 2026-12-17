package com.saltacuerda.app.data

import android.content.Context
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class SessionRecord(
    val startedAtMs: Long,
    /** Tiempo activo (salto + descansos), sin la preparación. */
    val activeSec: Int,
    val jumpSec: Int,
    val kcal: Int,
    val intensity: String,
    val blocksCompleted: Int,
    val totalBlocks: Int,
    val avgHeartRate: Int? = null,
    val maxHeartRate: Int? = null,
    val steps: Long? = null,
    val jumps: Long? = null,
    /** Fracción de calorías calculadas con ritmo cardiaco (0–1). */
    val heartRateShare: Double = 0.0,
    /** Pulso cada [HR_SAMPLE_SEC] s de tiempo activo; 0 = sin dato. Vacío en sesiones antiguas. */
    val hrSamples: List<Int> = emptyList(),
    /** Segundos en cada zona de pulso: índice 0 = reposo, 1–5 = zonas. Vacío si no hubo pulso. */
    val zoneSec: List<Int> = emptyList(),
) {
    companion object {
        const val HR_SAMPLE_SEC = 5
    }
}

/** Historial de entrenamientos en un archivo JSON local. */
class HistoryRepository(context: Context, private val scope: CoroutineScope) {

    private val file = File(context.filesDir, "historial.json")
    private val mutex = Mutex()
    private val _sessions = MutableStateFlow<List<SessionRecord>>(emptyList())
    /** Más reciente primero. */
    val sessions: StateFlow<List<SessionRecord>> = _sessions.asStateFlow()

    init {
        scope.launch(Dispatchers.IO) {
            mutex.withLock { _sessions.value = read() }
        }
    }

    fun add(record: SessionRecord) {
        scope.launch(Dispatchers.IO) {
            mutex.withLock {
                val updated = (listOf(record) + _sessions.value).take(MAX_SESSIONS)
                _sessions.value = updated
                write(updated)
            }
        }
    }

    fun delete(startedAtMs: Long) {
        scope.launch(Dispatchers.IO) {
            mutex.withLock {
                val updated = _sessions.value.filterNot { it.startedAtMs == startedAtMs }
                _sessions.value = updated
                write(updated)
            }
        }
    }

    private fun read(): List<SessionRecord> = readFile(file)

    private fun write(list: List<SessionRecord>) {
        val arr = JSONArray()
        list.forEach { arr.put(it.toJson()) }
        val tmp = File(file.parentFile, "${file.name}.tmp")
        tmp.writeText(arr.toString())
        tmp.renameTo(file)
    }

    private fun SessionRecord.toJson() = JSONObject().apply {
        if (hrSamples.isNotEmpty()) put("hrSamples", JSONArray(hrSamples))
        if (zoneSec.isNotEmpty()) put("zoneSec", JSONArray(zoneSec))
        put("startedAtMs", startedAtMs)
        put("activeSec", activeSec)
        put("jumpSec", jumpSec)
        put("kcal", kcal)
        put("intensity", intensity)
        put("blocksCompleted", blocksCompleted)
        put("totalBlocks", totalBlocks)
        avgHeartRate?.let { put("avgHeartRate", it) }
        maxHeartRate?.let { put("maxHeartRate", it) }
        steps?.let { put("steps", it) }
        jumps?.let { put("jumps", it) }
        put("heartRateShare", heartRateShare)
    }

    companion object {
        private const val TAG = "HistoryRepository"
        private const val MAX_SESSIONS = 500

        /** Lectura directa (p. ej. desde el aviso semanal, sin la app abierta). */
        fun readAll(context: Context): List<SessionRecord> = readFile(File(context.filesDir, "historial.json"))

        private fun readFile(file: File): List<SessionRecord> = try {
            if (!file.exists()) emptyList()
            else JSONArray(file.readText()).let { arr -> List(arr.length()) { arr.getJSONObject(it).toRecord() } }
        } catch (e: Exception) {
            Log.w(TAG, "Historial ilegible; se empieza vacío", e)
            emptyList()
        }

        private fun JSONArray?.ints(): List<Int> = if (this == null) emptyList() else List(length()) { optInt(it) }

        private fun JSONObject.toRecord() = SessionRecord(
        startedAtMs = getLong("startedAtMs"),
        activeSec = getInt("activeSec"),
        jumpSec = getInt("jumpSec"),
        kcal = getInt("kcal"),
        intensity = optString("intensity"),
        blocksCompleted = optInt("blocksCompleted"),
        totalBlocks = optInt("totalBlocks"),
        avgHeartRate = if (has("avgHeartRate")) getInt("avgHeartRate") else null,
        maxHeartRate = if (has("maxHeartRate")) getInt("maxHeartRate") else null,
        steps = if (has("steps")) getLong("steps") else null,
        jumps = if (has("jumps")) getLong("jumps") else null,
        heartRateShare = optDouble("heartRateShare", 0.0),
        hrSamples = optJSONArray("hrSamples").ints(),
        zoneSec = optJSONArray("zoneSec").ints(),
    )
    }
}

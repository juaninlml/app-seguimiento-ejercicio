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
)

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

    private fun read(): List<SessionRecord> = try {
        if (!file.exists()) emptyList()
        else JSONArray(file.readText()).let { arr -> List(arr.length()) { arr.getJSONObject(it).toRecord() } }
    } catch (e: Exception) {
        Log.w(TAG, "Historial ilegible; se empieza vacío", e)
        emptyList()
    }

    private fun write(list: List<SessionRecord>) {
        val arr = JSONArray()
        list.forEach { arr.put(it.toJson()) }
        val tmp = File(file.parentFile, "${file.name}.tmp")
        tmp.writeText(arr.toString())
        tmp.renameTo(file)
    }

    private fun SessionRecord.toJson() = JSONObject().apply {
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
    )

    private companion object {
        const val TAG = "HistoryRepository"
        const val MAX_SESSIONS = 500
    }
}

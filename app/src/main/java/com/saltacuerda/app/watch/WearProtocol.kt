package com.saltacuerda.app.watch

/**
 * Mensajes entre teléfono y reloj (Wearable MessageClient).
 * Mantener idéntico a wear/src/main/java/com/saltacuerda/app/wear/WearProtocol.kt.
 */
object WearProtocol {
    const val CAPABILITY = "saltacuerda_watch"

    // Teléfono → reloj
    const val START = "/saltacuerda/start"
    const val PAUSE = "/saltacuerda/pause"
    const val RESUME = "/saltacuerda/resume"
    const val STOP = "/saltacuerda/stop"
    /** Payload: "TIPO|bloque|totalBloques|segundosRestantes", TIPO = PREP, JUMP o REST. */
    const val PHASE = "/saltacuerda/phase"
    const val PING = "/saltacuerda/ping"

    // Reloj → teléfono
    /** Payload: nombre de [WatchStatus] y, opcionalmente, "|mensaje". */
    const val STATUS = "/saltacuerda/status"
    /** Payload: "fc|pasos|saltos" (vacío si no hay dato). */
    const val METRICS = "/saltacuerda/metrics"
    /** Botón inferior del reloj: pide al teléfono pausar o continuar (el teléfono decide y responde con PAUSE/RESUME). */
    const val TOGGLE_PAUSE = "/saltacuerda/toggle_pause"

    fun encodeMetrics(hr: Int?, steps: Long?, reps: Long?): ByteArray =
        listOf(hr, steps, reps).joinToString("|") { it?.toString() ?: "" }.toByteArray()

    fun decodeMetrics(bytes: ByteArray): Triple<Int?, Long?, Long?> {
        val p = String(bytes).split("|")
        return Triple(p.getOrNull(0)?.toIntOrNull(), p.getOrNull(1)?.toLongOrNull(), p.getOrNull(2)?.toLongOrNull())
    }
}

enum class WatchStatus { PREPARING, READY, RUNNING, PAUSED, ENDED, ERROR }

package com.saltacuerda.app.domain

import kotlin.math.min

/**
 * @param jumpMinutes tiempo total de salto (sin contar los descansos).
 * @param blockMinutes cada cuánto se descansa.
 * @param restSeconds duración de cada descanso.
 */
data class WorkoutConfig(
    val jumpMinutes: Int = 20,
    val blockMinutes: Int = 5,
    val restSeconds: Int = 60,
    val intensity: Intensity = Intensity.MODERATE,
)

enum class SegmentType { PREP, JUMP, REST }

data class Segment(
    val type: SegmentType,
    val startSec: Int,
    val durationSec: Int,
    /** Bloque de salto al que pertenece (en REST, el bloque que acaba de terminar). */
    val block: Int,
) {
    val endSec: Int get() = startSec + durationSec
}

/** Avisos de voz programados en un segundo concreto del entrenamiento. */
sealed interface Cue {
    val atSec: Int

    data class Prepare(override val atSec: Int) : Cue
    data class Countdown(override val atSec: Int, val n: Int) : Cue
    data class BlockStart(override val atSec: Int, val block: Int, val totalBlocks: Int) : Cue
    data class OneMinuteLeft(override val atSec: Int) : Cue
    data class RestStart(override val atSec: Int, val restSec: Int, val nextBlock: Int, val totalBlocks: Int) : Cue
    data class TenSecondsLeft(override val atSec: Int) : Cue
    data class Finished(override val atSec: Int) : Cue
}

class WorkoutPlan(val config: WorkoutConfig) {

    val segments: List<Segment>
    val totalBlocks: Int
    val totalSec: Int
    val cues: List<Cue>

    init {
        require(config.jumpMinutes > 0 && config.blockMinutes > 0 && config.restSeconds >= 0)
        val list = mutableListOf(Segment(SegmentType.PREP, 0, PREP_SEC, 0))
        var t = PREP_SEC
        var remaining = config.jumpMinutes * 60
        var block = 1
        while (remaining > 0) {
            val d = min(config.blockMinutes * 60, remaining)
            list += Segment(SegmentType.JUMP, t, d, block)
            t += d
            remaining -= d
            if (remaining > 0 && config.restSeconds > 0) {
                list += Segment(SegmentType.REST, t, config.restSeconds, block)
                t += config.restSeconds
            }
            if (remaining > 0) block++
        }
        segments = list
        totalBlocks = block
        totalSec = t
        cues = buildCues()
    }

    /** Segmento en curso; null cuando el entrenamiento terminó. */
    fun segmentAt(sec: Double): Segment? =
        if (sec >= totalSec) null else segments.last { it.startSec <= sec }

    fun secondsOf(type: SegmentType, untilSec: Double): Double =
        segments.filter { it.type == type }.sumOf { s ->
            (min(untilSec, s.endSec.toDouble()) - s.startSec).coerceIn(0.0, s.durationSec.toDouble())
        }

    fun kcalUntil(profile: UserProfile, sec: Double): Double =
        Calories.kcal(profile, config.intensity.met, secondsOf(SegmentType.JUMP, sec)) +
            Calories.kcal(profile, Calories.REST_MET, secondsOf(SegmentType.REST, sec))

    fun estimatedKcal(profile: UserProfile): Double = kcalUntil(profile, totalSec.toDouble())

    private fun buildCues(): List<Cue> {
        val out = mutableListOf<Cue>()
        for ((i, s) in segments.withIndex()) {
            val next = segments.getOrNull(i + 1)
            when (s.type) {
                SegmentType.PREP -> out += Cue.Prepare(s.startSec)
                SegmentType.JUMP -> {
                    out += Cue.BlockStart(s.startSec, s.block, totalBlocks)
                    if (s.durationSec >= 120) out += Cue.OneMinuteLeft(s.endSec - 60)
                }
                SegmentType.REST -> {
                    out += Cue.RestStart(s.startSec, s.durationSec, s.block + 1, totalBlocks)
                    if (s.durationSec > 15) out += Cue.TenSecondsLeft(s.endSec - 10)
                }
            }
            // Cuenta regresiva antes de empezar a saltar.
            if (next?.type == SegmentType.JUMP && s.durationSec > 3) {
                for (n in 3 downTo 1) out += Cue.Countdown(s.endSec - n, n)
            }
        }
        out += Cue.Finished(totalSec)
        return out.sortedBy { it.atSec }
    }

    companion object {
        const val PREP_SEC = 10
    }
}

fun Cue.speech(kcalSoFar: Int): String = when (this) {
    is Cue.Prepare -> "Prepárate. Empezamos en ${WorkoutPlan.PREP_SEC} segundos."
    is Cue.Countdown -> "$n"
    is Cue.BlockStart -> "¡A saltar! Bloque $block de $totalBlocks."
    is Cue.OneMinuteLeft -> "Queda un minuto para el descanso."
    is Cue.RestStart ->
        "Descanso de ${durationText(restSec)}. Llevas $kcalSoFar calorías. " +
            "Sigue el bloque $nextBlock de $totalBlocks."
    is Cue.TenSecondsLeft -> "Diez segundos."
    is Cue.Finished -> "¡Entrenamiento terminado! Quemaste $kcalSoFar calorías. Buen trabajo."
}

fun durationText(sec: Int): String {
    val m = sec / 60
    val s = sec % 60
    val mins = when (m) { 0 -> ""; 1 -> "1 minuto"; else -> "$m minutos" }
    val secs = if (s == 0) "" else "$s segundos"
    return listOf(mins, secs).filter { it.isNotEmpty() }.joinToString(" y ")
}

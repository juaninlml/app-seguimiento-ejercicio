package com.saltacuerda.app.domain

import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Acumula calorías y ritmo cardiaco durante la sesión.
 * Con FC válida usa Keytel; si no hay FC (o está fuera de rango) usa el MET de la fase.
 */
class SessionMeter(private val profile: UserProfile, private val intensity: Intensity) {

    var kcal = 0.0
        private set
    private var countedSec = 0.0
    private var hrBasedSec = 0.0
    private var hrWeighted = 0.0
    private var hrSec = 0.0
    var maxHeartRate: Int? = null
        private set

    fun add(type: SegmentType, seconds: Double, heartRate: Int?) {
        if (type == SegmentType.PREP || seconds <= 0.0) return
        val met = if (type == SegmentType.JUMP) intensity.met else Calories.REST_MET
        val fromHr = heartRate?.let { Calories.keytelKcalPerMinute(profile, it) }
        kcal += (fromHr ?: Calories.kcalPerMinute(profile, met)) * seconds / 60.0
        countedSec += seconds
        if (fromHr != null) hrBasedSec += seconds
        if (heartRate != null) {
            hrWeighted += heartRate * seconds
            hrSec += seconds
            maxHeartRate = max(maxHeartRate ?: 0, heartRate)
        }
    }

    val averageHeartRate: Int?
        get() = if (hrSec > 0) (hrWeighted / hrSec).roundToInt() else null

    /** Fracción del tiempo cuyas calorías se calcularon con el ritmo cardiaco (0–1). */
    val heartRateShare: Double
        get() = if (countedSec > 0) hrBasedSec / countedSec else 0.0
}

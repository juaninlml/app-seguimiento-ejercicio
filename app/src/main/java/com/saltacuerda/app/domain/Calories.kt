package com.saltacuerda.app.domain

enum class Sex { MALE, FEMALE }

data class UserProfile(
    val ageYears: Int,
    val sex: Sex,
    val weightKg: Double,
    val heightCm: Double,
)

/**
 * Intensidad del salto con su valor MET del Compendium of Physical Activities (2011):
 * 15560 (<100 saltos/min), 15552 (100–120) y 15551 (120–160).
 */
enum class Intensity(val label: String, val met: Double, val pace: String) {
    LIGHT("Suave", 8.8, "menos de 100 saltos/min"),
    MODERATE("Moderada", 11.8, "100–120 saltos/min"),
    FAST("Rápida", 12.3, "120–160 saltos/min"),
}

object Calories {
    /** MET de estar de pie recuperando el aliento durante el descanso. */
    const val REST_MET = 1.5

    /** Metabolismo basal (kcal/día) con la ecuación de Mifflin-St Jeor. */
    fun bmrKcalPerDay(p: UserProfile): Double {
        val base = 10.0 * p.weightKg + 6.25 * p.heightCm - 5.0 * p.ageYears
        return base + if (p.sex == Sex.MALE) 5.0 else -161.0
    }

    /**
     * kcal/min = gasto de la actividad por encima del reposo + metabolismo basal propio.
     *
     * El MET supone un reposo estándar de 3.5 ml O2/kg/min. Separamos la parte de la
     * actividad, (MET − 1) × 3.5 × peso / 200, y le sumamos el basal real de la persona,
     * de modo que edad, altura y sexo también cuentan.
     */
    fun kcalPerMinute(p: UserProfile, met: Double): Double {
        val activity = (met - 1.0).coerceAtLeast(0.0) * 3.5 * p.weightKg / 200.0
        return activity + bmrKcalPerDay(p) / 1440.0
    }

    fun kcal(p: UserProfile, met: Double, seconds: Double): Double =
        kcalPerMinute(p, met) * seconds / 60.0

    /** Rango de FC en el que se usa la fórmula de Keytel; fuera de él se usa el MET. */
    val KEYTEL_HR_RANGE = 90..200

    /**
     * kcal/min a partir del ritmo cardiaco (Keytel et al., 2005).
     * Devuelve null si la FC está fuera del rango en que la fórmula es fiable.
     */
    fun keytelKcalPerMinute(p: UserProfile, heartRate: Int): Double? {
        if (heartRate !in KEYTEL_HR_RANGE) return null
        val kj = when (p.sex) {
            Sex.MALE -> -55.0969 + 0.6309 * heartRate + 0.1988 * p.weightKg + 0.2017 * p.ageYears
            Sex.FEMALE -> -20.4022 + 0.4472 * heartRate - 0.1263 * p.weightKg + 0.0740 * p.ageYears
        }
        return (kj / 4.184).coerceAtLeast(0.0)
    }

    /** FC máxima estimada (Tanaka): 208 − 0.7 × edad. */
    fun maxHeartRate(p: UserProfile): Int = (208 - 0.7 * p.ageYears).toInt()
}

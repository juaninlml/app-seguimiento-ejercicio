package com.saltacuerda.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CaloriesTest {

    private val man = UserProfile(ageYears = 30, sex = Sex.MALE, weightKg = 75.0, heightCm = 175.0)
    private val woman = man.copy(sex = Sex.FEMALE)

    @Test
    fun bmrMifflinStJeor() {
        // 10·75 + 6.25·175 − 5·30 + 5
        assertEquals(1698.75, Calories.bmrKcalPerDay(man), 1e-9)
        assertEquals(1698.75 - 166, Calories.bmrKcalPerDay(woman), 1e-9)
    }

    @Test
    fun kcalPerMinuteModerateJump() {
        // (11.8 − 1)·3.5·75/200 + 1698.75/1440
        val expected = 14.175 + 1698.75 / 1440.0
        assertEquals(expected, Calories.kcalPerMinute(man, Intensity.MODERATE.met), 1e-9)
    }

    @Test
    fun twentyMinutesScaleLinearly() {
        val perMin = Calories.kcalPerMinute(man, Intensity.FAST.met)
        assertEquals(perMin * 20, Calories.kcal(man, Intensity.FAST.met, 20 * 60.0), 1e-9)
    }

    @Test
    fun keytelFromHeartRate() {
        // Hombre: (−55.0969 + 0.6309·150 + 0.1988·75 + 0.2017·30) / 4.184
        val expected = (-55.0969 + 0.6309 * 150 + 0.1988 * 75 + 0.2017 * 30) / 4.184
        assertEquals(expected, Calories.keytelKcalPerMinute(man, 150)!!, 1e-9)
        val expectedWoman = (-20.4022 + 0.4472 * 150 - 0.1263 * 75 + 0.0740 * 30) / 4.184
        assertEquals(expectedWoman, Calories.keytelKcalPerMinute(woman, 150)!!, 1e-9)
    }

    @Test
    fun keytelOutsideRangeFallsBack() {
        assertEquals(null, Calories.keytelKcalPerMinute(man, 70))
        assertEquals(null, Calories.keytelKcalPerMinute(man, 230))
    }

    @Test
    fun tanakaMaxHeartRate() {
        assertEquals(187, Calories.maxHeartRate(man))
    }

    @Test
    fun heavierAndFasterBurnsMore() {
        val heavier = man.copy(weightKg = 90.0)
        assertTrue(Calories.kcalPerMinute(heavier, 11.8) > Calories.kcalPerMinute(man, 11.8))
        assertTrue(Calories.kcalPerMinute(man, Intensity.FAST.met) > Calories.kcalPerMinute(man, Intensity.LIGHT.met))
    }
}

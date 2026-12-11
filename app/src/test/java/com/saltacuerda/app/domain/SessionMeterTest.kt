package com.saltacuerda.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SessionMeterTest {

    private val profile = UserProfile(30, Sex.MALE, 75.0, 175.0)

    @Test
    fun withoutHeartRateUsesMet() {
        val m = SessionMeter(profile, Intensity.MODERATE)
        m.add(SegmentType.PREP, 10.0, null)
        m.add(SegmentType.JUMP, 60.0, null)
        m.add(SegmentType.REST, 30.0, null)
        val expected = Calories.kcal(profile, Intensity.MODERATE.met, 60.0) +
            Calories.kcal(profile, Calories.REST_MET, 30.0)
        assertEquals(expected, m.kcal, 1e-9)
        assertEquals(0.0, m.heartRateShare, 1e-9)
        assertNull(m.averageHeartRate)
    }

    @Test
    fun withHeartRateUsesKeytelAndTracksStats() {
        val m = SessionMeter(profile, Intensity.MODERATE)
        m.add(SegmentType.JUMP, 60.0, 140)
        m.add(SegmentType.JUMP, 60.0, 160)
        val expected = Calories.keytelKcalPerMinute(profile, 140)!! + Calories.keytelKcalPerMinute(profile, 160)!!
        assertEquals(expected, m.kcal, 1e-9)
        assertEquals(150, m.averageHeartRate)
        assertEquals(160, m.maxHeartRate)
        assertEquals(1.0, m.heartRateShare, 1e-9)
    }

    @Test
    fun lowHeartRateFallsBackToMetButCountsForAverage() {
        val m = SessionMeter(profile, Intensity.MODERATE)
        m.add(SegmentType.REST, 60.0, 80)
        assertEquals(Calories.kcal(profile, Calories.REST_MET, 60.0), m.kcal, 1e-9)
        assertEquals(80, m.averageHeartRate)
        assertEquals(0.0, m.heartRateShare, 1e-9)
    }
}

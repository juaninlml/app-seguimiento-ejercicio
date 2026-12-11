package com.saltacuerda.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkoutPlanTest {

    private val prep = WorkoutPlan.PREP_SEC

    @Test
    fun twentyMinutesInFiveMinuteBlocks() {
        val plan = WorkoutPlan(WorkoutConfig(jumpMinutes = 20, blockMinutes = 5, restSeconds = 60))
        assertEquals(4, plan.totalBlocks)
        val types = plan.segments.map { it.type }
        assertEquals(
            listOf(
                SegmentType.PREP,
                SegmentType.JUMP, SegmentType.REST,
                SegmentType.JUMP, SegmentType.REST,
                SegmentType.JUMP, SegmentType.REST,
                SegmentType.JUMP,
            ),
            types,
        )
        assertEquals(prep + 20 * 60 + 3 * 60, plan.totalSec)
    }

    @Test
    fun lastBlockCanBeShorter() {
        val plan = WorkoutPlan(WorkoutConfig(jumpMinutes = 12, blockMinutes = 5, restSeconds = 30))
        val jumps = plan.segments.filter { it.type == SegmentType.JUMP }.map { it.durationSec }
        assertEquals(listOf(300, 300, 120), jumps)
    }

    @Test
    fun noRestMeansNoRestSegments() {
        val plan = WorkoutPlan(WorkoutConfig(jumpMinutes = 10, blockMinutes = 5, restSeconds = 0))
        assertTrue(plan.segments.none { it.type == SegmentType.REST })
        assertEquals(2, plan.totalBlocks)
    }

    @Test
    fun segmentLookup() {
        val plan = WorkoutPlan(WorkoutConfig(jumpMinutes = 10, blockMinutes = 5, restSeconds = 60))
        assertEquals(SegmentType.PREP, plan.segmentAt(0.0)?.type)
        assertEquals(SegmentType.JUMP, plan.segmentAt(prep + 10.0)?.type)
        assertEquals(SegmentType.REST, plan.segmentAt(prep + 300.0)?.type)
        assertEquals(2, plan.segmentAt(prep + 361.0)?.block)
        assertNull(plan.segmentAt(plan.totalSec.toDouble()))
    }

    @Test
    fun restAnnouncedEveryFiveMinutesWithCountdownBeforeJumping() {
        val plan = WorkoutPlan(WorkoutConfig(jumpMinutes = 15, blockMinutes = 5, restSeconds = 45))
        val rests = plan.cues.filterIsInstance<Cue.RestStart>().map { it.atSec }
        assertEquals(listOf(prep + 300, prep + 645), rests)
        val countdown = plan.cues.filterIsInstance<Cue.Countdown>().map { it.atSec to it.n }
        // Antes del bloque 1 (tras la preparación) y antes de los bloques 2 y 3.
        assertEquals(
            listOf(prep - 3 to 3, prep - 2 to 2, prep - 1 to 1),
            countdown.take(3),
        )
        assertEquals(9, countdown.size)
        assertTrue(plan.cues.last() is Cue.Finished)
    }

    @Test
    fun caloriesOnlyCountJumpAndRestTime() {
        val profile = UserProfile(30, Sex.MALE, 75.0, 175.0)
        val plan = WorkoutPlan(WorkoutConfig(jumpMinutes = 10, blockMinutes = 5, restSeconds = 60))
        assertEquals(0.0, plan.kcalUntil(profile, prep.toDouble()), 1e-9)
        val expected = Calories.kcal(profile, Intensity.MODERATE.met, 600.0) +
            Calories.kcal(profile, Calories.REST_MET, 60.0)
        assertEquals(expected, plan.estimatedKcal(profile), 1e-9)
    }

    @Test
    fun durationTextInSpanish() {
        assertEquals("1 minuto", durationText(60))
        assertEquals("45 segundos", durationText(45))
        assertEquals("2 minutos y 30 segundos", durationText(150))
    }
}

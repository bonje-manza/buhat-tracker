package com.buhat.tracker.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class WorkoutSummaryTest {

    private fun set(
        id: String,
        weight: Double,
        reps: Int,
        type: SetType = SetType.WORKING,
        side: SetSide? = null,
    ) = LoggedSetRecord(
        id = id,
        setType = type,
        workingIndex = if (type == SetType.WARMUP) null else 1,
        weightKg = weight,
        reps = reps,
        rir = null,
        completedAt = 0L,
        side = side,
    )

    private fun exercise(
        id: String,
        vararg sets: LoggedSetRecord,
    ) = HistoryExercise(exerciseId = id, sets = sets.toList())

    /** Section 4.9.6 fixture: 3 exercises, 6 working/failure sets, 61 reps, 1,940 kg. */
    private val fixture = listOf(
        exercise(
            "bench",
            set("bench-warmup", 40.0, 10, SetType.WARMUP),
            set("bench-working", 80.0, 8),
            set("bench-failure", 80.0, 6, SetType.FAILURE),
        ),
        exercise(
            "cable-raise",
            set("cable-left", 10.0, 12, side = SetSide.LEFT),
            set("cable-right", 10.0, 10, side = SetSide.RIGHT),
        ),
        exercise("push-up", set("push-up-working", 0.0, 15)),
        exercise("bench", set("bench-later", 60.0, 10)),
        exercise("calf-raise", set("calf-warmup", 20.0, 5, SetType.WARMUP)),
        exercise("unperformed"),
    )

    @Test
    fun fixtureTotalsMatchTheHandCalculation() {
        val totals = workoutSummaryTotals(fixture)
        assertEquals(3, totals.exerciseCount)
        assertEquals(6, totals.setCount)
        assertEquals(61L, totals.reps)
        assertEquals(1_940.0, totals.volumeKg, 0.0001)
    }

    @Test
    fun repeatedExerciseOccurrencesCountOnceInTheExerciseTotal() {
        val totals = workoutSummaryTotals(
            listOf(
                exercise("bench", set("a", 80.0, 5)),
                exercise("bench", set("b", 60.0, 5)),
            ),
        )
        assertEquals(1, totals.exerciseCount)
        assertEquals(2, totals.setCount)
    }

    @Test
    fun emptyAndWarmupOnlyExercisesDoNotCount() {
        val totals = workoutSummaryTotals(
            listOf(
                exercise("empty"),
                exercise("warmup-only", set("w", 40.0, 10, SetType.WARMUP)),
            ),
        )
        assertEquals(0, totals.exerciseCount)
        assertEquals(0, totals.setCount)
        assertEquals(0L, totals.reps)
        assertEquals(0.0, totals.volumeKg, 0.0001)
    }

    @Test
    fun zeroWeightAndZeroRepSetsStillCount() {
        val totals = workoutSummaryTotals(
            listOf(
                exercise(
                    "push-up",
                    set("zero-weight", 0.0, 20),
                    set("zero-reps", 50.0, 0),
                ),
            ),
        )
        assertEquals(1, totals.exerciseCount)
        assertEquals(2, totals.setCount)
        assertEquals(20L, totals.reps)
        assertEquals(0.0, totals.volumeKg, 0.0001)
    }

    @Test
    fun bothSidesCountOnceEachWithoutAMultiplier() {
        val totals = workoutSummaryTotals(
            listOf(
                exercise(
                    "cable",
                    set("left", 10.0, 12, side = SetSide.LEFT),
                    set("right", 10.0, 8, side = SetSide.RIGHT),
                ),
            ),
        )
        assertEquals(2, totals.setCount)
        assertEquals(20L, totals.reps)
        assertEquals(200.0, totals.volumeKg, 0.0001)
    }
}

package com.buhat.tracker.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WarmupsTest {
    @Test
    fun kilogramsAtFortySixtyAndEightyPercent() {
        assertEquals(
            listOf(WarmupStep(40.0, 8), WarmupStep(60.0, 5), WarmupStep(80.0, 3)),
            warmupRamp(100.0, 2.5, WeightUnit.KG),
        )
    }

    @Test
    fun poundsRoundBeforeConversionToStorage() {
        // 54, 81 and 108 lb to the nearest 5 lb.
        val steps = warmupRamp(lbToKg(135.0), 5.0, WeightUnit.LB)
        assertEquals(listOf(8, 5, 3), steps.map { it.reps })
        assertEquals(55.0, kgToLb(steps[0].weightKg), 1e-9)
        assertEquals(80.0, kgToLb(steps[1].weightKg), 1e-9)
        assertEquals(110.0, kgToLb(steps[2].weightKg), 1e-9)
    }

    @Test
    fun targetIncrementInPoundsKeepsHalfStepsExact() {
        // 107.5 + 5 = 112.5 lb. 60% is 67.5 lb, halfway between 65 and 70.
        val target = lbToKg(107.5) + lbToKg(5.0)
        val steps = warmupRamp(target, 5.0, WeightUnit.LB)
        assertEquals(70.0, kgToLb(steps[1].weightKg), 1e-9)
    }

    @Test
    fun targetIncrementInPoundsCannotAdmitTheWorkingLoad() {
        // 130 + 5 = 135 lb. Rounded steps are 0, 135 and 135.
        assertTrue(warmupRamp(lbToKg(130.0) + lbToKg(5.0), 135.0, WeightUnit.LB).isEmpty())
    }

    @Test
    fun tiesRoundUpAndOnlyFirstDuplicateSurvives() {
        // 5, 7.5, 10 → 5, 10, 10. The 5-rep step wins.
        assertEquals(
            listOf(WarmupStep(5.0, 8), WarmupStep(10.0, 5)),
            warmupRamp(12.5, 5.0, WeightUnit.KG),
        )
        // 0.15 is exactly halfway between 0.1 and 0.2.
        assertEquals(0.2, warmupRamp(0.375, 0.1, WeightUnit.KG).first().weightKg, 0.0)
    }

    @Test
    fun skipsZeroAndLoadsAtOrAboveWorkingWeight() {
        assertTrue(warmupRamp(10.0, 10.0, WeightUnit.KG).isEmpty())
        assertTrue(warmupRamp(9.0, 10.0, WeightUnit.KG).isEmpty())
        assertEquals(listOf(WarmupStep(5.0, 8)), warmupRamp(10.0, 5.0, WeightUnit.KG))
    }

    @Test
    fun rejectsBadWeightsAndStepsButAllowsTheStorageLimit() {
        for (bad in listOf(0.0, -1.0, Double.NaN, Double.POSITIVE_INFINITY)) {
            assertTrue(warmupRamp(bad, 2.5, WeightUnit.KG).isEmpty())
            assertTrue(warmupRamp(100.0, bad, WeightUnit.KG).isEmpty())
        }
        assertTrue(warmupRamp(1000.01, 5.0, WeightUnit.LB).isEmpty())
        assertEquals(800.0, warmupRamp(1000.0, 2.5, WeightUnit.KG).last().weightKg, 0.0)
    }

    @Test
    fun mergesOccurrencesInCompletionOrderKeepingDistinctRepeatedLoadsAndCompatibleSides() {
        val first = LoggedSetRecord("1", SetType.WARMUP, null, 20.0, 10, null, 1)
        val second = first.copy(id = "2", completedAt = 2)
        val left = first.copy(id = "3", side = SetSide.LEFT, rir = 4, completedAt = 3)
        val right = left.copy(id = "4", side = SetSide.RIGHT, completedAt = 4)
        val history = HistorySession("session", "push", 10, listOf(
            HistoryExercise("bench", listOf(second, right, first.copy(id = "work", setType = SetType.WORKING))),
            HistoryExercise("other", listOf(first.copy(id = "other"))),
            HistoryExercise("bench", listOf(first, left, second)),
        ))
        assertEquals(listOf(first, second), historicalWarmups(history, "bench", false))
        assertEquals(listOf(left, right), historicalWarmups(history, "bench", true))
    }
}

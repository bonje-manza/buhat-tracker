package com.buhat.tracker.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProgressionTest {

    private fun set(
        id: String,
        type: SetType = SetType.WORKING,
        index: Int? = 1,
        weight: Double = 80.0,
        reps: Int = 10,
        at: Long = 0L,
        side: SetSide? = null,
    ) = LoggedSetRecord(
        id = id,
        setType = type,
        workingIndex = index,
        weightKg = weight,
        reps = reps,
        rir = 2,
        completedAt = at,
        side = side,
    )

    private fun session(
        id: String,
        template: String = "template-a",
        finishedAt: Long,
        sets: List<LoggedSetRecord>,
        exerciseId: String = "squat",
    ) = HistorySession(
        id = id,
        templateIdSnapshot = template,
        finishedAt = finishedAt,
        exercises = listOf(HistoryExercise(exerciseId, sets)),
    )

    @Test
    fun warmupsAreSkippedAndFailureCountsWhenNumberingWorkingSets() {
        val sets = listOf(
            set("warmup", SetType.WARMUP, index = null, at = 1),
            set("working", SetType.WORKING, index = 1, at = 2),
            set("failure", SetType.FAILURE, index = 2, at = 3),
            set("warmup-2", SetType.WARMUP, index = null, at = 4),
        )

        val numbered = numberWorkingSets(sets)

        assertEquals(listOf("working", "failure"), numbered.map { it.set.id })
        assertEquals(listOf(1, 2), numbered.map { it.position })
    }

    @Test
    fun perPositionTargetsFollowDoubleProgression() {
        val source = session(
            id = "previous",
            finishedAt = 100,
            sets = listOf(
                set("p1", index = 1, reps = 10, at = 1),
                set("p2", index = 2, reps = 9, at = 2),
                set("p3", index = 3, reps = 8, at = 3),
            ),
        )

        val targets = (1..3).map { position ->
            nextTarget(
                sourceSetForPosition(listOf(source), "squat", position, PreviousSetSource.ANY_WORKOUT, ""),
                repMin = 6,
                repMax = 10,
            )
        }

        assertEquals(82.5, targets[0].weightKg!!, 0.0)
        assertEquals(6, targets[0].reps)
        assertEquals(80.0, targets[1].weightKg!!, 0.0)
        assertEquals(10, targets[1].reps)
        assertEquals(80.0, targets[2].weightKg!!, 0.0)
        assertEquals(9, targets[2].reps)
    }

    @Test
    fun progressMarksOnlyTheFieldsThatImprovedSince80KgForTen() {
        val previous = listOf(set("previous"))
        fun progress(kg: Double, reps: Int) =
            compareWorkingSets(previous, listOf(set("today", weight = kg, reps = reps)))["today"]

        assertEquals(SetProgress(true, false), progress(82.5, 6))
        assertEquals(SetProgress(false, true), progress(80.0, 11))
        assertEquals(SetProgress(true, true), progress(82.5, 11))
        assertEquals(SetProgress(false, false), progress(75.0, 12))
        assertEquals(SetProgress(false, false), progress(82.5, 0))
    }

    @Test
    fun progressMatchesExactWorkingPositionsPerSideWithoutBorrowingTheLastSet() {
        val previous = listOf(
            set("warm", SetType.WARMUP, index = null, weight = 20.0, side = SetSide.LEFT),
            set("l1", side = SetSide.LEFT, at = 1),
            set("r1", index = 2, weight = 40.0, side = SetSide.RIGHT, at = 2),
            set("l2", SetType.FAILURE, index = 3, reps = 9, side = SetSide.LEFT, at = 3),
        )
        val current = listOf(
            set("warmup", SetType.WARMUP, index = null, weight = 100.0, side = SetSide.LEFT),
            set("right", weight = 42.5, reps = 6, side = SetSide.RIGHT, at = 1),
            set("left", index = 2, side = SetSide.LEFT, at = 2),
            set("second", SetType.FAILURE, index = 3, side = SetSide.LEFT, at = 3),
            set("extra", index = 4, weight = 90.0, side = SetSide.LEFT, at = 4),
            set("unsided", index = 5, weight = 90.0, at = 5),
        )

        assertEquals(
            mapOf(
                "right" to SetProgress(true, false),
                "left" to SetProgress(false, false),
                "second" to SetProgress(false, true),
            ),
            compareWorkingSets(previous, current),
        )
    }

    @Test
    fun bodyweightAndConvertedLoadsCanEarnRepsWithoutAWeightIncrease() {
        fun progress(before: Double, after: Double) = compareWorkingSets(
            listOf(set("before", weight = before)),
            listOf(set("after", weight = after, reps = 11)),
        )["after"]

        assertEquals(SetProgress(false, true), progress(0.0, 0.0))
        // 80 kg = 176.3696 lb. Differences up to 0.000001 kg are conversion noise.
        assertEquals(SetProgress(false, true), progress(80.0, lbToKg(176.3696)))
        assertEquals(SetProgress(false, true), progress(80.0, 80.000001))
        assertEquals(SetProgress(false, true), progress(80.0, 79.999999))
        assertEquals(SetProgress(true, true), progress(80.0, 80.000002))
    }

    @Test
    fun sameTemplateBorrowsATargetButNeverBorrowsAStallBaseline() {
        val b = session("b", "template-b", 1, listOf(set("b1")))
        val a1 = session("a1", finishedAt = 2, sets = listOf(set("a1")))
        val a2 = session("a2", finishedAt = 3, sets = listOf(set("a2")))
        val same = PreviousSetSource.SAME_TEMPLATE
        val borrowed = sourceSetForPosition(listOf(b), "squat", 1, same, "template-a")

        assertEquals(82.5, nextTarget(borrowed, 6, 10).weightKg!!, 0.0)
        assertEquals(0, consecutiveStalls(listOf(b, a1), "squat", null, same, "template-a"))
        val history = listOf(b, a1, a2)
        assertEquals(1, consecutiveStalls(history, "squat", null, same, "template-a"))
        assertEquals(2, consecutiveStalls(history, "squat", null, PreviousSetSource.ANY_WORKOUT, "template-a"))
    }

    @Test
    fun unmatchedSidesRestartTheBaselineWhileMissingExercisesAndWarmupsAreSkipped() {
        fun visit(at: Long, side: SetSide) = session(
            "$at", finishedAt = at, sets = listOf(set("s$at", side = side)),
        )
        val history = listOf(
            visit(1, SetSide.LEFT),
            visit(2, SetSide.LEFT),
            visit(3, SetSide.RIGHT),
            session("other", finishedAt = 4, sets = listOf(set("bench")), exerciseId = "bench"),
            session("warm", finishedAt = 5, sets = listOf(set("w", SetType.WARMUP, index = null))),
            session("skip", finishedAt = 6, sets = emptyList()),
            visit(7, SetSide.RIGHT),
        )

        assertEquals(1, consecutiveStalls(history, "squat", null, PreviousSetSource.ANY_WORKOUT, "template-a"))
    }

    @Test
    fun oneImprovementAcrossOccurrencesResetsTheWholeExerciseAndDeclinesCountOnce() {
        fun visit(at: Long, reps: Int) = HistorySession(
            "$at", "template-a", at, listOf(
                HistoryExercise("squat", listOf(set("l$at", side = SetSide.LEFT))),
                HistoryExercise("squat", listOf(set("r$at", reps = reps, side = SetSide.RIGHT))),
            ),
        )
        val history = listOf(visit(1, 9), visit(2, 9), visit(3, 10), visit(4, 8), visit(5, 8))
        fun stalls(n: Int) = consecutiveStalls(history.take(n), "squat", null, PreviousSetSource.ANY_WORKOUT, "")

        assertEquals(1, stalls(2))
        assertEquals(0, stalls(3))
        assertEquals(2, stalls(5))
    }

    @Test
    fun missingPositionFallsBackToLastWorkingSet() {
        val source = session(
            id = "previous",
            finishedAt = 100,
            sets = listOf(
                set("p1", index = 1, reps = 9, at = 1),
                set("p2", index = 2, reps = 8, at = 2),
            ),
        )

        val picked = sourceSetForPosition(
            listOf(source), "squat", position = 3, PreviousSetSource.ANY_WORKOUT, "",
        )

        assertEquals("p2", picked!!.id)
    }

    @Test
    fun sameTemplatePrefersTheMatchingTemplate() {
        val anyWorkout = session(
            id = "newer", template = "template-b", finishedAt = 200,
            sets = listOf(set("b1", weight = 100.0, reps = 5, at = 1)),
        )
        val sameTemplate = session(
            id = "older", template = "template-a", finishedAt = 100,
            sets = listOf(set("a1", weight = 80.0, reps = 5, at = 1)),
        )

        val any = sourceSetForPosition(
            listOf(anyWorkout, sameTemplate), "squat", 1, PreviousSetSource.ANY_WORKOUT, "template-a",
        )
        val same = sourceSetForPosition(
            listOf(anyWorkout, sameTemplate), "squat", 1, PreviousSetSource.SAME_TEMPLATE, "template-a",
        )

        assertEquals("b1", any!!.id)
        assertEquals("a1", same!!.id)
    }

    @Test
    fun sameTemplateFallsBackToAnyWorkout() {
        val only = session(
            id = "other", template = "template-b", finishedAt = 200,
            sets = listOf(set("b1", weight = 100.0, reps = 5, at = 1)),
        )

        val picked = sourceSetForPosition(
            listOf(only), "squat", 1, PreviousSetSource.SAME_TEMPLATE, "template-a",
        )

        assertEquals("b1", picked!!.id)
    }

    @Test
    fun newerSessionWinsRegardlessOfInputOrder() {
        val older = session(
            id = "older", finishedAt = 100,
            sets = listOf(set("old", weight = 80.0, at = 1)),
        )
        val newer = session(
            id = "newer", finishedAt = 200,
            sets = listOf(set("new", weight = 90.0, at = 1)),
        )

        val picked = sourceSetForPosition(
            listOf(older, newer), "squat", 1, PreviousSetSource.ANY_WORKOUT, "",
        )

        assertEquals("new", picked!!.id)
    }

    @Test
    fun noHistoryReturnsFirstTimeTarget() {
        val target = nextTarget(null, repMin = 6, repMax = 10)

        assertNull(target.weightKg)
        assertEquals(6, target.reps)
        assertEquals("First time. Set your working weight.", target.message)
    }

    @Test
    fun sourceWithOnlyWarmupsIsFirstTime() {
        val source = session(
            id = "previous", finishedAt = 100,
            sets = listOf(set("w", SetType.WARMUP, index = null, at = 1)),
        )

        val picked = sourceSetForPosition(
            listOf(source), "squat", 1, PreviousSetSource.ANY_WORKOUT, "",
        )

        assertNull(picked)
    }

    @Test
    fun bodyweightNeverAddsWeight() {
        val belowTop = nextTarget(set("b", weight = 0.0, reps = 8), repMin = 6, repMax = 10)
        val atTop = nextTarget(set("c", weight = 0.0, reps = 10), repMin = 6, repMax = 10)

        assertEquals(0.0, belowTop.weightKg!!, 0.0)
        assertEquals(9, belowTop.reps)
        assertEquals("Beat 8 reps.", belowTop.message)
        assertEquals(0.0, atTop.weightKg!!, 0.0)
        assertEquals(10, atTop.reps)
    }

    @Test
    fun topOfRangeAddsWeightAndRestartsAtRepMin() {
        val target = nextTarget(set("top", weight = 80.0, reps = 10), repMin = 6, repMax = 10)

        assertEquals(82.5, target.weightKg!!, 0.0)
        assertEquals(6, target.reps)
        assertEquals("Top of range reached. Add 2.5 kg, restart at 6.", target.message)
    }

    @Test
    fun belowTopOfRangeRepeatsWeightAndAddsARep() {
        val target = nextTarget(set("mid", weight = 77.5, reps = 9), repMin = 6, repMax = 10)

        assertEquals(77.5, target.weightKg!!, 0.0)
        assertEquals(10, target.reps)
        assertEquals("Beat 9 reps at 77.5 kg.", target.message)
    }

    @Test
    fun targetMessageReferencesTheSetBeingBeaten() {
        val target = nextTarget(set("mid", weight = 70.0, reps = 8), repMin = 6, repMax = 10)

        assertEquals(70.0, target.weightKg!!, 0.0)
        assertEquals(9, target.reps)
        assertEquals("Beat 8 reps at 70 kg.", target.message)
    }

    @Test
    fun failureSetIsAValidSource() {
        val source = set("f", SetType.FAILURE, weight = 80.0, reps = 7, at = 1)

        val target = nextTarget(source, repMin = 6, repMax = 10)

        assertEquals(80.0, target.weightKg!!, 0.0)
        assertEquals(8, target.reps)
    }

    @Test
    fun warmupIsNotAValidSource() {
        val source = set("w", SetType.WARMUP, index = null, weight = 80.0, reps = 10, at = 1)

        val target = nextTarget(source, repMin = 6, repMax = 10)

        assertNull(target.weightKg)
        assertEquals(6, target.reps)
    }

    @Test
    fun lbTopOfRangeAddsFivePounds() {
        // 135 lb stored as kilograms; adding 5 lb gives 140 lb.
        val target = nextTarget(
            set("top", weight = lbToKg(135.0), reps = 10),
            repMin = 6,
            repMax = 10,
            unit = WeightUnit.LB,
        )

        assertEquals(140.0, kgToLb(target.weightKg!!), 0.0001)
        assertEquals(6, target.reps)
        assertEquals("Top of range reached. Add 5 lb, restart at 6.", target.message)
    }

    @Test
    fun lbBelowTopMessageUsesPounds() {
        val target = nextTarget(
            set("mid", weight = lbToKg(135.0), reps = 9),
            repMin = 6,
            repMax = 10,
            unit = WeightUnit.LB,
        )

        assertEquals(135.0, kgToLb(target.weightKg!!), 0.0001)
        assertEquals(10, target.reps)
        assertEquals("Beat 9 reps at 135 lb.", target.message)
    }

    @Test
    fun lbBodyweightStillNeverAddsWeight() {
        val target = nextTarget(set("b", weight = 0.0, reps = 10), repMin = 6, repMax = 10, unit = WeightUnit.LB)

        assertEquals(0.0, target.weightKg!!, 0.0)
        assertEquals(10, target.reps)
        assertEquals("Beat 10 reps.", target.message)
    }

    @Test
    fun perSideNumberingCountsOnlyThatSidesWorkingSets() {
        val sets = listOf(
            set("left-1", index = 1, at = 1, side = SetSide.LEFT),
            set("right-1", index = 2, at = 2, side = SetSide.RIGHT),
            set("left-2", index = 3, at = 3, side = SetSide.LEFT),
        )

        val left = numberWorkingSets(sets, SetSide.LEFT)

        assertEquals(listOf("left-1", "left-2"), left.map { it.set.id })
        assertEquals(listOf(1, 2), left.map { it.position })
    }

    @Test
    fun sideLookupUsesThePositionsOwnSideNotTheGlobalWorkingIndex() {
        val source = session(
            id = "previous",
            finishedAt = 100,
            sets = listOf(
                set("left-1", index = 1, weight = 40.0, at = 1, side = SetSide.LEFT),
                set("right-1", index = 2, weight = 20.0, at = 2, side = SetSide.RIGHT),
                set("left-2", index = 3, weight = 42.5, at = 3, side = SetSide.LEFT),
            ),
        )

        val picked = sourceSetForPosition(
            listOf(source), "squat", position = 2, PreviousSetSource.ANY_WORKOUT, "", side = SetSide.LEFT,
        )

        assertEquals("left-2", picked!!.id)
    }

    @Test
    fun sourceLookupFlattensOccurrencesAndFiltersBySide() {
        val source = HistorySession(
            id = "previous",
            templateIdSnapshot = "template-a",
            finishedAt = 100,
            exercises = listOf(
                HistoryExercise("squat", listOf(set("left-1", index = 1, at = 1, side = SetSide.LEFT))),
                HistoryExercise("squat", listOf(set("right-1", index = 2, at = 2, side = SetSide.RIGHT))),
            ),
        )

        val picked = sourceSetForPosition(
            listOf(source), "squat", position = 1, PreviousSetSource.ANY_WORKOUT, "", side = SetSide.RIGHT,
        )

        assertEquals("right-1", picked!!.id)
    }

    @Test
    fun sourceSessionForAnyWorkoutPicksTheLatestSessionWithTheExercise() {
        val older = session(
            id = "older", finishedAt = 100,
            sets = listOf(set("old", at = 1)),
        )
        val newer = session(
            id = "newer", template = "template-b", finishedAt = 200,
            sets = listOf(set("new", at = 1)),
        )
        val unrelated = session(
            id = "unrelated", finishedAt = 300,
            sets = listOf(set("other", at = 1)),
            exerciseId = "bench",
        )

        val picked = sourceSessionFor(
            listOf(older, newer, unrelated), "squat", PreviousSetSource.ANY_WORKOUT, "template-a",
        )

        assertEquals("newer", picked!!.id)
    }

    @Test
    fun sourceSessionForSameTemplatePicksTheLatestMatchingTemplate() {
        val olderSame = session(
            id = "older-same", template = "template-a", finishedAt = 100,
            sets = listOf(set("a1", at = 1)),
        )
        val newerOther = session(
            id = "newer-other", template = "template-b", finishedAt = 200,
            sets = listOf(set("b1", at = 1)),
        )
        val middleSame = session(
            id = "middle-same", template = "template-a", finishedAt = 150,
            sets = listOf(set("a2", at = 1)),
        )

        val picked = sourceSessionFor(
            listOf(olderSame, newerOther, middleSame), "squat", PreviousSetSource.SAME_TEMPLATE, "template-a",
        )

        assertEquals("middle-same", picked!!.id)
    }

    @Test
    fun sourceSessionForSameTemplateFallsBackToTheLatestOverall() {
        val only = session(
            id = "other", template = "template-b", finishedAt = 200,
            sets = listOf(set("b1", at = 1)),
        )

        val picked = sourceSessionFor(
            listOf(only), "squat", PreviousSetSource.SAME_TEMPLATE, "template-a",
        )

        assertEquals("other", picked!!.id)
    }

    @Test
    fun sourceSessionForReturnsNullWhenNoSessionHasTheExercise() {
        val other = session(
            id = "other", finishedAt = 200,
            sets = listOf(set("b1", at = 1)),
            exerciseId = "bench",
        )

        val picked = sourceSessionFor(
            listOf(other), "squat", PreviousSetSource.ANY_WORKOUT, "template-a",
        )

        assertNull(picked)
    }

    @Test
    fun exerciseSetsInSessionFlattensAllTypesAndSidesInCompletionOrder() {
        val source = HistorySession(
            id = "previous",
            templateIdSnapshot = "template-a",
            finishedAt = 100,
            exercises = listOf(
                HistoryExercise("bench", listOf(set("bench-1", at = 0))),
                HistoryExercise(
                    "squat",
                    listOf(
                        set("working-r", index = 2, at = 3, side = SetSide.RIGHT),
                        set("warmup", SetType.WARMUP, index = null, at = 1),
                    ),
                ),
                HistoryExercise(
                    "squat",
                    listOf(
                        set("failure-l", SetType.FAILURE, index = 3, at = 4, side = SetSide.LEFT),
                        set("working-l", index = 1, at = 2, side = SetSide.LEFT),
                    ),
                ),
            ),
        )

        val flattened = exerciseSetsInSession(source, "squat")

        assertEquals(listOf("warmup", "working-l", "working-r", "failure-l"), flattened.map { it.id })
    }

    @Test
    fun unsidedSetsNeverSourceASideTarget() {
        val source = session(
            id = "previous",
            finishedAt = 100,
            sets = listOf(set("unsided", index = 1, at = 1)),
        )

        val picked = sourceSetForPosition(
            listOf(source), "squat", position = 1, PreviousSetSource.ANY_WORKOUT, "", side = SetSide.LEFT,
        )

        assertNull(picked)
    }
}

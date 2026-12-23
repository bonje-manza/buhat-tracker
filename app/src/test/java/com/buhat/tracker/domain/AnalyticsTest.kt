package com.buhat.tracker.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class AnalyticsTest {

    private companion object {
        const val DAY = 86_400_000L
        const val NOW = 100L * DAY
    }

    private fun set(
        id: String,
        weight: Double,
        reps: Int,
        type: SetType = SetType.WORKING,
        at: Long = 0L,
        side: SetSide? = null,
    ) = LoggedSetRecord(
        id = id,
        setType = type,
        workingIndex = if (type == SetType.WARMUP) null else 1,
        weightKg = weight,
        reps = reps,
        rir = 2,
        completedAt = at,
        side = side,
    )

    private fun session(
        id: String,
        finishedAt: Long,
        vararg exercises: Pair<String, List<LoggedSetRecord>>,
    ) = HistorySession(
        id = id,
        templateIdSnapshot = "template",
        finishedAt = finishedAt,
        exercises = exercises.map { HistoryExercise(it.first, it.second) },
    )

    @Test
    fun epleyUsesWeightTimesOnePlusRepsOverThirty() {
        assertEquals(116.6667, e1rm(100.0, 5)!!, 0.0001)
        assertEquals(106.6667, e1rm(80.0, 10)!!, 0.0001)
    }

    @Test
    fun e1rmIsNullForBodyweightOrZeroReps() {
        assertNull(e1rm(0.0, 10))
        assertNull(e1rm(80.0, 0))
        assertNull(e1rm(-5.0, 5))
    }

    @Test
    fun onlyStrictlyGreaterE1rmSetsArePrs() {
        val history = listOf(
            session(
                "s1", 1L * DAY,
                "squat" to listOf(
                    set("s1-warmup", 100.0, 5, SetType.WARMUP, 1),
                    set("s1-a", 80.0, 5, at = 2),
                    set("s1-b", 85.0, 5, at = 3),
                ),
            ),
            session(
                "s2", 2L * DAY,
                "squat" to listOf(
                    set("s2-a", 90.0, 5, at = 4),
                    set("s2-tie", 90.0, 5, at = 5),
                    set("s2-pr", 95.0, 4, at = 6),
                    set("s2-bodyweight", 0.0, 20, at = 7),
                ),
            ),
            session(
                "s3", 3L * DAY,
                "squat" to listOf(set("s3-a", 90.0, 5, at = 8)),
                "bench" to listOf(set("s3-bench", 60.0, 5, at = 9)),
            ),
        )

        assertEquals(
            setOf("s1-a", "s1-b", "s2-a", "s2-pr", "s3-bench"),
            prSetIds(history),
        )
    }

    @Test
    fun fourWeekWindowsCountSetsVolumeAndPrsWithoutWarmups() {
        val history = listOf(
            session("outside-old", 43L * DAY, "squat" to listOf(set("o", 100.0, 1, at = 1))),
            session("prior-edge", 44L * DAY, "squat" to listOf(set("p1", 10.0, 1, at = 2))),
            session("prior-newest", 72L * DAY - 1, "squat" to listOf(set("p2", 1000.0, 1, at = 3))),
            session("current-edge", 72L * DAY, "squat" to listOf(set("c1", 50.0, 10, at = 4))),
            session(
                "warmup-only", 90L * DAY,
                "squat" to listOf(set("w", 1000.0, 5, SetType.WARMUP, 5)),
            ),
            session("current-newest", NOW, "squat" to listOf(set("c2", 1000.0, 5, at = 6))),
            session("future", NOW + DAY, "squat" to listOf(set("f", 1.0, 1, at = 7))),
        )

        val stats = fourWeekStats(history, NOW)

        assertEquals(2.0, stats.workouts.current, 0.0)
        assertEquals(2.0, stats.workouts.previous, 0.0)
        assertEquals(2.0, stats.workingSets.current, 0.0)
        assertEquals(2.0, stats.workingSets.previous, 0.0)
        assertEquals(5500.0, stats.volumeKg.current, 0.0)
        assertEquals(1010.0, stats.volumeKg.previous, 0.0)
        assertEquals(444.5545, stats.volumeKg.deltaPercent!!, 0.001)
        assertEquals(1.0, stats.newPrs.current, 0.0)
        assertEquals(1.0, stats.newPrs.previous, 0.0)
        assertEquals(0.0, stats.newPrs.deltaPercent!!, 0.0)
        assertEquals(0.0, stats.workouts.deltaPercent!!, 0.0)
    }

    @Test
    fun homeClockStaysAtTheCollectionSnapshotWithoutSessions() {
        assertEquals(NOW, homeAnalyticsNow(NOW, null))
    }

    @Test
    fun homeClockFollowsASessionThatFinishedJustAfterTheSnapshot() {
        assertEquals(NOW + 60_000L, homeAnalyticsNow(NOW, NOW + 60_000L))
    }

    @Test
    fun homeClockFollowsASessionUpToOneDayAheadIncludingTheBoundary() {
        assertEquals(NOW + DAY - 1, homeAnalyticsNow(NOW, NOW + DAY - 1))
        assertEquals(NOW + DAY, homeAnalyticsNow(NOW, NOW + DAY))
    }

    @Test
    fun homeClockStopsAFarFutureSessionAtOneDay() {
        assertEquals(NOW + DAY, homeAnalyticsNow(NOW, NOW + 30 * DAY))
        // A session older than the snapshot never moves the clock backwards.
        assertEquals(NOW, homeAnalyticsNow(NOW, NOW - DAY))

        // The recent session keeps its four-week stats while the far-future row stays out of them.
        val history = listOf(
            session("recent", NOW - DAY, "squat" to listOf(set("r", 100.0, 5, at = 1))),
            session("future", NOW + 30 * DAY, "squat" to listOf(set("f", 200.0, 5, at = 2))),
        )
        val stats = fourWeekStats(history, homeAnalyticsNow(NOW, NOW + 30 * DAY))
        assertEquals(1.0, stats.workouts.current, 0.0)
        assertEquals(1.0, stats.workingSets.current, 0.0)
        assertEquals(500.0, stats.volumeKg.current, 0.0)
    }

    @Test
    fun deltaIsNullWhenPreviousWindowIsEmpty() {
        val history = listOf(
            session("current", NOW, "squat" to listOf(set("c", 100.0, 5, at = 1))),
        )

        val stats = fourWeekStats(history, NOW)

        assertEquals(1.0, stats.workouts.current, 0.0)
        assertEquals(0.0, stats.workouts.previous, 0.0)
        assertNull(stats.workouts.deltaPercent)
        assertNull(stats.volumeKg.deltaPercent)
        assertNull(stats.newPrs.deltaPercent)
    }

    @Test
    fun trendHasOneMaxPointPerSessionAndRespectsRanges() {
        val history = listOf(
            session("old", 10L * DAY, "squat" to listOf(set("t1", 100.0, 5, at = 1))),
            session("mid", 5L * DAY, "squat" to listOf(set("t2", 90.0, 10, at = 2))),
            session("edge", 70L * DAY, "squat" to listOf(set("t3", 60.0, 10, at = 3))),
            session(
                "new", NOW,
                "squat" to listOf(
                    set("t4", 80.0, 5, at = 4),
                    set("t5", 90.0, 5, at = 5),
                    set("t6", 0.0, 20, at = 6),
                    set("t7", 100.0, 5, SetType.WARMUP, 7),
                ),
                "bench" to listOf(set("t8", 60.0, 5, at = 8)),
            ),
            session("future", NOW + DAY, "squat" to listOf(set("t9", 200.0, 5, at = 9))),
        )

        val ninety = e1rmTrend(history, "squat", rangeDays = 90, nowMillis = NOW)
        val thirty = e1rmTrend(history, "squat", rangeDays = 30, nowMillis = NOW)
        val all = e1rmTrend(history, "squat", rangeDays = null, nowMillis = NOW)

        // 3M = 90 days back from now=100d. Cutoff day 10, boundary included.
        // old is on the boundary; mid (day 5, 95 days back) is outside the window.
        // Within the window: old(10d), edge(70d), new(100d).
        assertEquals(listOf(10L * DAY, 70L * DAY, NOW), ninety.map { it.atMillis })
        assertEquals(116.6667, ninety[0].e1rm, 0.0001) // 100 kg × 5: 100 × (1 + 5/30)
        assertEquals(80.0, ninety[1].e1rm, 0.0001) // 60 kg × 10
        assertEquals(105.0, ninety[2].e1rm, 0.0001) // max(80×5=93.3, 90×5=105); bodyweight and warmup excluded

        // 1M = 30 days back: cutoff day 70. The boundary session is included.
        assertEquals(listOf(70L * DAY, NOW), thirty.map { it.atMillis })
        assertEquals(80.0, thirty[0].e1rm, 0.0001) // 60 kg × 10

        // All = no cutoff, oldest session first, future excluded.
        assertEquals(listOf(5L * DAY, 10L * DAY, 70L * DAY, NOW), all.map { it.atMillis })
        assertEquals(120.0, all[0].e1rm, 0.0001) // 90 kg × 10
    }

    @Test
    fun exerciseSummaryUsesRecordedWorkingSetsAndBreaksWeightTiesByReps() {
        // Recorded Phase 3 session: 80×10/9/8. Volume 800+720+640=2160, best e1RM 106.6667.
        val history = listOf(
            session("recorded", NOW, "bench" to listOf(
                set("warmup", 100.0, 30, SetType.WARMUP),
                set("eight", 80.0, 8, SetType.FAILURE),
                set("nine", 80.0, 9),
                set("ten", 80.0, 10),
            )),
            session("warmup-only", NOW, "bench" to listOf(set("w", 100.0, 30, SetType.WARMUP))),
            session("other", NOW, "squat" to listOf(set("s", 200.0, 5))),
        )

        val summary = exerciseStats(history, "bench")
        assertNotNull(summary.bestE1rm)
        assertEquals(106.6667, summary.bestE1rm!!, 0.0001)
        assertEquals("ten", summary.heaviestSet!!.id)
        assertEquals(1, summary.sessionCount)
        val stats = fourWeekStats(history.take(1), NOW)
        assertEquals(2160.0, stats.volumeKg.current, 0.0)
        assertEquals(3.0, stats.workingSets.current, 0.0)
    }

    @Test
    fun exerciseSummaryKeepsBodyweightSessionsWithoutInventingAnE1rm() {
        val history = listOf(
            session("bodyweight", NOW, "pullup" to listOf(set("b", 0.0, 10))),
            session("zero-reps", NOW, "pullup" to listOf(set("z", 20.0, 0))),
        )
        val summary = exerciseStats(history, "pullup")
        assertNull(summary.bestE1rm)
        assertEquals(2, summary.sessionCount)
        assertEquals("z", summary.heaviestSet!!.id)
        val empty = exerciseStats(history, "missing")
        assertNull(empty.bestE1rm)
        assertNull(empty.heaviestSet)
        assertEquals(0, empty.sessionCount)
    }

    @Test
    fun yearlyTrendIncludesBoundaryAndPrsKeepEarlierRecordsOutsideRange() {
        val now = 400L * DAY
        val history = listOf(
            session("old", 34L * DAY, "bench" to listOf(set("record", 100.0, 6))),
            session("edge", 35L * DAY, "bench" to listOf(set("edge-set", 80.0, 10))),
            session("recent", now, "bench" to listOf(set("tie", 100.0, 6))),
        )
        assertEquals(listOf(35L * DAY, now), e1rmTrend(history, "bench", 365, now).map { it.atMillis })
        assertEquals(setOf("record"), prSetIds(history))
        assertEquals(setOf("edge-set", "tie"), prSetIds(history.drop(1)))
    }

    @Test
    fun windowAloneMarksItsFirstSetAsAPrAndTheSeedStopsIt() {
        val now = 400L * DAY
        val history = listOf(
            session("old-record", now - HOME_WINDOW_DAYS * DAY - DAY, "squat" to listOf(set("record", 100.0, 5, at = 1))),
            session("window", now - 5 * DAY, "squat" to listOf(set("window-first", 80.0, 5, at = 2))),
        )
        val window = history.filter { it.finishedAt >= homeWindowStart(now) }
        val seed = mapOf(LiftKey(null, "squat", null) to 116.66666666666667)

        assertEquals(setOf("window-first"), prSetIds(window))
        assertEquals(emptySet<String>(), prSetIds(window, seed))
    }

    @Test
    fun seededTieIsNotAPrAndOnlyAStrictlyGreaterSetIs() {
        val seed = mapOf(LiftKey(null, "bench", null) to 116.66666666666667)
        val tie = listOf(session("tie", NOW, "bench" to listOf(set("tie-set", 100.0, 5, at = 1))))
        val above = listOf(session("above", NOW, "bench" to listOf(set("above-set", 100.0, 6, at = 2))))

        assertEquals(emptySet<String>(), prSetIds(tie, seed))
        assertEquals(setOf("above-set"), prSetIds(above, seed))
    }

    @Test
    fun lighterFirstSetsAtAnotherGymAndUnassignedEarnIndependentPrs() {
        val history = listOf(
            session("old", NOW - 95 * DAY, "bench" to listOf(set("north", 100.0, 6))).copy(gymId = "a"),
            session("first", NOW - 2 * DAY, "bench" to listOf(set("south", 60.0, 6))).copy(gymId = "b"),
            session("legacy", NOW - DAY, "bench" to listOf(set("unassigned", 40.0, 6))),
            session("again", NOW, "bench" to listOf(set("below", 90.0, 6))).copy(gymId = "a"),
        )

        // 120 kg at North only rules out the later 108 kg there.
        assertEquals(setOf("north", "south", "unassigned"), prSetIds(history))
        assertEquals(2.0, fourWeekStats(history, NOW).newPrs.current, 0.0)
    }

    @Test
    fun reversedHistoryAndRepeatedOccurrencesAwardTheSamePrsInChronologicalOrder() {
        val early = session("a", NOW,
            "bench" to listOf(set("heavy", 90.0, 6, at = 2)),
            "bench" to listOf(set("first", 60.0, 6, at = 1)),
        ).copy(gymId = "north")
        val late = session("b", NOW, "bench" to listOf(set("tie", 90.0, 6))).copy(gymId = "north")

        // Both sets in a improve, then b ties a. History supplies newest sessions first.
        assertEquals(setOf("first", "heavy"), prSetIds(listOf(late, early)))
    }

    @Test
    fun prsCompareWithinTheSameExerciseAndSide() {
        val history = listOf(
            session(
                "first", NOW - DAY,
                "bench" to listOf(
                    set("left-1", 100.0, 5, at = 1, side = SetSide.LEFT),
                    set("right-1", 50.0, 5, at = 2, side = SetSide.RIGHT),
                ),
            ),
            session(
                "second", NOW,
                "bench" to listOf(
                    set("left-2", 90.0, 5, at = 3, side = SetSide.LEFT),
                    set("right-2", 60.0, 5, at = 4, side = SetSide.RIGHT),
                ),
            ),
        )

        assertEquals(setOf("left-1", "right-1", "right-2"), prSetIds(history))
        assertEquals(setOf("left-1"), prSetIds(history, SetSide.LEFT))
        assertEquals(setOf("right-1", "right-2"), prSetIds(history, SetSide.RIGHT))
        assertEquals(4.0, fourWeekStats(history, NOW).workingSets.current, 0.0)
    }

    @Test
    fun sideFilteredStatsAndTrendUseOnlyThatSide() {
        val history = listOf(
            session(
                "both", 1L * DAY,
                "bench" to listOf(
                    set("left", 100.0, 5, at = 1, side = SetSide.LEFT),
                    set("right", 60.0, 5, at = 2, side = SetSide.RIGHT),
                ),
            ),
            session("left-only", 2L * DAY, "bench" to listOf(set("left-2", 90.0, 5, at = 3, side = SetSide.LEFT))),
        )

        val right = exerciseStats(history, "bench", SetSide.RIGHT)
        val left = exerciseStats(history, "bench", SetSide.LEFT)
        val rightTrend = e1rmTrend(history, "bench", null, NOW, SetSide.RIGHT)

        assertEquals(e1rm(60.0, 5)!!, right.bestE1rm!!, 0.0001)
        assertEquals("right", right.heaviestSet!!.id)
        assertEquals(1, right.sessionCount)
        assertEquals(e1rm(100.0, 5)!!, left.bestE1rm!!, 0.0001)
        assertEquals(2, left.sessionCount)
        assertEquals(listOf(e1rm(60.0, 5)!!), rightTrend.map { it.e1rm })
    }

    @Test
    fun bilateralStatsIgnoreSideSets() {
        val history = listOf(
            session(
                "mixed", 1L * DAY,
                "bench" to listOf(
                    set("unsided", 80.0, 5, at = 1),
                    set("left", 100.0, 5, at = 2, side = SetSide.LEFT),
                ),
            ),
        )

        val stats = exerciseStats(history, "bench")

        assertEquals(e1rm(80.0, 5)!!, stats.bestE1rm!!, 0.0001)
        assertEquals("unsided", stats.heaviestSet!!.id)
    }

    @Test
    fun seededPrMapUsesTheLiftKey() {
        val history = listOf(
            session(
                "session", NOW,
                "bench" to listOf(
                    set("left", 90.0, 5, at = 1, side = SetSide.LEFT),
                    set("right", 60.0, 5, at = 2, side = SetSide.RIGHT),
                ),
            ),
        )
        val seed = mapOf(LiftKey(null, "bench", SetSide.LEFT) to 116.66666666666667)

        assertEquals(setOf("right"), prSetIds(history, seed))
    }

    @Test
    fun windowPlusSeedEqualsTheFullHistoryStats() {
        val now = 400L * DAY
        val full = listOf(
            session("old-record", 30L * DAY, "bench" to listOf(set("record", 100.0, 6, at = 1))),
            session("old-prior", 60L * DAY, "bench" to listOf(set("prior", 90.0, 8, at = 2))),
            session("old-edge", now - HOME_WINDOW_DAYS * DAY, "squat" to listOf(set("edge", 80.0, 10, at = 3))),
            session(
                "current", now,
                "bench" to listOf(set("current-tie", 100.0, 6, at = 4), set("current-pr", 105.0, 5, at = 5)),
            ),
            session("current-squat", now, "squat" to listOf(set("squat-pr", 200.0, 5, at = 6))),
            session("future", now + DAY, "bench" to listOf(set("future", 500.0, 1, at = 7))),
        )
        val window = full.filter { it.finishedAt in homeWindowStart(now)..now }
        val seed = mapOf(
            LiftKey(null, "bench", null) to 120.0,
            LiftKey(null, "squat", null) to 106.66666666666666,
        )

        assertEquals(fourWeekStats(full, now), fourWeekStats(window, now, seed))
    }
}

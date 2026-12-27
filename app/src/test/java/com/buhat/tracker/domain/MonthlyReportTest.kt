package com.buhat.tracker.domain

import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MonthlyReportTest {
    private val zone = ZoneId.of("Asia/Manila")
    private val february = YearMonth.of(2024, 2)
    private val now = millis("2024-03-15T00:00:00Z")
    private val groups = mapOf("bench" to "Chest", "row" to "Back")

    private fun millis(time: String) = Instant.parse(time).toEpochMilli()

    private fun set(id: String, kg: Double, reps: Int, type: SetType = SetType.WORKING, side: SetSide? = null) =
        LoggedSetRecord(id, type, if (type == SetType.WARMUP) null else 1, kg, reps, null, 0L, side)

    private fun bench(id: String, time: String, kg: Double) = HistorySession(
        id, "push", millis(time), listOf(HistoryExercise("bench", listOf(set(id, kg, 8)))), gymId = "A",
    )

    @Test fun combinesGymsButCountsRecordsPerGymAndSideAcrossAllHistory() {
        val prior = bench("prior", "2024-01-20T12:00:00Z", 80.0)
        val a = HistorySession("a", "push", millis("2024-02-01T12:00:00Z"), listOf(
            HistoryExercise("bench", listOf(
                set("warm", 40.0, 10, SetType.WARMUP), set("tie", 80.0, 8), set("failure", 80.0, 6, SetType.FAILURE),
            )),
        ), gymId = "A")
        val b = HistorySession("b", "mixed", millis("2024-02-10T12:00:00Z"), listOf(
            HistoryExercise("bench", listOf(set("lighter", 60.0, 10))),
            HistoryExercise("row", listOf(
                set("left", 10.0, 10, side = SetSide.LEFT), set("right", 10.0, 10, side = SetSide.RIGHT),
            )),
        ), gymId = "B")
        fun report(second: HistorySession) = monthlyReport(listOf(second, a, prior), groups, february, zone, now)

        // 640 + 480 + 600 + 100 + 100. Only the lighter bench at B and both row sides set records.
        val result = report(b)
        assertEquals(MonthlyTotals(2, 5, 1920.0, 3), result.current)
        assertEquals(MonthlyTotals(1, 1, 640.0, 1), result.previous)
        assertEquals(mapOf("Chest" to 3, "Back" to 2), result.setsByMuscle)
        assertEquals(result.copy(current = result.current.copy(prSets = 2)), report(b.copy(gymId = "A")))
    }

    @Test fun leapMonthUsesLocalFinishMidnightsAndRecordsBeforeBothMonths() {
        // Manila midnight is 16:00 UTC the preceding day. Both months have older, heavier history.
        val history = listOf(
            bench("record", "2023-12-10T12:00:00Z", 100.0),
            bench("january", "2024-01-31T15:59:59.999Z", 60.0),
            bench("first", "2024-01-31T16:00:00Z", 70.0).copy(startedAt = millis("2024-01-31T15:50:00Z")),
            bench("last", "2024-02-29T15:59:59.999Z", 80.0),
            bench("march", "2024-02-29T16:00:00Z", 110.0),
        )
        val result = monthlyReport(history, groups, february, zone, now)
        assertEquals(MonthlyTotals(2, 2, 1200.0, 0), result.current)
        assertEquals(MonthlyTotals(1, 1, 480.0, 0), result.previous)
    }

    @Test fun emptyJanuaryStillComparesWithDecemberAndHasNoShares() {
        val december = bench("december", "2023-12-31T15:59:59Z", 50.0)
        val warmup = HistorySession("warm", "push", millis("2024-01-03T12:00:00Z"), listOf(
            HistoryExercise("bench", listOf(set("warm", 40.0, 10, SetType.WARMUP))),
        ))
        val result = monthlyReport(listOf(december, warmup), groups, YearMonth.of(2024, 1), zone, now)
        assertEquals(MonthlyTotals(0, 0, 0.0, 0), result.current)
        assertEquals(MonthlyTotals(1, 1, 400.0, 1), result.previous)
        assertEquals(emptyMap<String, Int>(), result.setsByMuscle)
    }

    @Test fun currentMonthCountsRepeatedBodyweightAndUnknownExercisesThroughNowOnly() {
        val today = HistorySession("today", "mixed", now, listOf(
            HistoryExercise("missing", listOf(set("unknown", 0.0, 8))),
            HistoryExercise("row", listOf(set("first", 0.0, 5))),
            HistoryExercise("row", listOf(set("again", 0.0, 4))),
        ))
        val later = bench("later", "2024-03-15T00:00:00.001Z", 80.0)
        val result = monthlyReport(listOf(today, later), groups, YearMonth.of(2024, 3), zone, now)
        assertEquals(MonthlyTotals(1, 3, 0.0, 0), result.current)
        assertNull(result.previous)
        assertEquals(listOf("Back" to 2, "Unclassified" to 1), result.setsByMuscle.toList())
    }
}

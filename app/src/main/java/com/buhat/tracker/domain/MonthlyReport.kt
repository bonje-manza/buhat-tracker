package com.buhat.tracker.domain

import java.time.YearMonth
import java.time.ZoneId

data class MonthlyTotals(val workouts: Int, val workingSets: Int, val volumeKg: Double, val prSets: Int)

data class MonthlyReport(
    val current: MonthlyTotals,
    val previous: MonthlyTotals?,
    val setsByMuscle: Map<String, Int>,
)

fun monthlyReport(
    history: List<HistorySession>,
    muscleByExercise: Map<String, String>,
    month: YearMonth,
    zone: ZoneId,
    nowMillis: Long,
): MonthlyReport {
    fun YearMonth.startMillis() = atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()

    val start = month.startMillis()
    val end = month.plusMonths(1).startMillis()
    val finished = history.filter { it.finishedAt < end && it.finishedAt <= nowMillis }
    // Records need every earlier lift, including those before the comparison month.
    val prs = prSetIds(finished)
    val groups = mutableMapOf<String, Int>()

    fun totals(range: LongRange, countMuscles: Boolean): MonthlyTotals {
        var workouts = 0
        var sets = 0
        var volume = 0.0
        var records = 0
        for (session in finished) {
            if (session.finishedAt !in range) continue
            val before = sets
            for (exercise in session.exercises) {
                for (set in exercise.sets) {
                    if (!set.setType.countsForProgression) continue
                    sets++
                    volume += set.weightKg * set.reps
                    if (set.id in prs) records++
                    if (countMuscles) {
                        val muscle = muscleByExercise[exercise.exerciseId].orEmpty().ifBlank { "Unclassified" }
                        groups[muscle] = groups.getOrDefault(muscle, 0) + 1
                    }
                }
            }
            if (sets > before) workouts++
        }
        return MonthlyTotals(workouts, sets, volume, records)
    }

    val current = totals(start until end, countMuscles = true)
    val previous = if (end <= nowMillis) totals(month.minusMonths(1).startMillis() until start, countMuscles = false) else null
    return MonthlyReport(current, previous, groups.toList().sortedByDescending { it.second }.toMap())
}

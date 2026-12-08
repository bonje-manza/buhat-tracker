package com.buhat.tracker.domain

data class WorkoutSummaryTotals(
    val exerciseCount: Int,
    val setCount: Int,
    val reps: Long,
    val volumeKg: Double,
)

fun workoutSummaryTotals(exercises: List<HistoryExercise>): WorkoutSummaryTotals {
    val eligible = exercises.flatMap { exercise -> exercise.sets.filter { it.setType.countsForProgression } }
    return WorkoutSummaryTotals(
        exerciseCount = exercises.filter { exercise -> exercise.sets.any { it.setType.countsForProgression } }
            .map { it.exerciseId }
            .distinct()
            .size,
        setCount = eligible.size,
        reps = eligible.sumOf { it.reps.toLong() },
        volumeKg = eligible.sumOf { it.weightKg * it.reps },
    )
}

package com.buhat.tracker.domain

import java.math.BigDecimal
import java.math.RoundingMode

data class SetAtPosition(val set: LoggedSetRecord, val position: Int)

data class ProgressionTarget(
    val weightKg: Double?,
    val reps: Int,
    val message: String,
)

fun numberWorkingSets(sets: List<LoggedSetRecord>, side: SetSide? = null): List<SetAtPosition> =
    sets.sortedBy { it.completedAt }
        .filter { it.setType.countsForProgression && it.side == side }
        .mapIndexed { index, set -> SetAtPosition(set, index + 1) }

fun sourceSessionFor(
    history: List<HistorySession>,
    exerciseId: String,
    source: PreviousSetSource,
    templateIdSnapshot: String,
): HistorySession? {
    val ordered = history.sortedByDescending { it.finishedAt }
    return when (source) {
        PreviousSetSource.SAME_TEMPLATE -> ordered.firstOrNull { session ->
            session.templateIdSnapshot == templateIdSnapshot &&
                session.exercises.any { it.exerciseId == exerciseId }
        } ?: ordered.firstOrNull { session -> session.exercises.any { it.exerciseId == exerciseId } }
        PreviousSetSource.ANY_WORKOUT -> ordered.firstOrNull { session ->
            session.exercises.any { it.exerciseId == exerciseId }
        }
    }
}

fun exerciseSetsInSession(session: HistorySession, exerciseId: String): List<LoggedSetRecord> =
    session.exercises
        .filter { it.exerciseId == exerciseId }
        .flatMap { it.sets }
        .sortedBy { it.completedAt }

fun sourceSetForPosition(
    history: List<HistorySession>,
    exerciseId: String,
    position: Int,
    source: PreviousSetSource,
    templateIdSnapshot: String,
    side: SetSide? = null,
): LoggedSetRecord? {
    val session = sourceSessionFor(history, exerciseId, source, templateIdSnapshot) ?: return null

    val working = exerciseSetsInSession(session, exerciseId)
        .filter { it.setType.countsForProgression && it.side == side }
    return working.getOrNull(position - 1) ?: working.lastOrNull()
}

private const val WEIGHT_TOLERANCE_KG = 0.000001

data class SetProgress(val weightIncreased: Boolean, val repsIncreased: Boolean) {
    val improved get() = weightIncreased || repsIncreased
}

/** Only exact matches appear. A matched set with neither increase can still count toward a stall. */
fun compareWorkingSets(
    previous: List<LoggedSetRecord>,
    current: List<LoggedSetRecord>,
): Map<String, SetProgress> = buildMap {
    for (side in current.map { it.side }.distinct()) {
        val prior = numberWorkingSets(previous, side)
        for ((set, position) in numberWorkingSets(current, side)) {
            val before = prior.getOrNull(position - 1)?.set ?: continue
            put(set.id, SetProgress(
                weightIncreased = set.reps > 0 && set.weightKg > before.weightKg + WEIGHT_TOLERANCE_KG,
                repsIncreased = set.reps > before.reps && set.weightKg >= before.weightKg - WEIGHT_TOLERANCE_KG,
            ))
        }
    }
}

/** Walk oldest-first exercise history backwards until a visit improved or had no comparable set. */
fun consecutiveStalls(
    history: List<HistorySession>,
    exerciseId: String,
    gymId: String?,
    source: PreviousSetSource,
    templateIdSnapshot: String,
): Int = history.asReversed().asSequence()
    .filter { it.gymId == gymId }
    .filter { source == PreviousSetSource.ANY_WORKOUT || it.templateIdSnapshot == templateIdSnapshot }
    .map { exerciseSetsInSession(it, exerciseId) }
    .filter { sets -> sets.any { it.setType.countsForProgression } }
    .zipWithNext { newer, older -> compareWorkingSets(older, newer) }
    .takeWhile { matches -> matches.isNotEmpty() && matches.values.none { it.improved } }
    .count()

fun nextTarget(source: LoggedSetRecord?, repMin: Int, repMax: Int, unit: WeightUnit = WeightUnit.KG): ProgressionTarget {
    if (source == null || !source.setType.countsForProgression) {
        return ProgressionTarget(null, repMin, "First time. Set your working weight.")
    }

    if (source.weightKg <= 0.0) {
        val reps = minOf(source.reps + 1, repMax)
        return ProgressionTarget(0.0, reps, "Beat ${source.reps} reps.")
    }

    if (source.reps >= repMax) {
        val increment = weightIncrementKg(unit)
        return ProgressionTarget(
            weightKg = source.weightKg + increment,
            reps = repMin,
            message = "Top of range reached. Add ${formatWeight(increment, unit)}, restart at $repMin.",
        )
    }

    val reps = minOf(source.reps + 1, repMax)
    return ProgressionTarget(
        weightKg = source.weightKg,
        reps = reps,
        message = "Beat ${source.reps} reps at ${formatWeight(source.weightKg, unit)}.",
    )
}

fun formatKg(value: Double): String =
    BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()



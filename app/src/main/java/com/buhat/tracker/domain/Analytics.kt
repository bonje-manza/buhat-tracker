package com.buhat.tracker.domain

const val DAY_MS = 86_400_000L
const val FOUR_WEEK_DAYS = 28
const val HOME_WINDOW_DAYS = 90

fun currentWindowStart(nowMillis: Long) = nowMillis - FOUR_WEEK_DAYS * DAY_MS

fun priorWindowStart(nowMillis: Long) = nowMillis - 2 * FOUR_WEEK_DAYS * DAY_MS

fun homeWindowStart(nowMillis: Long) = nowMillis - HOME_WINDOW_DAYS * DAY_MS

/**
 * The analytics clock for Home. A session can finish just after the collection clock
 * snapshot, so the windows reach past it; the reach stops at one day so a far-future
 * imported or clock-skewed row cannot shift the whole four-week and three-month window.
 */
fun homeAnalyticsNow(collectionNow: Long, newestFinishedAt: Long?): Long {
    if (newestFinishedAt == null) return collectionNow
    return newestFinishedAt.coerceIn(collectionNow, collectionNow + DAY_MS)
}

fun e1rm(weightKg: Double, reps: Int): Double? {
    if (weightKg <= 0.0 || reps <= 0) return null
    return weightKg * (1.0 + reps / 30.0)
}

data class LiftKey(val gymId: String?, val exerciseId: String, val side: SetSide?)

fun prSetIds(history: List<HistorySession>, bestBefore: Map<LiftKey, Double> = emptyMap()): Set<String> =
    collectPrSetIds(history, bestBefore, sideFilter = null, filterSide = false)

fun prSetIds(
    history: List<HistorySession>,
    side: SetSide?,
    bestBefore: Map<LiftKey, Double> = emptyMap(),
): Set<String> = collectPrSetIds(history, bestBefore, sideFilter = side, filterSide = true)

private fun collectPrSetIds(
    history: List<HistorySession>,
    bestBefore: Map<LiftKey, Double>,
    sideFilter: SetSide?,
    filterSide: Boolean,
): Set<String> {
    val bestByLift = bestBefore.toMutableMap()
    val prs = HashSet<String>()
    for (session in history.sortedWith(compareBy({ it.finishedAt }, { it.id }))) {
        // Whole History keeps repeated occurrences separate. Records follow set time across them.
        for ((exerciseId, occurrences) in session.exercises.groupBy { it.exerciseId }) {
            occurrences.flatMap { it.sets }
                .filter { it.setType.countsForProgression && (!filterSide || it.side == sideFilter) }
                .sortedWith(compareBy({ it.completedAt }, { it.id }))
                .forEach { set ->
                    val estimated = e1rm(set.weightKg, set.reps) ?: return@forEach
                    val key = LiftKey(session.gymId, exerciseId, set.side)
                    val best = bestByLift[key]
                    if (best != null && estimated <= best) return@forEach
                    bestByLift[key] = estimated
                    prs.add(set.id)
                }
        }
    }
    return prs
}

data class WindowStat(
    val current: Double,
    val previous: Double,
    val deltaPercent: Double?,
)

data class FourWeekStats(
    val workouts: WindowStat,
    val workingSets: WindowStat,
    val volumeKg: WindowStat,
    val newPrs: WindowStat,
)

private data class SessionStats(
    val finishedAt: Long,
    val workingSets: Int,
    val volumeKg: Double,
    val prSetIds: Set<String>,
)

private fun sessionStat(session: HistorySession, allPrs: Set<String>): SessionStats {
    val workingSession = session.exercises.flatMap { it.sets }.filter { it.setType.countsForProgression }
    val setIds = workingSession.map { it.id }.toSet()
    return SessionStats(
        finishedAt = session.finishedAt,
        workingSets = workingSession.size,
        volumeKg = workingSession.sumOf { it.weightKg * it.reps },
        prSetIds = allPrs intersect setIds,
    )
}

fun fourWeekStats(
    history: List<HistorySession>,
    nowMillis: Long,
    bestBefore: Map<LiftKey, Double> = emptyMap(),
): FourWeekStats {
    val prs = prSetIds(history, bestBefore)
    val stats = history.map { sessionStat(it, prs) }
        .sortedBy { it.finishedAt }

    // Windows include the boundary: current [now-28d, now], prior [now-56d, now-28d).
    val currentStart = currentWindowStart(nowMillis)
    val priorStart = priorWindowStart(nowMillis)
    val current = stats.filter { it.finishedAt in currentStart..nowMillis }
    val prior = stats.filter { it.finishedAt in priorStart until currentStart }

    fun windowOf(currentCount: Double, previousCount: Double) = WindowStat(
        current = currentCount,
        previous = previousCount,
        deltaPercent = if (previousCount == 0.0) null else (currentCount - previousCount) / previousCount * 100.0,
    )

    return FourWeekStats(
        workouts = windowOf(
            current.count { it.workingSets > 0 }.toDouble(),
            prior.count { it.workingSets > 0 }.toDouble(),
        ),
        workingSets = windowOf(
            current.sumOf { it.workingSets }.toDouble(),
            prior.sumOf { it.workingSets }.toDouble(),
        ),
        volumeKg = windowOf(
            current.sumOf { it.volumeKg },
            prior.sumOf { it.volumeKg },
        ),
        newPrs = windowOf(
            current.sumOf { it.prSetIds.size }.toDouble(),
            prior.sumOf { it.prSetIds.size }.toDouble(),
        ),
    )
}

data class TrendPoint(val atMillis: Long, val e1rm: Double)

data class ExerciseStats(
    val bestE1rm: Double?,
    val heaviestSet: LoggedSetRecord?,
    val sessionCount: Int,
)

fun exerciseStats(history: List<HistorySession>, exerciseId: String, side: SetSide? = null): ExerciseStats {
    val sessionSets = history.map { session ->
        session.exercises.filter { it.exerciseId == exerciseId }
            .flatMap { it.sets }.filter { it.setType.countsForProgression && it.side == side }
    }
    val sets = sessionSets.flatten()
    return ExerciseStats(
        bestE1rm = sets.mapNotNull { e1rm(it.weightKg, it.reps) }.maxOrNull(),
        heaviestSet = sets.maxWithOrNull(compareBy<LoggedSetRecord> { it.weightKg }.thenBy { it.reps }),
        sessionCount = sessionSets.count { it.isNotEmpty() },
    )
}

fun e1rmTrend(
    history: List<HistorySession>,
    exerciseId: String,
    rangeDays: Int?,
    nowMillis: Long,
    side: SetSide? = null,
): List<TrendPoint> {
    val cutoff = nowMillis - (rangeDays ?: 0) * DAY_MS
    return history
        .filter { it.finishedAt <= nowMillis && (rangeDays == null || it.finishedAt >= cutoff) }
        .sortedBy { it.finishedAt }
        .mapNotNull { session ->
            val best = session.exercises
                .filter { it.exerciseId == exerciseId }
                .flatMap { it.sets }
                .filter { it.setType.countsForProgression && it.side == side }
                .mapNotNull { e1rm(it.weightKg, it.reps) }
                .maxOrNull()
                ?: return@mapNotNull null
            TrendPoint(session.finishedAt, best)
        }
}



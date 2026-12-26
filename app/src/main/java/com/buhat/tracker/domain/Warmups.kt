package com.buhat.tracker.domain

import java.math.MathContext
import java.math.RoundingMode

data class WarmupStep(val weightKg: Double, val reps: Int, val rir: Int? = DEFAULT_RIR)

// Drop conversion noise (e.g. a 112.5 lb target can return as 112.49999999999999).
internal fun warmupLoadInUnit(kg: Double, unit: WeightUnit) =
    if (unit == WeightUnit.LB) kgToLb(kg).toBigDecimal(MathContext(15)) else kg.toBigDecimal()

fun warmupRamp(workingKg: Double, stepInUnit: Double, unit: WeightUnit): List<WarmupStep> {
    if (workingKg <= 0 || validateSet(workingKg, 0, null) != null ||
        !stepInUnit.isFinite() || stepInUnit <= 0
    ) return emptyList()
    val working = warmupLoadInUnit(workingKg, unit)
    val step = stepInUnit.toBigDecimal()
    return listOf(40 to 8, 60 to 5, 80 to 3).mapNotNull { (percent, reps) ->
        val load = working.multiply(percent.toBigDecimal()).movePointLeft(2)
            .divide(step, 0, RoundingMode.HALF_UP).multiply(step)
        if (load.signum() <= 0 || load >= working) return@mapNotNull null
        val kg = if (unit == WeightUnit.LB) lbToKg(load.toDouble()) else load.toDouble()
        if (kg > 0 && kg < workingKg) WarmupStep(kg, reps) else null
    }.distinctBy { it.weightKg }
}

fun historicalWarmups(session: HistorySession, exerciseId: String, unilateral: Boolean): List<LoggedSetRecord> =
    exerciseSetsInSession(session, exerciseId)
        .filter { it.setType == SetType.WARMUP && (it.side != null) == unilateral }
        .distinctBy { it.id }

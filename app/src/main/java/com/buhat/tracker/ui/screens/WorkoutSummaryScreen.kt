package com.buhat.tracker.ui.screens

import android.annotation.SuppressLint
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.buhat.tracker.data.BuhatRepository
import com.buhat.tracker.domain.HistorySession
import com.buhat.tracker.domain.WeightUnit
import com.buhat.tracker.domain.effectiveUnit
import com.buhat.tracker.domain.formatElapsed
import com.buhat.tracker.domain.formatWeight
import com.buhat.tracker.domain.workoutSummaryTotals
import com.buhat.tracker.ui.components.BuhatCard
import com.buhat.tracker.ui.components.BuhatEmptyState
import com.buhat.tracker.ui.components.BuhatScreen
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.combine

private data class SummaryData(
    val workout: HistorySession?,
    val units: Map<String, WeightUnit>,
    val globalUnit: WeightUnit,
)

@Composable
fun WorkoutSummaryScreen(
    repository: BuhatRepository,
    sessionId: String,
    cleanupFailed: Boolean,
    onBack: () -> Unit,
) {
    var attempt by remember { mutableStateOf(0) }
    var failed by remember { mutableStateOf(false) }
    @SuppressLint("ProduceStateDoesNotAssignValue") // Lint cannot see the assignment inside collect.
    val data by produceState<SummaryData?>(null, repository, sessionId, attempt) {
        failed = false
        try {
            combine(
                repository.finishedWorkout(sessionId),
                repository.allExercises(),
                repository.settingsStore.settings,
            ) { workout, exercises, settings ->
                SummaryData(
                    workout = workout,
                    units = exercises.associate { it.id to it.effectiveUnit(settings.unit) },
                    globalUnit = settings.unit,
                )
            }.collect { value = it }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            failed = true
        }
    }
    val loaded = data
    val workout = loaded?.workout
    BuhatScreen(title = workout?.templateNameSnapshot ?: "Workout summary", onBack = onBack) {
        when {
            failed -> {
                BuhatEmptyState("Could not load workout", "Try again or go back.", Modifier.testTag("summary-error"))
                TextButton(onClick = { attempt++ }, modifier = Modifier.testTag("summary-retry")) { Text("Retry") }
            }
            loaded == null -> Text("Loading...", modifier = Modifier.padding(top = 16.dp).testTag("summary-loading"))
            workout == null -> BuhatEmptyState("Workout not found", "It may have been deleted.", Modifier.testTag("summary-missing"))
            else -> SummaryContent(workout, loaded.units, loaded.globalUnit, cleanupFailed)
        }
    }
}

@Composable
private fun SummaryContent(
    workout: HistorySession,
    units: Map<String, WeightUnit>,
    globalUnit: WeightUnit,
    cleanupFailed: Boolean,
) {
    val totals = remember(workout) { workoutSummaryTotals(workout.exercises) }
    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("screen-WorkoutSummary"),
        contentPadding = PaddingValues(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            BuhatCard {
                Text(
                    workout.templateNameSnapshot,
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.testTag("summary-name"),
                )
                Text(
                    workoutDate(workout.finishedAt),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.testTag("summary-date"),
                )
                Text(
                    formatElapsed(workout.startedAt, workout.finishedAt),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.testTag("summary-duration"),
                )
                workout.note?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            }
        }
        item {
            Column {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile("Exercises", totals.exerciseCount.toString(), "summary-exercises", Modifier.weight(1f))
                    StatTile("Sets", totals.setCount.toString(), "summary-sets", Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile("Reps", totals.reps.toString(), "summary-reps", Modifier.weight(1f))
                    StatTile("Volume", formatWeight(totals.volumeKg, globalUnit), "summary-volume", Modifier.weight(1f))
                }
                Text(
                    "Working + failure sets; warmups excluded from totals.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (cleanupFailed) {
                    Text(
                        "Workout saved, but the rest timer could not be cleared.",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.testTag("summary-cleanup-error"),
                    )
                }
            }
        }
        items(workout.exercises, key = { it.sessionExerciseId }) { exercise ->
            val unit = units[exercise.exerciseId] ?: globalUnit
            val positions = remember(exercise.sets) { workingPositions(exercise.sets) }
            BuhatCard {
                Text(exercise.exerciseNameSnapshot, style = MaterialTheme.typography.titleMedium)
                exercise.note?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (exercise.sets.isEmpty()) {
                    Text(
                        "No sets logged",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    exercise.sets.forEach { set ->
                        HistorySetLine(set, unit, positions[set.id], emptySet(), tagPrefix = "summary-set")
                    }
                }
            }
        }
    }
}

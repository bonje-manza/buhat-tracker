package com.buhat.tracker.ui.screens

import android.annotation.SuppressLint
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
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
import com.buhat.tracker.timer.RestTimer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class SummaryData(
    val workout: HistorySession?,
    val gymName: String,
    val units: Map<String, WeightUnit>,
    val globalUnit: WeightUnit,
)

@Composable
fun WorkoutSummaryScreen(
    repository: BuhatRepository,
    sessionId: String,
    cleanupFailed: Boolean,
    restTimer: RestTimer,
    onBack: () -> Unit,
) {
    var attempt by remember { mutableStateOf(0) }
    var failed by remember { mutableStateOf(false) }
    var cleanupNeeded by rememberSaveable(sessionId) { mutableStateOf(cleanupFailed) }
    var clearingRest by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    @SuppressLint("ProduceStateDoesNotAssignValue") // Lint cannot see the assignment inside collect.
    val data by produceState<SummaryData?>(null, repository, sessionId, attempt) {
        value = null
        failed = false
        try {
            combine(
                repository.finishedWorkout(sessionId),
                repository.allExercises(),
                repository.settingsStore.settings,
                repository.observeGyms(),
            ) { workout, exercises, settings, gyms ->
                SummaryData(
                    workout = workout,
                    gymName = gyms.gymName(workout?.gymId),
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
    var preview by rememberSaveable(sessionId) { mutableStateOf(false) }
    if (preview && workout != null && !failed) {
        BackHandler { preview = false }
        WorkoutSharePreview(workout, loaded.units, loaded.globalUnit, onBack = { preview = false })
        return
    }
    BuhatScreen(title = "Workout summary", onBack = onBack, action = {
        if (workout != null && !failed) {
            TextButton(onClick = { preview = true }, modifier = Modifier.testTag("summary-share")) { Text("Share") }
        }
    }) {
        when {
            failed -> {
                BuhatEmptyState("Could not load workout", "Try again or go back.", Modifier.testTag("summary-error"))
                TextButton(onClick = { attempt++ }, modifier = Modifier.testTag("summary-retry")) { Text("Retry") }
            }
            loaded == null -> Text("Loading...", modifier = Modifier.padding(top = 16.dp).testTag("summary-loading"))
            workout == null -> BuhatEmptyState("Workout not found", "It may have been deleted.", Modifier.testTag("summary-missing"))
            else -> SummaryContent(workout, loaded.gymName, loaded.units, loaded.globalUnit, cleanupNeeded, clearingRest) {
                if (!clearingRest) {
                    clearingRest = true
                    scope.launch {
                        try {
                            withContext(NonCancellable) {
                                repository.clearRest()
                                restTimer.cancel()
                            }
                            cleanupNeeded = false
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            cleanupNeeded = true
                        } finally {
                            clearingRest = false
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryContent(
    workout: HistorySession,
    gymName: String,
    units: Map<String, WeightUnit>,
    globalUnit: WeightUnit,
    cleanupFailed: Boolean,
    clearingRest: Boolean,
    onRetryCleanup: () -> Unit,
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
                Text(gymName, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("summary-gym"))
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
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                        modifier = Modifier.testTag("summary-cleanup-error").semantics { liveRegion = LiveRegionMode.Polite },
                    )
                    TextButton(
                        onClick = onRetryCleanup,
                        enabled = !clearingRest,
                        modifier = Modifier.testTag("summary-cleanup-retry"),
                    ) { Text(if (clearingRest) "Clearing rest..." else "Retry timer cleanup") }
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

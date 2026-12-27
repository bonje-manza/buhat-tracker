package com.buhat.tracker.ui.screens

import android.annotation.SuppressLint
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.buhat.tracker.data.BuhatRepository
import com.buhat.tracker.data.ExerciseChoice
import com.buhat.tracker.data.local.Exercise
import com.buhat.tracker.data.local.Gym
import com.buhat.tracker.domain.HistoryExercise
import com.buhat.tracker.domain.HistorySession
import com.buhat.tracker.domain.LoggedSetRecord
import com.buhat.tracker.domain.MonthlyReport
import com.buhat.tracker.domain.SetSide
import com.buhat.tracker.domain.TrendPoint
import com.buhat.tracker.domain.WeightUnit
import com.buhat.tracker.domain.WindowStat
import com.buhat.tracker.domain.countsForProgression
import com.buhat.tracker.domain.e1rm
import com.buhat.tracker.domain.e1rmTrend
import com.buhat.tracker.domain.effectiveUnit
import com.buhat.tracker.domain.exerciseStats
import com.buhat.tracker.domain.formatWeight
import com.buhat.tracker.domain.kgToLb
import com.buhat.tracker.domain.monthlyReport
import com.buhat.tracker.domain.prSetIds
import com.buhat.tracker.domain.numberWorkingSets
import com.buhat.tracker.domain.rirLabel
import com.buhat.tracker.ui.components.BuhatCard
import com.buhat.tracker.ui.components.BuhatEmptyState
import com.buhat.tracker.ui.components.BuhatLineChart
import com.buhat.tracker.ui.components.BuhatSegmentedControl
import com.buhat.tracker.ui.components.PrBadge
import com.buhat.tracker.ui.components.SetTypeBadge
import com.buhat.tracker.ui.theme.BuhatGreen
import com.buhat.tracker.ui.theme.BuhatLightGreen
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.time.Duration
import java.time.YearMonth
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class ProgressData(
    val choices: List<ExerciseChoice>,
    val exercises: List<Exercise>,
    val unit: WeightUnit,
    val gyms: List<Gym>,
)

private data class ExerciseHistory(val exerciseId: String, val sessions: List<HistorySession>)

private enum class ProgressMode { EXERCISE, HISTORY, MONTH }

private val monthFormat = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)

data class ProgressSelection(
    val exerciseId: String,
    val gymId: String?,
    val side: SetSide? = null,
    val snapshotName: String? = null,
    val followLatestGym: Boolean = false,
) : java.io.Serializable

@Composable
fun ProgressScreen(
    repository: BuhatRepository,
    selectedLift: ProgressSelection?,
    onSelectLift: (ProgressSelection) -> Unit,
    rangeIndex: Int,
    onSelectRange: (Int) -> Unit,
    onOpenSummary: (String) -> Unit,
    monthNow: () -> ZonedDateTime = { ZonedDateTime.now() },
) {
    var attempt by remember { mutableStateOf(0) }
    var choicesFailed by remember { mutableStateOf(false) }
    var exerciseFailed by remember { mutableStateOf(false) }
    var historyFailed by remember { mutableStateOf(false) }
    @SuppressLint("ProduceStateDoesNotAssignValue") // Lint cannot see the assignment inside collect.
    val data by produceState<ProgressData?>(null, repository, attempt) {
        choicesFailed = false
        try {
            combine(repository.historyExerciseChoices(), repository.allExercises(), repository.settingsStore.settings,
                repository.observeGyms()) { choices, exercises, settings, gyms ->
                ProgressData(choices, exercises, settings.unit, gyms)
            }.collect { value = it }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            choicesFailed = true
        }
    }
    var mode by rememberSaveable { mutableStateOf(ProgressMode.EXERCISE) }
    val owner = LocalLifecycleOwner.current
    val calendar by produceState(monthNow(), mode, owner) {
        if (mode != ProgressMode.MONTH) return@produceState
        owner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (isActive) {
                val now = monthNow()
                value = now
                val next = YearMonth.from(now).plusMonths(1).atDay(1).atStartOfDay(now.zone)
                delay(Duration.between(now, next).toMillis().coerceAtLeast(1L))
            }
        }
    }
    val thisMonth = YearMonth.from(calendar)
    var pastMonth by rememberSaveable { mutableStateOf<YearMonth?>(null) }
    val month = pastMonth?.coerceAtMost(thisMonth) ?: thisMonth
    var selectedGyms by rememberSaveable(mode == ProgressMode.EXERCISE) { mutableStateOf<Map<String, String?>?>(null) }
    var choosingGym by remember(mode) { mutableStateOf(false) }
    var pickingGym by rememberSaveable { mutableStateOf(false) }
    var pickerOpen by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    val selectedExerciseId = selectedLift?.exerciseId
    var expandedId by rememberSaveable(selectedExerciseId, selectedLift?.gymId) { mutableStateOf<String?>(null) }
    var pendingDeleteId by rememberSaveable { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf(false) }
    var deleteError by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val loaded = data
    // Snapshots keep archived/deleted exercises selectable without consulting mutable library names.
    val choices = remember(loaded, selectedExerciseId, selectedLift?.snapshotName) {
        (loaded?.choices.orEmpty().map { it.exerciseId to it.exerciseName } +
            loaded?.exercises.orEmpty().filter { it.archivedAt == null }.map { it.id to it.name } +
            listOfNotNull(selectedLift?.snapshotName?.let { selectedLift.exerciseId to it }))
            .distinctBy { it.first }
    }
    // Prefer an exercise that has data when no explicit selection exists; skipped first exercises still stay pickable.
    val loggedIds = remember(loaded?.choices) {
        loaded?.choices.orEmpty().filter { it.hasSets }.mapTo(HashSet()) { it.exerciseId }
    }
    val selected = choices.firstOrNull { it.first == selectedExerciseId }
        ?: choices.firstOrNull { it.first in loggedIds }
        ?: choices.firstOrNull()
    val exerciseId = selected?.first.orEmpty()
    @SuppressLint("ProduceStateDoesNotAssignValue") // Lint cannot see the assignment inside collect.
    val exerciseHistory by produceState<ExerciseHistory?>(null, repository, exerciseId, attempt) {
        exerciseFailed = false
        if (exerciseId.isEmpty()) {
            value = ExerciseHistory("", emptyList())
            return@produceState
        }
        try {
            repository.historyForExercise(exerciseId).collect { value = ExerciseHistory(exerciseId, it) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            exerciseFailed = true
        }
    }
    @SuppressLint("ProduceStateDoesNotAssignValue") // Lint cannot see the assignment inside collect.
    val wholeHistory by produceState<List<HistorySession>?>(null, repository, mode == ProgressMode.EXERCISE, attempt) {
        historyFailed = false
        value = null
        if (mode == ProgressMode.EXERCISE) return@produceState
        try {
            repository.history().flowOn(Dispatchers.Default).collect { value = it.asReversed() }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            historyFailed = true
        }
    }
    val loadError = choicesFailed || if (mode == ProgressMode.EXERCISE) exerciseFailed else historyFailed
    val sessions = wholeHistory
    val report = if (mode == ProgressMode.MONTH && loaded != null && sessions != null && !loadError) {
        key(month, calendar) {
            val result by produceState<MonthlyReport?>(null, sessions, loaded.exercises) {
                value = withContext(Dispatchers.Default) {
                    val muscles = loaded.exercises.associate { it.id to it.muscleGroup }
                    monthlyReport(sessions, muscles, month, calendar.zone, monthNow().toInstant().toEpochMilli())
                }
            }
            result
        }
    } else null
    val historyRows = exerciseHistory?.takeIf { it.exerciseId == exerciseId }
    val lift = selectedLift?.takeIf { it.exerciseId == exerciseId }
        ?: ProgressSelection(exerciseId, null, followLatestGym = true)
    // Restore can remove a named gym. An explicit Unassigned choice is always valid.
    val missingGym = loaded != null && lift.gymId != null && loaded.gyms.none { it.id == lift.gymId }
    val current = if (missingGym) lift.copy(gymId = null, side = null, followLatestGym = true) else lift
    if (missingGym) LaunchedEffect(current) { onSelectLift(current) }
    val gymId = if (current.followLatestGym) historyRows?.sessions?.lastOrNull()?.gymId else current.gymId
    val history = remember(historyRows, gymId) { historyRows?.sessions.orEmpty().filter { it.gymId == gymId } }
    val unit = loaded?.unit ?: WeightUnit.KG
    val exerciseRow = loaded?.exercises?.firstOrNull { it.id == exerciseId }
    val exerciseUnit = exerciseRow?.effectiveUnit(unit) ?: unit
    val latestSide = history.flatMap { it.exercises }.flatMap { it.sets }
        .filter { it.side != null }.maxByOrNull { it.completedAt }?.side ?: SetSide.LEFT
    val side = (current.side ?: latestSide)
        .takeIf { exerciseRow?.isUnilateral == true }
    val ranges = listOf("1M", "3M", "1Y", "All")
    val rangeDays = listOf(30, 90, 365, null)[rangeIndex]
    val now = System.currentTimeMillis()
    val summary = remember(history, exerciseId, side) { exerciseStats(history, exerciseId, side) }
    // The loaded rows only hold the selected exercise, so these set ids are its all-time PRs.
    val prs = remember(history) { prSetIds(history) }
    val allPrs = if (mode == ProgressMode.HISTORY) remember(sessions) { prSetIds(sessions.orEmpty()) } else emptySet()
    val units = remember(loaded?.exercises, unit) {
        loaded?.exercises.orEmpty().associate { it.id to it.effectiveUnit(unit) }
    }
    val workouts = remember(history, exerciseId) {
        history.asReversed().filter { session -> session.exercises.any { it.exerciseId == exerciseId && it.sets.isNotEmpty() } }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("screen-Progress"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Text("Strength trends", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            Text("Progress", style = MaterialTheme.typography.headlineMedium)
        }
        item {
            BuhatSegmentedControl(listOf("Exercise", "History", "Month"), mode.ordinal, { mode = ProgressMode.entries[it] })
        }
        if (mode == ProgressMode.MONTH) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { pastMonth = month.minusMonths(1) }, modifier = Modifier.testTag("month-previous")) {
                        Text("Previous")
                    }
                    Text(month.format(monthFormat), Modifier.weight(1f), textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = { pastMonth = month.plusMonths(1).takeIf { it < thisMonth } },
                        enabled = month < thisMonth, modifier = Modifier.testTag("month-next")) { Text("Next") }
                }
                Text(if (month == thisMonth) "In progress" else "Compared with ${month.minusMonths(1).format(monthFormat)}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            }
        }
        if (loadError) {
            item {
                Text("Could not load progress.", color = MaterialTheme.colorScheme.error)
                TextButton(onClick = { attempt++ }, modifier = Modifier.testTag("progress-retry")) { Text("Retry") }
            }
        } else if (loaded == null || when (mode) {
            ProgressMode.EXERCISE -> historyRows == null
            ProgressMode.HISTORY -> sessions == null
            ProgressMode.MONTH -> report == null
        }) {
            item { Text("Loading...", modifier = Modifier.testTag("progress-loading")) }
        } else if (report != null) {
            item { MonthTotals(report, unit) }
            if (report.current.workingSets == 0) {
                item { BuhatEmptyState("No workouts this month", "No working or failure sets recorded.", Modifier.testTag("month-empty")) }
            } else {
                item {
                    BuhatCard {
                        Text("Sets by muscle group", style = MaterialTheme.typography.titleMedium)
                        for ((muscle, count) in report.setsByMuscle) {
                            val share = String.format(Locale.US, "%.1f%%", 100.0 * count / report.current.workingSets)
                            val sets = if (count == 1) "1 set" else "$count sets"
                            Text("$muscle · $sets · $share", Modifier.padding(top = 8.dp))
                        }
                    }
                }
            }
        } else if (mode == ProgressMode.HISTORY) {
            val historyWorkouts = sessions.orEmpty()
            val selection = selectedGyms
            if (historyWorkouts.isEmpty()) {
                item { BuhatEmptyState("No workouts yet", "Finish a workout to see it here.", Modifier.testTag("workout-history-empty")) }
            } else if (selection == null) {
                item {
                    OutlinedButton(onClick = { selectedGyms = emptyMap(); expandedId = null },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("gym-select")) {
                        Text("Assign gym")
                    }
                }
            } else {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(onClick = { choosingGym = true }, enabled = selection.isNotEmpty(),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("gym-apply")) {
                            Text("Choose gym (${selection.size})")
                        }
                        TextButton(onClick = { selectedGyms = null }, modifier = Modifier.testTag("gym-select-cancel")) {
                            Text("Cancel")
                        }
                    }
                }
            }
            items(historyWorkouts, key = { it.id }) { workout ->
                val expanded = expandedId == workout.id
                WholeWorkoutCard(workout, units, unit, allPrs, expanded,
                    gymName = loaded.gyms.gymName(workout.gymId),
                    checked = selection?.containsKey(workout.id),
                    onToggle = {
                        val current = selectedGyms
                        if (current == null) expandedId = if (expanded) null else workout.id
                        else selectedGyms = if (workout.id in current) current - workout.id
                        else current + (workout.id to workout.gymId)
                    },
                    onViewSummary = { onOpenSummary(workout.id) },
                    onDelete = { pendingDeleteId = workout.id; deleteError = null })
            }
        } else {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { pickerOpen = true },
                        modifier = Modifier.weight(1.5f).heightIn(min = 48.dp).testTag("progress-exercise-picker"),
                    ) { Text(selected?.second ?: "Choose exercise", maxLines = 2, overflow = TextOverflow.Ellipsis) }
                    val gymLabel = loaded.gyms.gymName(gymId)
                    OutlinedButton(
                        onClick = { pickingGym = true },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            .semantics { contentDescription = "Gym: $gymLabel" }
                            .testTag("progress-gym-picker"),
                    ) { Text(gymLabel, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                }
            }
            item {
                BuhatCard {
                    if (side != null) {
                        BuhatSegmentedControl(listOf("Left", "Right"), side.ordinal, {
                            onSelectLift(current.copy(side = SetSide.entries[it]))
                        }, selectedColor = MaterialTheme.colorScheme.secondary,
                            selectedContentColor = MaterialTheme.colorScheme.onSecondary)
                        Spacer(Modifier.height(12.dp))
                    }
                    Text("Estimated 1RM", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    StrengthTrend(e1rmTrend(history, exerciseId, rangeDays, now, side), selected?.second.orEmpty(), ranges[rangeIndex], exerciseUnit, "progress") {
                        BuhatSegmentedControl(ranges, rangeIndex, onSelectRange,
                            selectedColor = MaterialTheme.colorScheme.secondary,
                            selectedContentColor = MaterialTheme.colorScheme.onSecondary)
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile("Best e1RM", summary.bestE1rm?.let { analyticsWeight(it, exerciseUnit) } ?: "—", "progress-best", Modifier.weight(1f))
                    StatTile("Heaviest set", summary.heaviestSet?.let { "${formatWeight(it.weightKg, exerciseUnit)} × ${it.reps}" } ?: "—", "progress-heaviest", Modifier.weight(1f))
                    StatTile("Sessions", summary.sessionCount.toString(), "progress-sessions", Modifier.weight(1f))
                }
            }
            item {
                Text("Past workouts", style = MaterialTheme.typography.titleLarge)
                Text("All time · tap to expand", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            }
            if (workouts.isEmpty()) {
                item { BuhatEmptyState("No workouts for this exercise", "Log it in a finished workout.", Modifier.testTag("progress-empty")) }
            }
            items(workouts, key = { it.id }) { workout ->
                val occurrences = workout.exercises.filter { it.exerciseId == exerciseId }
                val exercise = occurrences.first().copy(sets = occurrences.flatMap { it.sets })
                val expanded = expandedId == workout.id
                WorkoutHistoryCard(workout, exercise, exerciseUnit, prs, side, expanded,
                    onToggle = { expandedId = if (expanded) null else workout.id },
                    onDelete = { pendingDeleteId = workout.id; deleteError = null })
            }
        }
    }

    val selection = selectedGyms
    if (choosingGym && selection != null && loaded != null) {
        GymPickerDialog(repository, loaded.gyms, onDismiss = { choosingGym = false }, workoutCount = selection.size) { gymId ->
            repository.assignGym(selection.keys, gymId, selection)
            choosingGym = false
            selectedGyms = null
        }
    }
    if (pickingGym && loaded != null) {
        GymPickerDialog(repository, loaded.gyms, onDismiss = { pickingGym = false }) { id ->
            onSelectLift(current.copy(gymId = id, side = null, followLatestGym = false))
            pickingGym = false
        }
    }
    if (pickerOpen) {
        AlertDialog(
            onDismissRequest = { pickerOpen = false },
            title = { Text("Choose exercise") },
            text = {
                Column {
                    OutlinedTextField(query, { query = it }, label = { Text("Search exercises") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("progress-exercise-search"))
                    val matches = choices.filter { it.second.contains(query, ignoreCase = true) }.sortedBy { it.second }
                    LazyColumn(Modifier.heightIn(max = 360.dp)) {
                        if (matches.isEmpty()) item { Text("No matching exercises", Modifier.padding(16.dp)) }
                        items(matches, key = { it.first }) { (id, name) ->
                            TextButton(onClick = {
                                onSelectLift(if (id == exerciseId) current else
                                    current.copy(exerciseId = id, side = null, snapshotName = null))
                                pickerOpen = false
                                query = ""
                            },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("progress-pick-$id")) {
                                Text(name)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { pickerOpen = false }, modifier = Modifier.testTag("progress-picker-close")) { Text("Close") } },
        )
    }
    val pending = (history + wholeHistory.orEmpty()).firstOrNull { it.id == pendingDeleteId }
    if (pending != null) {
        AlertDialog(
            onDismissRequest = { if (!deleting) pendingDeleteId = null },
            title = { Text("Delete workout?") },
            text = {
                Column {
                    Text("Delete ${pending.templateNameSnapshot} from ${workoutDate(pending.finishedAt)} and all its sets? This cannot be undone.")
                    deleteError?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("history-delete-error")) }
                }
            },
            confirmButton = {
                TextButton(enabled = !deleting, modifier = Modifier.testTag("confirm-delete-workout"), onClick = {
                    deleting = true
                    deleteError = null
                    scope.launch {
                        try {
                            repository.deleteFinishedSession(pending.id)
                            pendingDeleteId = null
                            expandedId = null
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            deleteError = "Could not delete workout. Try again."
                        } finally {
                            deleting = false
                        }
                    }
                }) { Text(if (deleting) "Deleting..." else "Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteId = null }, enabled = !deleting, modifier = Modifier.testTag("cancel-delete-workout")) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun WorkoutHistoryCard(
    workout: HistorySession,
    exercise: HistoryExercise,
    unit: WeightUnit,
    prs: Set<String>,
    side: SetSide?,
    expanded: Boolean,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
) {
    val working = exercise.sets.filter { it.setType.countsForProgression && it.side == side }
    val best = working.filter { e1rm(it.weightKg, it.reps) != null }.maxByOrNull { e1rm(it.weightKg, it.reps)!! }
        ?: working.maxWithOrNull(compareBy<LoggedSetRecord> { it.weightKg }.thenBy { it.reps })
    BuhatCard {
        Column(Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onToggle)
            .semantics { stateDescription = if (expanded) "Expanded" else "Collapsed" }
            .testTag("history-${workout.id}")) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(best?.let { "${formatWeight(it.weightKg, unit)} × ${it.reps}" }
                    ?: if (exercise.sets.any { it.side == side }) "Warmup sets only" else "No sets for this side",
                    style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                if (exercise.sets.any { it.side == side && it.id in prs }) PrBadge(Modifier.testTag("history-pr-${workout.id}"))
            }
            Text("${workoutDate(workout.finishedAt)} · ${workout.templateNameSnapshot}", color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium)
            Text("e1RM ${best?.let { e1rm(it.weightKg, it.reps) }?.let { analyticsWeight(it, unit) } ?: "—"}",
                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
        if (expanded) {
            Spacer(Modifier.height(8.dp))
            val positions = remember(exercise.sets) { workingPositions(exercise.sets) }
            exercise.sets.forEach { set -> HistorySetLine(set, unit, positions[set.id], prs) }
            TextButton(onClick = onDelete, modifier = Modifier.testTag("delete-workout-${workout.id}")) { Text("Delete workout") }
        }
    }
}

@Composable
private fun WholeWorkoutCard(
    workout: HistorySession,
    units: Map<String, WeightUnit>,
    globalUnit: WeightUnit,
    prs: Set<String>,
    expanded: Boolean,
    gymName: String,
    checked: Boolean?,
    onToggle: () -> Unit,
    onViewSummary: () -> Unit,
    onDelete: () -> Unit,
) {
    BuhatCard {
        val action = if (checked == null) {
            Modifier.clickable(role = Role.Button, onClick = onToggle)
                .semantics { stateDescription = if (expanded) "Expanded" else "Collapsed" }
        } else {
            Modifier.toggleable(checked, role = Role.Checkbox, onValueChange = { onToggle() })
        }
        Column(Modifier.fillMaxWidth().heightIn(min = 48.dp).then(action).testTag("workout-history-${workout.id}")) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (checked != null) Checkbox(checked = checked, onCheckedChange = null)
                Text(workout.templateNameSnapshot, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                if (workout.exercises.any { exercise -> exercise.sets.any { it.id in prs } }) {
                    PrBadge(Modifier.testTag("workout-history-pr-${workout.id}"))
                }
            }
            Text(workoutDate(workout.finishedAt), color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium)
            Text(gymName, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("history-gym-${workout.id}"))
            workout.note?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        }
        if (expanded) {
            workout.exercises.forEach { exercise ->
                Spacer(Modifier.height(12.dp))
                Text(exercise.exerciseNameSnapshot, style = MaterialTheme.typography.titleSmall)
                exercise.note?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                val unit = units[exercise.exerciseId] ?: globalUnit
                val positions = remember(exercise.sets) { workingPositions(exercise.sets) }
                exercise.sets.forEach { set -> HistorySetLine(set, unit, positions[set.id], prs) }
            }
            TextButton(onClick = onViewSummary, modifier = Modifier.testTag("view-summary-${workout.id}")) { Text("View summary") }
            TextButton(onClick = onDelete, modifier = Modifier.testTag("delete-workout-${workout.id}")) { Text("Delete workout") }
        }
    }
}

@Composable
internal fun HistorySetLine(
    set: LoggedSetRecord,
    unit: WeightUnit,
    position: Int?,
    prs: Set<String>,
    tagPrefix: String = "history-set",
) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp).semantics(mergeDescendants = true) {}
        .testTag("$tagPrefix-${set.id}"), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        set.sideLabel(position)?.let { Text(it) }
        SetTypeBadge(set.setType)
        Column(Modifier.weight(1f)) {
            Text(set.weightAndReps(unit))
            set.rir?.let { Text("RIR ${rirLabel(it)}", style = MaterialTheme.typography.bodySmall) }
        }
        if (set.id in prs) PrBadge()
    }
}

internal fun LoggedSetRecord.sideLabel(position: Int?): String? =
    side?.let { "${if (it == SetSide.LEFT) "L" else "R"}${position ?: ""}" }

internal fun LoggedSetRecord.weightAndReps(unit: WeightUnit): String = "${formatWeight(weightKg, unit)} × $reps"

internal fun workingPositions(sets: List<LoggedSetRecord>): Map<String, Int> =
    SetSide.entries.flatMap { numberWorkingSets(sets, it) }.associate { it.set.id to it.position }

@Composable
internal fun StrengthTrend(
    points: List<TrendPoint>,
    exerciseName: String,
    rangeLabel: String,
    unit: WeightUnit,
    tagPrefix: String,
    controls: @Composable () -> Unit = {},
) {
    val first = points.firstOrNull()
    val last = points.lastOrNull()
    val change = if (first != null && last != null) last.e1rm - first.e1rm else 0.0
    val changeText = "${if (change > 0) "+" else ""}${analyticsWeight(change, unit)} (${signedPercent(if (first != null) change / first.e1rm * 100 else 0.0)})"
    if (last != null) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(analyticsWeight(last.e1rm, unit), style = MaterialTheme.typography.headlineLarge,
                modifier = Modifier.weight(1f).testTag("$tagPrefix-trend-latest"))
            Text(changeText, color = changeColor(change), textAlign = androidx.compose.ui.text.style.TextAlign.End,
                modifier = Modifier.weight(1f).testTag("$tagPrefix-trend-change"))
        }
    }
    Spacer(Modifier.height(12.dp))
    controls()
    if (first == null || last == null) {
        BuhatEmptyState("No data in range", "Finish a working or failure set with weight and reps to see estimated 1RM.",
            Modifier.testTag("$tagPrefix-trend-empty"))
    } else {
        val summary = "$exerciseName, $rangeLabel: ${points.size} ${if (points.size == 1) "session" else "sessions"}. " +
            "First ${analyticsWeight(first.e1rm, unit)}, latest ${analyticsWeight(last.e1rm, unit)}. Change $changeText."
        Spacer(Modifier.height(12.dp))
        BuhatLineChart(points.map { if (unit == WeightUnit.LB) kgToLb(it.e1rm) else it.e1rm }, summary,
            Modifier.height(144.dp).testTag("$tagPrefix-chart"))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(workoutDate(first.atMillis), style = MaterialTheme.typography.bodySmall)
            if (first != last) Text(workoutDate(last.atMillis), style = MaterialTheme.typography.bodySmall)
        }
        Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun MonthTotals(report: MonthlyReport, unit: WeightUnit) {
    val current = report.current
    val prior = report.previous
    fun countChange(value: Int, was: Int?) = was?.let {
        "Was $it (${if (value > it) "+" else ""}${value - it})"
    }
    val volumeChange = prior?.let {
        val delta = current.volumeKg - it.volumeKg
        val change = formatWeight(delta, unit)
        val sign = if (delta > 0 && change != formatWeight(0.0, unit)) "+" else ""
        "Was ${formatWeight(it.volumeKg, unit)} ($sign$change)"
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile("Workouts", current.workouts.toString(), "month-workouts", Modifier.weight(1f),
                comparison = countChange(current.workouts, prior?.workouts))
            StatTile("Working sets", current.workingSets.toString(), "month-sets", Modifier.weight(1f),
                comparison = countChange(current.workingSets, prior?.workingSets))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile("Volume", formatWeight(current.volumeKg, unit), "month-volume", Modifier.weight(1f),
                comparison = volumeChange)
            StatTile("PR sets", current.prSets.toString(), "month-prs", Modifier.weight(1f),
                comparison = countChange(current.prSets, prior?.prSets))
        }
    }
}

@Composable
internal fun StatTile(
    label: String, value: String, tag: String, modifier: Modifier, stat: WindowStat? = null, comparison: String? = null,
) {
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainerLow).padding(12.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.testTag("$tag-value"))
        if (comparison != null) {
            Text(comparison, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (stat != null) {
            Text(stat.deltaPercent?.let(::signedPercent) ?: "vs prior 4", style = MaterialTheme.typography.bodyMedium,
                color = changeColor(stat.deltaPercent ?: 0.0), modifier = Modifier.testTag("$tag-delta"))
        }
    }
}

internal fun analyticsWeight(kg: Double, unit: WeightUnit): String =
    formatWeight(if (unit == WeightUnit.KG) BigDecimal.valueOf(kg).setScale(1, RoundingMode.HALF_UP).toDouble() else kg, unit)

private fun signedPercent(value: Double): String =
    "${if (value > 0) "+" else ""}${BigDecimal.valueOf(value).setScale(1, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()}%"

@Composable
private fun changeColor(value: Double): Color = when {
    value <= 0 -> MaterialTheme.colorScheme.onSurfaceVariant
    MaterialTheme.colorScheme.surface.luminance() > 0.5f -> BuhatLightGreen
    else -> BuhatGreen
}

internal fun workoutDate(at: Long): String = SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(at))

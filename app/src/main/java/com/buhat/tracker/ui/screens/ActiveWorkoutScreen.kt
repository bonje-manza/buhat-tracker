package com.buhat.tracker.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.buhat.tracker.data.BuhatRepository
import com.buhat.tracker.data.NoWorkingSetsException
import com.buhat.tracker.data.SessionValidationException
import com.buhat.tracker.data.Settings
import com.buhat.tracker.data.WorkoutNoteRemovalRequired
import com.buhat.tracker.data.local.Exercise
import com.buhat.tracker.data.local.LoggedSet
import com.buhat.tracker.data.local.PendingWarmup
import com.buhat.tracker.data.local.SessionExercise
import com.buhat.tracker.data.local.WorkoutSession
import com.buhat.tracker.data.local.WorkoutStatus
import com.buhat.tracker.data.replacedFor
import com.buhat.tracker.data.toRecord
import com.buhat.tracker.domain.HistorySession
import com.buhat.tracker.domain.LoggedSetRecord
import com.buhat.tracker.domain.MAX_NOTE_LENGTH
import com.buhat.tracker.domain.Prefill
import com.buhat.tracker.domain.SetSide
import com.buhat.tracker.domain.SetType
import com.buhat.tracker.domain.TrainingLevel
import com.buhat.tracker.domain.WarmupStep
import com.buhat.tracker.domain.WeightUnit
import com.buhat.tracker.domain.compareWorkingSets
import com.buhat.tracker.domain.consecutiveStalls
import com.buhat.tracker.domain.defaultSide
import com.buhat.tracker.domain.countsForProgression
import com.buhat.tracker.domain.effectiveUnit
import com.buhat.tracker.domain.exerciseSetsInSession
import com.buhat.tracker.domain.formatElapsed
import com.buhat.tracker.domain.formatRest
import com.buhat.tracker.domain.formatWeight
import com.buhat.tracker.domain.formatWeightValue
import com.buhat.tracker.domain.lbToKg
import com.buhat.tracker.domain.nextTarget
import com.buhat.tracker.domain.numberWorkingSets
import com.buhat.tracker.domain.prefillFor
import com.buhat.tracker.domain.restRemainingMillis
import com.buhat.tracker.domain.restDeadlineElapsed
import com.buhat.tracker.domain.rirLabel
import com.buhat.tracker.domain.sourceSessionFor
import com.buhat.tracker.domain.sourceSetForPosition
import com.buhat.tracker.domain.validateSet
import com.buhat.tracker.domain.warmupLoadInUnit
import com.buhat.tracker.domain.warmupRamp
import com.buhat.tracker.domain.weightIncrementKg
import com.buhat.tracker.timer.RestTimer
import com.buhat.tracker.ui.components.BuhatCard
import com.buhat.tracker.ui.components.BuhatChoiceChip
import com.buhat.tracker.ui.components.BuhatEmptyState
import com.buhat.tracker.ui.components.BuhatSegmentedControl
import com.buhat.tracker.ui.components.SetTypeBadge
import com.buhat.tracker.ui.components.label
import com.buhat.tracker.ui.theme.BuhatGreen
import com.buhat.tracker.ui.theme.BuhatLightGreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val SET_TYPES = listOf(SetType.WARMUP, SetType.WORKING, SetType.FAILURE)
private val SET_TYPE_LABELS = SET_TYPES.map { it.label }
private val RIR_CHOICES = listOf(0, 1, 2, 3, 4)
private val SIDE_LABELS = listOf("Left", "Right")

@Composable
fun ActiveWorkoutScreen(
    repository: BuhatRepository,
    restTimer: RestTimer,
    onStartWorkout: () -> Unit,
    onOpenSummary: (String, Boolean) -> Unit,
    onProgressRequested: ((ProgressSelection?) -> Unit)? = null,
) {
    var session by remember(repository) { mutableStateOf<WorkoutSession?>(null) }
    var sessionLoaded by remember(repository) { mutableStateOf(false) }
    LaunchedEffect(repository) {
        repository.activeSession().collect {
            session = it
            sessionLoaded = true
        }
    }
    val notes: WorkoutNotes = viewModel(key = "workout-notes-${session?.id}")
    val scope = rememberCoroutineScope()
    var finishPromptOpen by remember { mutableStateOf(false) }
    var finishError by remember { mutableStateOf<String?>(null) }
    var finishing by remember { mutableStateOf(false) }

    fun finish(updateTemplate: Boolean, onNoWorkingSets: () -> Unit) {
        val id = session?.id ?: return
        if (finishing) return
        finishing = true
        finishError = null
        scope.launch(Dispatchers.Main.immediate) {
            var cleanupFailed = false
            try {
                withContext(NonCancellable) {
                    repository.finishSession(id, updateTemplate)
                    check(repository.session(id)?.status == WorkoutStatus.FINISHED) {
                        "Workout was not saved. Try again."
                    }
                    try {
                        restTimer.cancel()
                    } catch (_: Exception) {
                        cleanupFailed = true
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: NoWorkingSetsException) {
                finishPromptOpen = false
                onNoWorkingSets()
                return@launch
            } catch (e: Exception) {
                val saved = runCatching {
                    repository.session(id)?.status == WorkoutStatus.FINISHED
                }.getOrDefault(false)
                if (saved) {
                    cleanupFailed = true
                } else {
                    finishError = e.message ?: "Could not finish the workout."
                    return@launch
                }
            } finally {
                finishing = false
            }
            finishPromptOpen = false
            onOpenSummary(id, cleanupFailed)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .testTag("screen-Active")
            .imePadding()
            .padding(horizontal = 16.dp),
    ) {
        Spacer(Modifier.height(24.dp))
        val current = session
        if (!sessionLoaded) {
            Text("Loading...")
        } else if (current == null) {
            if (onProgressRequested != null) SideEffect { onProgressRequested(null) }
            Text(
                text = "Active",
                color = MaterialTheme.colorScheme.onBackground,
                style = MaterialTheme.typography.headlineLarge,
            )
            Column(Modifier.testTag("active-empty")) {
                BuhatEmptyState("No active workout", "Start a workout from Workouts.")
            }
            Button(onClick = onStartWorkout, modifier = Modifier.fillMaxWidth()) {
                Text("Go to Workouts")
            }
        } else key(current.id) {
            ActiveSession(
                repository = repository,
                restTimer = restTimer,
                session = current,
                onProgressRequested = onProgressRequested,
                notes = notes,
                finishPromptOpen = finishPromptOpen,
                finishError = finishError,
                finishing = finishing,
                onFinishPromptOpen = {
                    finishError = null
                    finishPromptOpen = true
                },
                onFinishPromptDismiss = {
                    finishPromptOpen = false
                    finishError = null
                },
                onFinish = { updateTemplate, onNoWorkingSets -> finish(updateTemplate, onNoWorkingSets) },
            )
        }
    }
}

@Composable
private fun ActiveSession(
    repository: BuhatRepository,
    restTimer: RestTimer,
    session: WorkoutSession,
    onProgressRequested: ((ProgressSelection?) -> Unit)?,
    notes: WorkoutNotes,
    finishPromptOpen: Boolean,
    finishError: String?,
    finishing: Boolean,
    onFinishPromptOpen: () -> Unit,
    onFinishPromptDismiss: () -> Unit,
    onFinish: (Boolean, () -> Unit) -> Unit,
) {
    val rows by remember(session.id) { repository.sessionExercises(session.id) }.collectAsState(null)
    val exercises = rows.orEmpty()
    val library by remember(repository) { repository.exercises() }.collectAsState(emptyList())
    val gyms by remember(repository) { repository.observeGyms() }.collectAsState(null)
    val profile by remember(repository) { repository.profileStore.profile }.collectAsState(null)
    var selectedId by rememberSaveable(session.id) { mutableStateOf<String?>(null) }
    val selected = exercises.firstOrNull { it.id == selectedId } ?: exercises.firstOrNull()
    val settingsResult by remember(repository) { repository.settingsStore.settings }
        .collectAsState<Settings, Settings?>(null)
    val settings = settingsResult ?: Settings()
    val restEndsAt = settingsResult?.restEndsAt
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    // Null means loading. A deleted exercise and an empty set list are valid results.
    var details by remember(selected?.id, selected?.exerciseId) {
        mutableStateOf<Pair<Exercise?, List<LoggedSet>>?>(null)
    }
    LaunchedEffect(selected?.id, selected?.exerciseId) {
        val row = selected ?: return@LaunchedEffect
        combine(repository.observeExercise(row.exerciseId), repository.loggedSets(row.id), ::Pair)
            .collect { details = it }
    }
    val exerciseRow = details?.first
    val sets = details?.second.orEmpty()
    var candidates by remember(selected?.exerciseId, session.gymId) {
        mutableStateOf<List<HistorySession>?>(null)
    }
    LaunchedEffect(selected?.exerciseId, session.gymId) {
        val row = selected ?: return@LaunchedEffect
        repository.latestHistoryForExercise(row.exerciseId, session.templateIdSnapshot, session.gymId)
            .collect { candidates = it }
    }
    val history = candidates.orEmpty()
    var exerciseHistory by remember(selected?.exerciseId) {
        mutableStateOf<List<HistorySession>?>(null)
    }
    LaunchedEffect(selected?.exerciseId) {
        val row = selected ?: return@LaunchedEffect
        repository.historyForExercise(row.exerciseId).collect { exerciseHistory = it }
    }

    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    var elapsedNow by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    var pickerOpen by remember { mutableStateOf(false) }
    var pickerReplacing by remember { mutableStateOf(false) }
    var pickerQuery by remember { mutableStateOf("") }
    var pendingAdd by remember { mutableStateOf<Exercise?>(null) }
    var editOpen by remember { mutableStateOf(false) }
    var dialogError by remember { mutableStateOf<String?>(null) }
    var structureError by remember { mutableStateOf<String?>(null) }
    var noteRemoval by remember(session.id) { mutableStateOf<NoteRemovalPrompt?>(null) }
    var alarmAccessAsked by rememberSaveable(session.id) { mutableStateOf(false) }
    var alarmAccessDenied by remember { mutableStateOf(false) }
    var permissionDenied by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val alarmPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        if (!restTimer.canScheduleExactAlarms()) {
            alarmAccessDenied = true
        } else {
            settings.restEndsAt
                ?.takeIf { it > System.currentTimeMillis() }
                ?.let { endsAt ->
                    scope.launch {
                        withContext(NonCancellable) {
                            if (!restTimer.start(endsAt)) alarmAccessDenied = true
                        }
                    }
                }
        }
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (!granted) {
            permissionDenied = true
        } else {
            scope.launch {
                withContext(NonCancellable) {
                    repository.settingsStore.settings.first().restEndsAt
                        ?.takeIf { it > System.currentTimeMillis() }
                        ?.let { restTimer.start(it) }
                }
            }
        }
    }

    LaunchedEffect(session.id, restEndsAt) {
        if (restEndsAt != null && restEndsAt > System.currentTimeMillis() &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED &&
            !repository.settingsStore.notificationPermissionRequested.first()
        ) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            withContext(NonCancellable) {
                repository.settingsStore.markNotificationPermissionRequested()
            }
        }
    }

    LaunchedEffect(session.id) {
        while (true) {
            now = System.currentTimeMillis()
            elapsedNow = SystemClock.elapsedRealtime()
            delay(1_000)
        }
    }

    val restElapsedDeadline = remember(restEndsAt) {
        restEndsAt?.let { restDeadlineElapsed(it, System.currentTimeMillis(), SystemClock.elapsedRealtime()) }
            ?: 0L
    }
    val restRemaining = restRemainingMillis(restElapsedDeadline, elapsedNow)
    // The persisted end time is the only timer state: restarting the app re-arms the same alarm.
    LaunchedEffect(session.id, restEndsAt, settingsResult != null) {
        if (settingsResult == null) return@LaunchedEffect
        when {
            restEndsAt == null -> withContext(NonCancellable) { restTimer.cancel() }
            restEndsAt > System.currentTimeMillis() && !restTimer.canScheduleExactAlarms() -> {
                if (!alarmAccessAsked) {
                    alarmAccessAsked = true
                    alarmPermissionLauncher.launch(restTimer.exactAlarmPermissionIntent())
                } else {
                    alarmAccessDenied = true
                }
            }
            restEndsAt > System.currentTimeMillis() -> {
                withContext(NonCancellable) {
                    if (!restTimer.start(restEndsAt)) alarmAccessDenied = true
                }
            }
            else -> withContext(NonCancellable) {
                if (repository.completeRest(restEndsAt)) restTimer.cancel()
            }
        }
    }

    val unilateral = exerciseRow?.isUnilateral == true
    // Replacing an unlogged exercise keeps its occurrence ID.
    val sideChoice = selected?.let {
        rememberSaveable(it.id, it.exerciseId) { mutableStateOf<SetSide?>(null) }
    }
    var sideChoiceSetId by rememberSaveable(session.id) { mutableStateOf<String?>(null) }

    val records = sets.map { it.toRecord() }
    val autoSide = defaultSide(records)
    val side = sideChoice?.value?.takeIf { sideChoiceSetId == sets.lastOrNull()?.id } ?: autoSide
    val activeSide = side.takeIf { unilateral }
    if (onProgressRequested != null && (rows?.isEmpty() == true || details != null)) {
        SideEffect {
            onProgressRequested(selected?.let {
                ProgressSelection(it.exerciseId, session.gymId, activeSide, it.exerciseNameSnapshot)
            })
        }
    }
    val workingCount = numberWorkingSets(records, activeSide).size
    val position = workingCount + 1
    val source = selected?.let {
        sourceSetForPosition(
            history = history,
            exerciseId = it.exerciseId,
            position = position,
            source = settings.previousSetSource,
            templateIdSnapshot = session.templateIdSnapshot,
            side = activeSide,
        )
    }
    val unit = exerciseRow?.effectiveUnit(settings.unit) ?: settings.unit
    val target = selected?.let { nextTarget(source, it.repMin, it.repMax, unit) }
    // Follow corrections until the user edits this position, then keep that draft across warm-up logs.
    var draftSource by remember(selected?.id, selected?.exerciseId, activeSide, position) {
        mutableStateOf<Prefill?>(null)
    }
    val prefill = draftSource ?: prefillFor(source, records.lastOrNull { it.side == activeSide }, activeSide)
    val referenceSession = selected?.let {
        sourceSessionFor(history, it.exerciseId, settings.previousSetSource, session.templateIdSnapshot)
    }
    val referenceSets = if (selected == null || referenceSession == null) emptyList()
    else exerciseSetsInSession(referenceSession, selected.exerciseId)
    val setProgress = compareWorkingSets(referenceSets, records)
    val stallCount = remember(
        exerciseHistory,
        selected?.exerciseId,
        session.gymId,
        settings.previousSetSource,
        session.templateIdSnapshot,
    ) {
        val row = selected
        val finished = exerciseHistory
        if (row == null || finished == null) null
        else consecutiveStalls(
            history = finished,
            exerciseId = row.exerciseId,
            gymId = session.gymId,
            source = settings.previousSetSource,
            templateIdSnapshot = session.templateIdSnapshot,
        )
    }
    val arrowColor = if (MaterialTheme.colorScheme.surface.luminance() > 0.5f) BuhatLightGreen else BuhatGreen
    val level = profile?.trainingLevel
    val threshold = if (level == TrainingLevel.BEGINNER) 2 else 4
    val plateauWarning = stallCount
        ?.takeIf { level != null && it >= threshold && setProgress.values.none { progress -> progress.improved } }
        ?.let { "No increase in $it workouts at this gym" }
    val feedback = if (profile != null && level == null) {
        "Set your training level in Profile for plateau alerts."
    } else {
        plateauWarning
    }
    var referenceExpanded by rememberSaveable(session.id) { mutableStateOf(true) }
    var lastReferenceExerciseId by rememberSaveable(session.id) { mutableStateOf<String?>(null) }
    LaunchedEffect(selected?.id) {
        val id = selected?.id
        if (id != null && id != lastReferenceExerciseId) {
            referenceExpanded = true
            lastReferenceExerciseId = id
        }
    }

    // Prefill keys include the source values: history flows in after the first frame, and the
    // form must adopt them without wiping a user edit (prefill only changes on new data).
    var weightText by rememberSaveable(selected?.id, activeSide, position, prefill.weightKg, prefill.reps) {
        mutableStateOf(prefill.weightKg?.let { formatWeightValue(it, unit) } ?: "")
    }
    // kg keeps generated values exact; parsing the rounded lb display back would drift.
    var weightKg by rememberSaveable(selected?.id, activeSide, position, prefill.weightKg, prefill.reps) {
        mutableStateOf(prefill.weightKg)
    }
    // A unit change only reformats the display, so a typed weight survives the switch.
    LaunchedEffect(unit) { weightText = weightKg?.let { formatWeightValue(it, unit) } ?: "" }
    var repsText by rememberSaveable(selected?.id, activeSide, position, prefill.weightKg, prefill.reps) {
        mutableStateOf(prefill.reps?.toString() ?: "")
    }
    var rir by rememberSaveable(selected?.id, activeSide, position, prefill) {
        mutableStateOf(prefill.rir)
    }
    var typeIndex by rememberSaveable(selected?.id, records.count { it.setType.countsForProgression }) { mutableStateOf(1) }
    var error by remember { mutableStateOf<String?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    var settingsOpen by remember { mutableStateOf(false) }
    var orderOpen by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<LoggedSet?>(null) }
    var discardPrompt by remember { mutableStateOf<DiscardPrompt?>(null) }
    val noWorkingSetsPrompt: () -> Unit = {
        discardPrompt = DiscardPrompt(
            "No working sets yet.",
            "A workout needs at least one working set. Discard it instead?",
        )
    }
    fun setWeight(kg: Double?) {
        draftSource = prefill
        weightKg = kg
        weightText = kg?.let { formatWeightValue(it, unit) } ?: ""
    }

    fun stepWeight(delta: Int) {
        setWeight(((weightKg ?: 0.0) + delta * weightIncrementKg(unit)).coerceIn(0.0, 1000.0))
    }

    // A log can commit after navigation has disposed the countdown effect.
    suspend fun syncRestAlarm() {
        try {
            val nextRest = repository.settingsStore.settings.first().restEndsAt
                ?.takeIf { it > System.currentTimeMillis() }
            if (nextRest != null) restTimer.start(nextRest) else restTimer.cancel()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            throw SessionValidationException("Set saved, but the rest alarm could not be updated.")
        }
    }

    fun log() {
        val exercise = selected ?: return
        val kg = weightKg
        val reps = repsText.trim().toIntOrNull()
        if (kg == null) {
            error = "Enter a weight."
            return
        }
        if (reps == null) {
            error = "Enter reps."
            return
        }
        focusManager.clearFocus()
        scope.launch {
            try {
                withContext(NonCancellable) {
                    repository.logSet(exercise.id, SET_TYPES[typeIndex], kg, reps, rir, side = activeSide)
                    syncRestAlarm()
                }
                error = null
            } catch (e: SessionValidationException) {
                error = e.message
            }
        }
    }

    fun replaceOrRemove(row: SessionExercise, replacement: Exercise?, confirmedNote: String? = null) {
        structureError = null
        scope.launch {
            try {
                val newId = withContext(NonCancellable) {
                    if (replacement == null) {
                        repository.removeSessionExercise(
                            row.id, confirmedNote, expectedExerciseId = row.exerciseId,
                        )
                        null
                    } else {
                        repository.replaceSessionExercise(
                            row.id, replacement.id, confirmedNote, expectedExerciseId = row.exerciseId,
                        )
                    }
                }
                withContext(Dispatchers.Main.immediate) { if (newId != null) selectedId = newId }
            } catch (e: WorkoutNoteRemovalRequired) {
                withContext(Dispatchers.Main.immediate) { noteRemoval = NoteRemovalPrompt(row, replacement, e.note) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                withContext(Dispatchers.Main.immediate) { structureError = e.message ?: "Could not change the exercise." }
            }
        }
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                text = gyms?.gymName(session.gymId) ?: "Loading gym…",
                modifier = Modifier.testTag("active-gym"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                text = session.templateNameSnapshot,
                color = MaterialTheme.colorScheme.onBackground,
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.testTag("active-template"),
            )
        }
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondary)
                    .padding(5.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = formatElapsed(session.startedAt, now),
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.titleMedium,
            )
        }
        Box {
            TextButton(
                onClick = { menuOpen = true },
                modifier = Modifier.testTag("active-menu").semantics { contentDescription = "Workout options" },
            ) {
                Text("⋯")
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text("Finish workout") },
                    enabled = !finishing && notes.saving.isEmpty(),
                    onClick = {
                        menuOpen = false
                        if (session.structureDirty) {
                            onFinishPromptOpen()
                        } else {
                            onFinish(false, noWorkingSetsPrompt)
                        }
                    },
                )
                DropdownMenuItem(
                    text = { Text("Discard workout") },
                    onClick = {
                        menuOpen = false
                        discardPrompt = DiscardPrompt("Discard workout?", "The logged sets will be deleted.")
                    },
                )
                DropdownMenuItem(
                    text = { Text("Add exercise") },
                    modifier = Modifier.testTag("add-session-exercise"),
                    onClick = {
                        menuOpen = false
                        pickerReplacing = false
                        pickerQuery = ""
                        pickerOpen = true
                    },
                )
                DropdownMenuItem(
                    text = { Text("Edit exercise order") },
                    enabled = exercises.isNotEmpty(),
                    modifier = Modifier.testTag("edit-order"),
                    onClick = {
                        menuOpen = false
                        selectedId = selected?.id
                        orderOpen = true
                    },
                )
            }
        }
    }
    if (!finishPromptOpen) {
        finishError?.let {
            Text(
                text = it,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.testTag("finish-error"),
            )
        }
    }
    Spacer(Modifier.height(16.dp))

    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        exercises.forEach { exercise ->
            BuhatChoiceChip(
                label = exercise.exerciseNameSnapshot,
                selected = exercise.id == selected?.id,
                modifier = Modifier.testTag("exercise-chip-${exercise.exerciseNameSnapshot}"),
                onClick = {
                    selectedId = exercise.id
                    error = null
                },
            )
        }
    }
    Spacer(Modifier.height(16.dp))

    if (orderOpen) {
        ExerciseOrderDialog(repository, session.id, exercises) { orderOpen = false }
    }

    if (pickerOpen) {
        SessionExercisePickerDialog(
            exercises = library.filter { candidate -> exercises.none { it.exerciseId == candidate.id } },
            query = pickerQuery,
            onQueryChange = { pickerQuery = it },
            onPick = { picked ->
                val row = selected
                pickerOpen = false
                pickerQuery = ""
                if (pickerReplacing) {
                    if (row != null) replaceOrRemove(row, picked)
                } else {
                    dialogError = null
                    pendingAdd = picked
                }
            },
            onDismiss = { pickerOpen = false },
        )
    }

    pendingAdd?.let { exercise ->
        SessionPrescriptionDialog(
            title = "Add exercise",
            exerciseName = exercise.name,
            initialSets = 3,
            initialRepMin = 8,
            initialRepMax = 12,
            initialRir = null,
            isUnilateral = exercise.isUnilateral,
            error = dialogError,
            onDismiss = {
                pendingAdd = null
                dialogError = null
            },
            onSave = { newSets, repMin, repMax, targetRir ->
                scope.launch {
                    try {
                        val id = withContext(NonCancellable) {
                            repository.addSessionExercise(
                                session.id, exercise.id, newSets, repMin, repMax, targetRir,
                            )
                        }
                        selectedId = id
                        pendingAdd = null
                        dialogError = null
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        dialogError = e.message ?: "Could not add the exercise."
                    }
                }
            },
        )
    }

    noteRemoval?.let { prompt ->
        val replacement = prompt.replacement
        AlertDialog(
            onDismissRequest = { noteRemoval = null },
            title = {
                Text(if (replacement == null) "Remove exercise and workout note?" else "Replace exercise and remove workout note?")
            },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(if (replacement == null) "Remove ${prompt.row.exerciseNameSnapshot} and its note:"
                         else "Replace ${prompt.row.exerciseNameSnapshot} with ${replacement.name} and remove this note:")
                    Text(prompt.note)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        noteRemoval = null
                        replaceOrRemove(prompt.row, replacement, prompt.note)
                    },
                    modifier = Modifier.testTag("confirm-note-removal"),
                ) { Text(if (replacement == null) "Remove" else "Replace") }
            },
            dismissButton = { TextButton(onClick = { noteRemoval = null }) { Text("Cancel") } },
        )
    }

    val editTarget = selected
    if (editOpen && editTarget != null) {
        SessionPrescriptionDialog(
            title = "Edit exercise",
            exerciseName = editTarget.exerciseNameSnapshot,
            initialSets = editTarget.workingSets,
            initialRepMin = editTarget.repMin,
            initialRepMax = editTarget.repMax,
            initialRir = editTarget.targetRir,
            isUnilateral = unilateral,
            error = dialogError,
            onDismiss = {
                editOpen = false
                dialogError = null
            },
            onSave = { newSets, repMin, repMax, targetRir ->
                scope.launch {
                    try {
                        withContext(NonCancellable) {
                            repository.editSessionExercise(
                                editTarget.id, newSets, repMin, repMax, targetRir,
                            )
                        }
                        editOpen = false
                        dialogError = null
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        dialogError = e.message ?: "Could not edit the exercise."
                    }
                }
            },
        )
    }

    if (restRemaining > 0) {
        BuhatCard(Modifier.testTag("rest-card")) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Rest",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = formatRest(restRemaining),
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.headlineLarge,
                        modifier = Modifier.testTag("rest-countdown"),
                    )
                }
                TextButton(
                    onClick = {
                        scope.launch {
                            withContext(NonCancellable) {
                                repository.clearRest()
                                restTimer.cancel()
                            }
                        }
                    },
                    modifier = Modifier.testTag("skip-rest"),
                ) {
                    Text("Skip")
                }
            }
        }
    } else {
        BuhatCard(Modifier.testTag("rest-idle")) {
            Text("Ready for next set", style = MaterialTheme.typography.titleMedium)
            Text("Starts automatically after each set", color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium)
        }
    }
    Spacer(Modifier.height(16.dp))
    val exercise = selected
    val nextTargetValue = target
    if (exercise != null && nextTargetValue != null) {
        BuhatCard(Modifier.testTag("target-card")) {
            Text(
                text = "Target today · ${exercise.repMin}–${exercise.repMax} rep range",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                text = "${nextTargetValue.weightKg?.let { formatWeight(it, unit) } ?: "—"} × ${nextTargetValue.reps}",
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.headlineLarge,
                modifier = Modifier.testTag("target-value"),
            )
            Text(
                text = nextTargetValue.message,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.testTag("target-message"),
            )
            if (exercise.targetRir != null) {
                Text(
                    text = "Target RIR ${rirLabel(exercise.targetRir)}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            exerciseRow?.note?.takeIf { it.isNotBlank() }?.let { note ->
                Spacer(Modifier.height(8.dp))
                Text("Persistent exercise cue", style = MaterialTheme.typography.labelMedium)
                Text(
                    text = note,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.testTag("exercise-note"),
                )
            }
            Text("This workout's note", style = MaterialTheme.typography.labelMedium)
            exercise.note?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            key(exercise.id, exercise.exerciseId) {
                var noteOpen by rememberSaveable { mutableStateOf(false) }
                TextButton(
                    onClick = {
                        notes.completed.remove(exercise.id)
                        notes.errors.remove(exercise.id)
                        noteOpen = true
                    },
                    enabled = !finishing && !notes.saving.containsKey(exercise.id),
                    modifier = Modifier.testTag("edit-workout-note"),
                ) { Text(if (exercise.note.isNullOrBlank()) "Add note" else "Edit note") }
                if (noteOpen) {
                    WorkoutNoteDialog(
                        exercise = exercise,
                        saving = notes.saving.containsKey(exercise.id),
                        error = notes.errors[exercise.id],
                        completed = notes.completed[exercise.id],
                        onDismiss = { noteOpen = false },
                        onSave = { draft -> notes.save(repository, exercise, draft) },
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = {
                    setWeight(nextTargetValue.weightKg)
                    repsText = nextTargetValue.reps.toString()
                }, modifier = Modifier.testTag("use-target")) {
                    Text("Use target")
                }
                if (exerciseRow != null) {
                    TextButton(
                        onClick = { settingsOpen = true },
                        modifier = Modifier.testTag("target-exercise-settings"),
                    ) {
                        Text("Settings")
                    }
                }
            }
        }
        if (settingsOpen) {
            exerciseRow?.let { row ->
                ExerciseSettingsDialog(repository, row, settings) { settingsOpen = false }
            }
        }
        Spacer(Modifier.height(16.dp))
    }

    if (referenceSession != null && referenceSets.isNotEmpty()) {
        LastSessionCard(
            session = referenceSession,
            sets = referenceSets,
            unit = unit,
            expanded = referenceExpanded,
            onToggle = { referenceExpanded = !referenceExpanded },
        )
        Spacer(Modifier.height(16.dp))
    }

    if (exercise != null && details != null && settingsResult != null && candidates != null) {
        key(exercise.id, exercise.exerciseId, unit) {
            WarmupCard(repository, exercise, activeSide, unit, referenceSets, sets) { row ->
                repository.logPendingWarmup(row)
                syncRestAlarm()
            }
        }
        Spacer(Modifier.height(16.dp))
    }

    BuhatCard(Modifier.testTag("logged-sets")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = exercise?.exerciseNameSnapshot ?: "",
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "${sets.size} logged",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        feedback?.let {
            Spacer(Modifier.height(8.dp))
            Text(
                text = it,
                color = if (plateauWarning != null) MaterialTheme.colorScheme.tertiary
                else MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.testTag("exercise-feedback"),
            )
        }
        sets.forEachIndexed { index, set ->
            val progress = setProgress[set.id]
            val progressDescription = when {
                progress?.weightIncreased == true && progress.repsIncreased -> "Weight and reps increased"
                progress?.weightIncreased == true -> "Weight increased"
                progress?.repsIncreased == true -> "Reps increased"
                else -> null
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable { editing = set }
                    .testTag("set-row-${index + 1}")
                    .semantics { progressDescription?.let { stateDescription = it } },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                set.side?.let {
                    Text(
                        text = if (it == SetSide.LEFT) "L" else "R",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.titleSmall,
                    )
                }
                SetTypeBadge(set.setType)
                Text(
                    text = buildAnnotatedString {
                        append(formatWeight(set.weightKg, unit))
                        if (progress?.weightIncreased == true) {
                            withStyle(SpanStyle(color = arrowColor)) { append(" ↑") }
                        }
                        append(" × ${set.reps}")
                        if (progress?.repsIncreased == true) {
                            withStyle(SpanStyle(color = arrowColor)) { append(" ↑") }
                        }
                    },
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = set.setType.label,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
                set.rir?.let {
                    Text(
                        text = "RIR ${rirLabel(it)}",
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
        if (exercise != null && if (unilateral) {
                SetSide.entries.all { numberWorkingSets(records, it).size >= exercise.workingSets }
            } else workingCount >= exercise.workingSets) {
            Text(
                text = "All prescribed sets logged.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
    Spacer(Modifier.height(16.dp))

    BuhatCard {
        if (unilateral) {
            BuhatSegmentedControl(
                options = SIDE_LABELS,
                selectedIndex = if (side == SetSide.RIGHT) 1 else 0,
                onSelect = { index ->
                    val picked = if (index == 0) SetSide.LEFT else SetSide.RIGHT
                    sideChoice?.value = picked.takeIf { it != autoSide }
                    sideChoiceSetId = sets.lastOrNull()?.id
                },
                selectedColor = MaterialTheme.colorScheme.secondary,
            )
            Spacer(Modifier.height(12.dp))
        }
        SetFields(
            typeIndex = typeIndex,
            onTypeIndexChange = { typeIndex = it },
            weightText = weightText,
            onWeightChange = { text ->
                draftSource = prefill
                weightText = text
                weightKg = displayToKg(text, unit)
            },
            onWeightStep = ::stepWeight,
            repsText = repsText,
            onRepsChange = { draftSource = prefill; repsText = it },
            onRepsStep = { delta ->
                draftSource = prefill
                repsText = ((repsText.toIntOrNull() ?: 0) + delta).coerceIn(0, 100).toString()
            },
            rir = rir,
            onRirChange = { draftSource = prefill; rir = it },
            unit = unit,
        )
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = ::log,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("log-set"),
        ) {
            Text("Log set")
        }
        error?.let {
            Text(
                text = it,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.testTag("active-error"),
            )
        }
    }

    if (selected != null) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(
                onClick = {
                    dialogError = null
                    editOpen = true
                },
                modifier = Modifier.testTag("edit-session-exercise"),
            ) {
                Text("Edit")
            }
            TextButton(
                onClick = {
                    structureError = null
                    pickerReplacing = true
                    pickerQuery = ""
                    pickerOpen = true
                },
                modifier = Modifier.testTag("replace-session-exercise"),
            ) {
                Text("Replace")
            }
            TextButton(
                onClick = { replaceOrRemove(selected, null) },
                enabled = sets.isEmpty(),
                modifier = Modifier.testTag("remove-session-exercise"),
            ) {
                Text("Remove")
            }
        }
        structureError?.let {
            Text(
                text = it,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.testTag("session-structure-error"),
            )
        }
    }

    editing?.let { set ->
        SetEditorDialog(
            initialWeightKg = set.weightKg,
            initialReps = set.reps,
            initialRir = set.rir ?: 2,
            initialType = set.setType,
            initialSide = set.side,
            unit = unit,
            isUnilateral = unilateral,
            onDismiss = { editing = null },
            onSave = { type, weightKg, reps, newRir, newSide ->
                scope.launch {
                    try {
                        repository.updateSet(set.id, type, weightKg, reps, newRir, side = newSide)
                        editing = null
                    } catch (e: SessionValidationException) {
                        error = e.message
                        editing = null
                    }
                }
            },
            onDelete = {
                scope.launch {
                    repository.deleteSet(set.id)
                    editing = null
                }
            },
        )
    }

    if (alarmAccessDenied) {
        AlertDialog(
            onDismissRequest = { alarmAccessDenied = false },
            title = { Text("Background alert unavailable") },
            text = {
                Text("Allow exact alarms in Settings for a background alert. The in-app timer still works.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        alarmAccessDenied = false
                        alarmPermissionLauncher.launch(restTimer.exactAlarmPermissionIntent())
                    },
                    modifier = Modifier.testTag("open-exact-alarm-settings"),
                ) {
                    Text("Open settings")
                }
            },
        )
    }

    if (permissionDenied) {
        AlertDialog(
            onDismissRequest = { permissionDenied = false },
            title = { Text("Notifications are off") },
            text = {
                Text(
                    "Allow notifications to see the rest countdown on your lock screen. " +
                        "The timer still sounds and vibrates without them.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = { permissionDenied = false },
                    modifier = Modifier.testTag("dismiss-permission-hint"),
                ) {
                    Text("Got it")
                }
            },
        )
    }

    if (finishPromptOpen) {
        AlertDialog(
            onDismissRequest = { if (!finishing) onFinishPromptDismiss() },
            title = { Text("Update template?") },
            text = {
                Column(Modifier.testTag("finish-prompt")) {
                    Text("The workout structure changed. Update the template to match?")
                    finishError?.let {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = it,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.testTag("finish-error"),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { onFinish(true, noWorkingSetsPrompt) },
                    enabled = !finishing && notes.saving.isEmpty(),
                    modifier = Modifier.testTag("finish-update-template"),
                ) {
                    Text("Update template")
                }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = { onFinish(false, noWorkingSetsPrompt) },
                        enabled = !finishing && notes.saving.isEmpty(),
                        modifier = Modifier.testTag("finish-this-workout-only"),
                    ) {
                        Text("This workout only")
                    }
                    TextButton(
                        onClick = onFinishPromptDismiss,
                        enabled = !finishing,
                    ) {
                        Text("Cancel")
                    }
                }
            },
        )
    }

    discardPrompt?.let { prompt ->
        AlertDialog(
            onDismissRequest = { discardPrompt = null },
            title = { Text(prompt.title) },
            text = { Text(prompt.body) },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            withContext(NonCancellable) {
                                repository.discardSession(session.id)
                                restTimer.cancel()
                            }
                            discardPrompt = null
                        }
                    },
                    modifier = Modifier.testTag("confirm-discard"),
                ) {
                    Text("Discard workout")
                }
            },
            dismissButton = {
                TextButton(onClick = { discardPrompt = null }) { Text("Cancel") }
            },
        )
    }
}

private data class DiscardPrompt(val title: String, val body: String)

private data class NoteRemovalPrompt(val row: SessionExercise, val replacement: Exercise?, val note: String)

/** Owns note saves so their progress and results survive Activity recreation. */
internal class WorkoutNotes : ViewModel() {
    val saving = mutableStateMapOf<String, String>()
    val errors = mutableStateMapOf<String, String>()
    val completed = mutableStateMapOf<String, String>()

    fun save(repository: BuhatRepository, exercise: SessionExercise, draft: String) {
        if (saving.containsKey(exercise.id)) return
        saving[exercise.id] = draft
        errors.remove(exercise.id)
        completed.remove(exercise.id)
        viewModelScope.launch(Dispatchers.Main.immediate) {
            try {
                repository.saveSessionExerciseNote(
                    exercise.id, draft, expectedExerciseId = exercise.exerciseId,
                )
                completed[exercise.id] = draft
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                errors[exercise.id] = "Could not save the workout note. Try again."
            } finally {
                saving.remove(exercise.id)
            }
        }
    }
}

@Composable
private fun WorkoutNoteDialog(
    exercise: SessionExercise,
    saving: Boolean,
    error: String?,
    completed: String?,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var draft by rememberSaveable { mutableStateOf(exercise.note.orEmpty()) }
    val tooLong = draft.length > MAX_NOTE_LENGTH
    // A save that finished during recreation closes the restored editor.
    LaunchedEffect(completed) {
        if (completed != null && completed == draft) onDismiss()
    }
    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text(exercise.exerciseNameSnapshot) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    label = { Text("This workout's note") },
                    minLines = 3,
                    maxLines = 5,
                    enabled = !saving,
                    isError = tooLong,
                    supportingText = { Text("${draft.length}/$MAX_NOTE_LENGTH") },
                    modifier = Modifier.fillMaxWidth().testTag("workout-note-input"),
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("workout-note-error")) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !saving && !tooLong,
                onClick = { onSave(draft) },
                modifier = Modifier.testTag("save-workout-note"),
            ) { Text(if (saving) "Saving..." else "Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !saving) { Text("Cancel") } },
    )
}

@Composable
private fun LastSessionCard(
    session: HistorySession,
    sets: List<LoggedSetRecord>,
    unit: WeightUnit,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    val positions = remember(sets) { workingPositions(sets) }
    BuhatCard(Modifier.testTag("last-session-card")) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(role = Role.Button, onClick = onToggle)
                .semantics {
                    contentDescription = if (expanded) "Collapse last session" else "Expand last session"
                }
                .testTag("last-session-toggle"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Last session", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "${workoutDate(session.finishedAt)} · ${session.templateNameSnapshot}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.testTag("last-session-meta"),
                )
            }
            Text(
                text = if (expanded) "▾" else "▸",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.titleMedium,
            )
        }
        if (expanded) {
            sets.forEachIndexed { index, set ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                        .semantics(mergeDescendants = true) {}
                        .testTag("last-session-set-${index + 1}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    set.side?.let {
                        Text("${if (it == SetSide.LEFT) "L" else "R"}${positions[set.id] ?: ""}")
                    }
                    SetTypeBadge(set.setType)
                    Column(Modifier.weight(1f)) {
                        Text("${formatWeight(set.weightKg, unit)} × ${set.reps}")
                        set.rir?.let { Text("RIR ${rirLabel(it)}", style = MaterialTheme.typography.bodySmall) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SessionExercisePickerDialog(
    exercises: List<Exercise>,
    query: String,
    onQueryChange: (String) -> Unit,
    onPick: (Exercise) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Select exercise") },
        text = {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    label = { Text("Search exercises") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("session-picker-search"),
                )
                Spacer(Modifier.height(8.dp))
                Column(
                    Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                ) {
                    exercises.filter { it.name.contains(query, ignoreCase = true) }.forEach { exercise ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable { onPick(exercise) }
                                .testTag("session-picker-${exercise.name}")
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = exercise.name,
                                color = MaterialTheme.colorScheme.onSurface,
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "${exercise.muscleGroup} · ${exercise.equipment}",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun SessionPrescriptionDialog(
    title: String,
    exerciseName: String,
    initialSets: Int,
    initialRepMin: Int,
    initialRepMax: Int,
    initialRir: Int?,
    isUnilateral: Boolean,
    error: String?,
    onSave: (Int, Int, Int, Int?) -> Unit,
    onDismiss: () -> Unit,
) {
    var sets by remember(exerciseName) { mutableStateOf(initialSets.toString()) }
    var repMin by remember(exerciseName) { mutableStateOf(initialRepMin.toString()) }
    var repMax by remember(exerciseName) { mutableStateOf(initialRepMax.toString()) }
    var rir by remember(exerciseName) { mutableStateOf(initialRir?.toString().orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                Text(
                    text = exerciseName,
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumberField(
                        if (isUnilateral) "Sets/side" else "Sets",
                        sets,
                        "session-sets",
                        Modifier.weight(1f),
                    ) { sets = it }
                    NumberField("Min", repMin, "session-rep-min", Modifier.weight(1f)) { repMin = it }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumberField("Max", repMax, "session-rep-max", Modifier.weight(1f)) { repMax = it }
                    NumberField("RIR", rir, "session-rir", Modifier.weight(1f)) { rir = it }
                }
                Text(
                    text = "Leave RIR blank for no target.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
                error?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = it,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.testTag("session-dialog-error"),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        sets.toIntOrNull() ?: -1,
                        repMin.toIntOrNull() ?: -1,
                        repMax.toIntOrNull() ?: -1,
                        if (rir.isBlank()) null else (rir.toIntOrNull() ?: -1),
                    )
                },
                modifier = Modifier.testTag("save-session-exercise"),
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun ExerciseOrderDialog(
    repository: BuhatRepository,
    sessionId: String,
    exercises: List<SessionExercise>,
    onDismiss: () -> Unit,
) {
    var pendingOrder by remember { mutableStateOf<List<String>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val saving = pendingOrder != null

    // Keep arrows disabled until the displayed Flow has caught up with the saved order.
    LaunchedEffect(exercises) {
        if (exercises.map { it.id } == pendingOrder) pendingOrder = null
    }

    fun move(index: Int, destination: Int) {
        // Read the state directly: a captured `saving` stays false for clicks in the same frame.
        if (pendingOrder != null || destination !in exercises.indices) return
        val ids = exercises.map { it.id }.toMutableList()
        ids.add(destination, ids.removeAt(index))
        pendingOrder = ids
        error = null
        scope.launch {
            try {
                withContext(NonCancellable) { repository.reorderSessionExercises(sessionId, ids) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                pendingOrder = null
                error = "Could not save exercise order. Try again."
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text("Edit exercise order") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                exercises.forEachIndexed { index, exercise ->
                    key(exercise.id) {
                        val name = exercise.exerciseNameSnapshot
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(name, modifier = Modifier.weight(1f))
                            TextButton(
                                onClick = { move(index, index - 1) },
                                enabled = !saving && index > 0,
                                modifier = Modifier.heightIn(min = 48.dp).testTag("order-up-$name")
                                    .semantics { contentDescription = "Move $name up" },
                            ) { Text("↑") }
                            TextButton(
                                onClick = { move(index, index + 1) },
                                enabled = !saving && index < exercises.lastIndex,
                                modifier = Modifier.heightIn(min = 48.dp).testTag("order-down-$name")
                                    .semantics { contentDescription = "Move $name down" },
                            ) { Text("↓") }
                        }
                    }
                }
                if (saving) Text("Saving...", color = MaterialTheme.colorScheme.onSurfaceVariant)
                error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("order-error"))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, enabled = !saving, modifier = Modifier.testTag("close-order")) {
                Text("Close")
            }
        },
    )
}

private fun SetSide.label() = if (this == SetSide.LEFT) "Left" else "Right"

private fun PendingWarmup.description(unit: WeightUnit) = buildString {
    side?.let { append("${it.label()} · ") }
    append("${formatWeight(weightKg, unit)} × $reps")
    rir?.let { append(" · RIR ${rirLabel(it)}") }
}

@Composable
private fun WarmupCard(
    repository: BuhatRepository,
    exercise: SessionExercise,
    side: SetSide?,
    unit: WeightUnit,
    referenceSets: List<LoggedSetRecord>,
    sets: List<LoggedSet>,
    onLog: suspend (PendingWarmup) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var loadFailed by remember { mutableStateOf(false) }
    var retry by remember { mutableStateOf(0) }
    val pending by remember(retry) {
        repository.pendingWarmups(exercise.id).catch { loadFailed = true }
    }.collectAsState(initial = null)
    var editing by remember { mutableStateOf<PendingWarmup?>(null) }
    var calculating by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun save(action: suspend () -> Unit) {
        if (saving) return
        saving = true
        error = null
        scope.launch {
            try {
                withContext(NonCancellable) { action() }
                editing = null
                calculating = false
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: "Could not save warm-ups. Try again."
            } finally {
                saving = false
            }
        }
    }

    val queue = pending
    BuhatCard(Modifier.testTag("warmups")) {
        Text("Warm-ups", style = MaterialTheme.typography.titleLarge)
        if (loadFailed) {
            Text("Could not load warm-ups.", color = MaterialTheme.colorScheme.error)
            TextButton(onClick = { loadFailed = false; retry++ }, modifier = Modifier.testTag("retry-warmups")) {
                Text("Retry")
            }
        } else if (queue == null) {
            Text("Loading warm-ups…")
        } else {
            if (queue.isEmpty()) Text("No pending warm-ups.")
            queue.forEachIndexed { index, row ->
                val number = index + 1
                val compatible = (row.side == null) == (side == null)
                Text("Warm-up $number · ${row.description(unit)}", Modifier.testTag("pending-$number"))
                if (!compatible) Text("Exercise sides changed. Skip or recalculate this warm-up.")
                Row {
                    TextButton(
                        onClick = { error = null; editing = row },
                        enabled = !saving && compatible,
                        modifier = Modifier.testTag("pending-edit-$number")
                            .semantics { contentDescription = "Edit warm-up $number" },
                    ) { Text("Edit") }
                    TextButton(
                        onClick = { save { onLog(row) } },
                        enabled = !saving && compatible,
                        modifier = Modifier.testTag("pending-log-$number")
                            .semantics { contentDescription = "Log warm-up $number" },
                    ) { Text("Log") }
                    TextButton(
                        onClick = { save { repository.skipPendingWarmup(row) } },
                        enabled = !saving,
                        modifier = Modifier.testTag("pending-skip-$number")
                            .semantics { contentDescription = "Skip warm-up $number" },
                    ) { Text("Skip") }
                }
            }
            TextButton(
                onClick = { error = null; calculating = true },
                enabled = !saving,
                modifier = Modifier.testTag("calculate-warmups"),
            ) { Text("Calculate warm-ups" + (side?.let { " · ${it.label()}" } ?: "")) }
        }
        if (!calculating && editing == null) error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
    editing?.let { row ->
        SetEditorDialog(
            row.weightKg, row.reps, row.rir, unit,
            saving = saving,
            saveError = error,
            onDismiss = { editing = null; error = null },
            onSave = { _, kg, reps, rir, _ ->
                save { repository.editPendingWarmup(row, WarmupStep(kg, reps, rir)) }
            },
        )
    }
    if (calculating && queue != null) {
        // Freeze exactly what the user opened, even if Room emits a new queue or a log changes the active side.
        val original = remember { queue }
        val logged = remember { sets }
        val selectedSide = remember { side }
        val target = remember {
            val first = numberWorkingSets(referenceSets, selectedSide).firstOrNull()?.set
            nextTarget(first, exercise.repMin, exercise.repMax, unit).weightKg?.takeIf { it > 0 }
        }
        WarmupCalculator(
            target, unit, selectedSide, original.filter { it.replacedFor(selectedSide) }, saving, error,
            onDismiss = { calculating = false; error = null },
            onApply = { steps ->
                save { repository.applyWarmups(exercise, selectedSide, original, logged, steps) }
            },
        )
    }
}

@Composable
private fun WarmupCalculator(
    target: Double?,
    unit: WeightUnit,
    side: SetSide?,
    replacing: List<PendingWarmup>,
    saving: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onApply: (List<WarmupStep>) -> Unit,
) {
    val suffix = if (unit == WeightUnit.LB) "lb" else "kg"
    var workingText by remember { mutableStateOf(target?.let { formatWeightValue(it, unit) }.orEmpty()) }
    var workingKg by remember { mutableStateOf(target) }
    var stepText by remember { mutableStateOf(formatWeightValue(weightIncrementKg(unit), unit)) }
    val kg = workingKg ?: 0.0
    val step = stepText.trim().replace(',', '.').toDoubleOrNull() ?: 0.0
    var steps by remember(workingText, stepText) { mutableStateOf(warmupRamp(kg, step, unit)) }
    var editing by remember { mutableStateOf<Int?>(null) }
    val problem = when {
        kg <= 0 || validateSet(kg, 0, null) != null -> "Enter a positive working weight up to 1,000 kg."
        !step.isFinite() || step <= 0 -> "Enter a positive step."
        steps.isEmpty() -> "Lower the step or log a warm-up manually."
        else -> null
    }
    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text("Calculate warm-ups" + (side?.let { " · ${it.label()}" } ?: "")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = workingText,
                    onValueChange = { workingText = it; workingKg = displayToKg(it, unit) },
                    label = { Text("Working weight ($suffix)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    enabled = !saving,
                    modifier = Modifier.testTag("warmup-working"),
                )
                OutlinedTextField(
                    value = stepText,
                    onValueChange = { stepText = it },
                    label = { Text("Step ($suffix)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    enabled = !saving,
                    modifier = Modifier.testTag("warmup-step"),
                )
                Text(
                    if (replacing.isEmpty()) "Adds pending warm-ups." else
                        "Replaces pending:\n" + replacing.joinToString("\n") { it.description(unit) },
                    modifier = Modifier.testTag("warmup-replacing"),
                )
                if (problem != null) Text(problem, color = MaterialTheme.colorScheme.error)
                else Text("Preview", style = MaterialTheme.typography.titleMedium)
                steps.forEachIndexed { index, row ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${formatWeight(row.weightKg, unit)} × ${row.reps} · RIR ${rirLabel(row.rir ?: 2)}",
                            Modifier.weight(1f).testTag("preview-${index + 1}"),
                        )
                        TextButton(
                            onClick = { editing = index },
                            enabled = !saving,
                            modifier = Modifier.testTag("preview-edit-${index + 1}")
                                .semantics { contentDescription = "Edit preview warm-up ${index + 1}" },
                        ) { Text("Edit") }
                    }
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !saving && problem == null,
                onClick = { onApply(steps) },
                modifier = Modifier.testTag("apply-warmups"),
            ) { Text("Apply") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !saving, modifier = Modifier.testTag("cancel-warmups")) {
                Text("Cancel")
            }
        },
    )
    editing?.let { index ->
        val row = steps[index]
        SetEditorDialog(
            row.weightKg, row.reps, row.rir, unit,
            workingKg = kg,
            onDismiss = { editing = null },
            onSave = { _, weight, reps, rir, _ ->
                steps = steps.toMutableList().apply { this[index] = WarmupStep(weight, reps, rir) }
                editing = null
            },
        )
    }
}

private fun displayToKg(text: String, unit: WeightUnit): Double? =
    text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }
        ?.let { if (unit == WeightUnit.LB) lbToKg(it) else it }

@Composable
private fun SetEditorDialog(
    initialWeightKg: Double,
    initialReps: Int,
    initialRir: Int?,
    unit: WeightUnit,
    initialType: SetType? = null,
    initialSide: SetSide? = null,
    isUnilateral: Boolean = false,
    workingKg: Double? = null,
    saving: Boolean = false,
    saveError: String? = null,
    onDismiss: () -> Unit,
    onSave: (SetType, Double, Int, Int?, SetSide?) -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    var typeIndex by remember { mutableStateOf(initialType?.let { SET_TYPES.indexOf(it) }) }
    var side by remember { mutableStateOf(initialSide) }
    var weightText by remember { mutableStateOf(formatWeightValue(initialWeightKg, unit)) }
    var weightKg by remember { mutableStateOf<Double?>(initialWeightKg) }
    var repsText by remember { mutableStateOf(initialReps.toString()) }
    var rir by remember { mutableStateOf(initialRir) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text(if (initialType == null) "Edit warm-up" else "Edit set") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (isUnilateral || initialSide != null) {
                    if (side == null) Text("No side recorded", style = MaterialTheme.typography.bodyMedium)
                    BuhatSegmentedControl(
                        options = SIDE_LABELS,
                        selectedIndex = side?.ordinal ?: -1,
                        onSelect = { side = SetSide.entries[it] },
                        tagPrefix = "edit-side",
                        selectedColor = MaterialTheme.colorScheme.secondary,
                    )
                    Spacer(Modifier.height(12.dp))
                }
                SetFields(
                    typeIndex = typeIndex,
                    onTypeIndexChange = { typeIndex = it },
                    weightText = weightText,
                    onWeightChange = { text -> weightText = text; weightKg = displayToKg(text, unit) },
                    onWeightStep = { delta ->
                        val next = ((weightKg ?: 0.0) + delta * weightIncrementKg(unit)).coerceIn(0.0, 1000.0)
                        weightKg = next
                        weightText = formatWeightValue(next, unit)
                    },
                    repsText = repsText,
                    onRepsChange = { repsText = it },
                    onRepsStep = { delta ->
                        repsText = ((repsText.toIntOrNull() ?: 0) + delta).coerceIn(0, 100).toString()
                    },
                    rir = rir,
                    onRirChange = { rir = it },
                    unit = unit,
                    tagPrefix = "edit-",
                )
                (error ?: saveError)?.let {
                    Text(
                        text = it,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val weight = weightKg
                    val reps = repsText.trim().toIntOrNull()
                    error = when {
                        weight == null -> "Enter a weight."
                        reps == null -> "Enter reps."
                        workingKg != null && (weight <= 0 ||
                            warmupLoadInUnit(weight, unit) >= warmupLoadInUnit(workingKg, unit)) ->
                            "Enter a positive weight below the working weight."
                        else -> validateSet(weight, reps, rir)
                    }
                    if (error == null && weight != null && reps != null) {
                        onSave(typeIndex?.let { SET_TYPES[it] } ?: SetType.WARMUP, weight, reps, rir, side)
                    }
                },
                enabled = !saving,
                modifier = Modifier.testTag("save-set"),
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(onClick = onDelete, modifier = Modifier.testTag("delete-set")) {
                        Text("Delete")
                    }
                }
                TextButton(onClick = onDismiss, enabled = !saving) { Text("Cancel") }
            }
        },
    )
}

@Composable
private fun SetFields(
    typeIndex: Int?,
    onTypeIndexChange: (Int) -> Unit,
    weightText: String,
    onWeightChange: (String) -> Unit,
    onWeightStep: (Int) -> Unit,
    repsText: String,
    onRepsChange: (String) -> Unit,
    onRepsStep: (Int) -> Unit,
    rir: Int?,
    onRirChange: (Int) -> Unit,
    unit: WeightUnit,
    tagPrefix: String = "",
) {
    if (typeIndex != null) {
        BuhatSegmentedControl(
            options = SET_TYPE_LABELS,
            selectedIndex = typeIndex,
            onSelect = onTypeIndexChange,
            selectedColor = MaterialTheme.colorScheme.secondary,
            selectedContentColor = MaterialTheme.colorScheme.onSecondary,
        )
        Spacer(Modifier.height(12.dp))
    }
    NumberField(
        label = "Weight (${if (unit == WeightUnit.KG) "kg" else "lb"})",
        value = weightText,
        onValueChange = onWeightChange,
        onStep = onWeightStep,
        tag = "${tagPrefix}weight-input",
    )
    Spacer(Modifier.height(8.dp))
    NumberField(
        label = "Reps",
        value = repsText,
        onValueChange = onRepsChange,
        onStep = onRepsStep,
        tag = "${tagPrefix}reps-input",
    )
    Spacer(Modifier.height(8.dp))
    Text(
        text = "RIR · 0 = failure, 1 = one more rep possible",
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodySmall,
    )
    Spacer(Modifier.height(8.dp))
    RirSelector(rir, onRirChange, tagPrefix)
}

@Composable
private fun RirSelector(rir: Int?, onRirChange: (Int) -> Unit, tagPrefix: String) {
    val selectedValue = rir?.coerceAtMost(4)
    Row(
        modifier = Modifier.selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        RIR_CHOICES.forEach { value ->
            val selected = value == selectedValue
            val label = if (value == 4) "4+" else value.toString()
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        if (selected) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.surfaceContainerLow,
                    )
                    .selectable(selected = selected, role = Role.RadioButton) { onRirChange(value) }
                    .testTag("${tagPrefix}rir-$label")
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    color = if (selected) MaterialTheme.colorScheme.background
                    else MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
    }
}

@Composable
private fun NumberField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    onStep: (Int) -> Unit,
    tag: String,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                textStyle = MaterialTheme.typography.headlineLarge.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                    fontFeatureSettings = "tnum",
                ),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .semantics { contentDescription = label }.testTag(tag),
            )
        }
        Spacer(Modifier.width(12.dp))
        StepButton("−", "$tag-minus") { onStep(-1) }
        Spacer(Modifier.width(12.dp))
        StepButton("+", "$tag-plus") { onStep(1) }
    }
}

@Composable
private fun StepButton(label: String, tag: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(role = Role.Button, onClick = onClick)
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.titleLarge,
        )
    }
}

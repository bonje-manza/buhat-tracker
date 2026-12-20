package com.buhat.tracker.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.buhat.tracker.data.ActiveSessionException
import com.buhat.tracker.data.BuhatRepository
import com.buhat.tracker.data.TemplateCard
import com.buhat.tracker.data.local.Gym
import com.buhat.tracker.data.local.WorkoutSession
import com.buhat.tracker.data.local.WorkoutStatus
import com.buhat.tracker.timer.RestTimer
import com.buhat.tracker.ui.components.BuhatCard
import com.buhat.tracker.ui.components.BuhatEmptyState
import com.buhat.tracker.ui.components.BuhatPill
import com.buhat.tracker.ui.components.BuhatSegmentedControl
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class WorkoutsData(val cards: List<TemplateCard>, val latest: WorkoutSession?, val gyms: List<Gym>)

@Composable
fun WorkoutsScreen(
    repository: BuhatRepository,
    restTimer: RestTimer,
    onNewTemplate: () -> Unit,
    onEditTemplate: (String) -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenActive: () -> Unit,
) {
    var attempt by remember { mutableStateOf(0) }
    var loadFailed by remember { mutableStateOf(false) }
    val data by remember(repository, attempt) {
        combine(repository.templateCards(), repository.currentOrLastWorkout(), repository.observeGyms(), ::WorkoutsData)
            .catch { loadFailed = true }
    }.collectAsState(null)
    val cards = data?.cards.orEmpty()
    var filter by rememberSaveable { mutableStateOf(0) }
    var pendingDelete by remember { mutableStateOf<TemplateCard?>(null) }
    var startConflict by remember { mutableStateOf<Pair<String, TemplateCard>?>(null) }
    var startTemplateId by rememberSaveable { mutableStateOf<String?>(null) }
    var replaceId by rememberSaveable { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var duplicatingIds by remember { mutableStateOf(emptySet<String>()) }
    val scope = rememberCoroutineScope()

    val filtered = when (filter) {
        1 -> cards.filter { it.template.isPremade }
        2 -> cards.filter { !it.template.isPremade }
        else -> cards
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .testTag("screen-Workouts")
            .padding(horizontal = 16.dp),
    ) {
        Spacer(Modifier.height(24.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "${filtered.size} ${if (filtered.size == 1) "template" else "templates"}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = "Workouts",
                    color = MaterialTheme.colorScheme.onBackground,
                    style = MaterialTheme.typography.headlineMedium,
                )
            }
            var menuOpen by remember { mutableStateOf(false) }
            Box {
                TextButton(
                    onClick = { menuOpen = true },
                    modifier = Modifier.testTag("workouts-menu").semantics { contentDescription = "Workout options" },
                ) { Text("⋯") }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(text = { Text("Exercise library") }, modifier = Modifier.testTag("open-library"),
                        onClick = { menuOpen = false; onOpenLibrary() })
                }
            }
            Spacer(Modifier.width(8.dp))
            FilledTonalButton(onClick = onNewTemplate, modifier = Modifier.testTag("new-template"),
                colors = ButtonDefaults.filledTonalButtonColors(containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface)) {
                Text("+ New")
            }
        }
        Spacer(Modifier.height(16.dp))
        BuhatSegmentedControl(
            options = listOf("All", "Premade", "My templates"),
            selectedIndex = filter,
            onSelect = { filter = it },
        )
        Spacer(Modifier.height(16.dp))
        if (loadFailed) {
            Text("Could not load workouts.", color = MaterialTheme.colorScheme.error)
            TextButton(onClick = { loadFailed = false; attempt++ }, modifier = Modifier.testTag("workouts-retry")) {
                Text("Retry")
            }
        } else if (data == null) {
            Text("Loading workouts…")
        } else if (filtered.isEmpty()) {
            BuhatEmptyState(
                title = if (filter == 2) "No custom templates" else "No templates",
                message = if (filter == 2) {
                    "Duplicate a premade template or create one."
                } else {
                    "Create your first template."
                },
            )
        }
        filtered.forEach { card ->
            TemplateCardItem(
                card = card,
                duplicating = card.template.id in duplicatingIds,
                onEdit = { onEditTemplate(card.template.id) },
                onStart = {
                    error = null
                    val activeId = data?.latest?.takeIf { it.status == WorkoutStatus.ACTIVE }?.id
                    if (activeId == null) startTemplateId = card.template.id
                    else startConflict = activeId to card
                },
                onDuplicate = {
                    // Keyed by template id, not the menu: one source cannot start a second copy write.
                    if (card.template.id in duplicatingIds) return@TemplateCardItem
                    duplicatingIds = duplicatingIds + card.template.id
                    error = null
                    scope.launch {
                        try {
                            repository.duplicateTemplate(card.template.id)
                        } catch (e: Exception) {
                            error = e.message
                        } finally {
                            duplicatingIds = duplicatingIds - card.template.id
                        }
                    }
                },
                onDelete = { pendingDelete = card },
            )
            Spacer(Modifier.height(16.dp))
        }
        error?.let {
            Text(
                text = it,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.testTag("error-message"),
            )
        }
    }

    pendingDelete?.let { card ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete template?") },
            text = { Text("\"${card.template.name}\" and its exercises will be removed.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            repository.deleteTemplate(card.template.id)
                            pendingDelete = null
                        }
                    },
                    modifier = Modifier.testTag("confirm-delete-template"),
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Cancel") }
            },
        )
    }

    startConflict?.let { (activeId, card) ->
        AlertDialog(
            onDismissRequest = { startConflict = null },
            title = { Text("Workout in progress") },
            text = { Text("Resume it, or discard it and start \"${card.template.name}\".") },
            confirmButton = {
                TextButton(
                    onClick = {
                        startConflict = null
                        onOpenActive()
                    },
                    modifier = Modifier.testTag("resume-workout"),
                ) {
                    Text("Resume")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        startConflict = null
                        replaceId = activeId
                        startTemplateId = card.template.id
                    },
                    modifier = Modifier.testTag("discard-and-start"),
                ) {
                    Text("Discard and start")
                }
            },
        )
    }

    startTemplateId?.let { templateId ->
        fun closePicker() {
            startTemplateId = null
            replaceId = null
        }
        val loaded = data ?: return@let
        GymPickerDialog(repository, loaded.gyms, onDismiss = { closePicker() },
            unassignedFirst = loaded.latest != null && loaded.latest.gymId == null) { gymId ->
            try {
                withContext(NonCancellable) {
                    repository.startSession(templateId, gymId, replaceId)
                    if (replaceId != null) {
                        try {
                            restTimer.cancel()
                        } catch (_: Exception) {
                            // The workout is saved. Active retries cleanup on seeing the cleared deadline.
                        }
                    }
                }
                closePicker()
                onOpenActive()
            } catch (e: ActiveSessionException) {
                closePicker()
                cards.firstOrNull { it.template.id == templateId }?.let { startConflict = e.sessionId to it }
            }
        }
    }
}

@Composable
private fun TemplateCardItem(
    card: TemplateCard,
    duplicating: Boolean,
    onEdit: () -> Unit,
    onStart: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    BuhatCard(Modifier.testTag("template-card-${card.template.name}")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = card.template.name,
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f),
            )
            BuhatPill(if (card.template.isPremade) "Premade" else "Custom")
            Box {
                TextButton(
                    onClick = { menuOpen = true },
                    modifier = Modifier.testTag("template-menu-${card.template.name}")
                        .semantics { contentDescription = "Template options" },
                ) {
                    Text("⋯")
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    if (card.template.isPremade) {
                        DropdownMenuItem(
                            text = { Text("Duplicate template") },
                            enabled = !duplicating,
                            onClick = {
                                menuOpen = false
                                onDuplicate()
                            },
                        )
                    } else {
                        DropdownMenuItem(
                            text = { Text("Edit template") },
                            onClick = {
                                menuOpen = false
                                onEdit()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Duplicate template") },
                            enabled = !duplicating,
                            onClick = {
                                menuOpen = false
                                onDuplicate()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Delete template") },
                            onClick = {
                                menuOpen = false
                                onDelete()
                            },
                        )
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile("Exercises", card.exercises.size, Modifier.weight(1f))
            StatTile("Total sets", card.exercises.sumOf { it.workingSets }, Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = card.exercises.joinToString(" · ") { it.exerciseName },
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = onStart,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("start-workout-${card.template.name}"),
        ) {
            Text("Start workout")
        }
    }
}

@Composable
private fun StatTile(label: String, value: Int, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(12.dp),
    ) {
        Text(
            text = value.toString(),
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.titleLarge,
        )
        Text(
            text = label,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

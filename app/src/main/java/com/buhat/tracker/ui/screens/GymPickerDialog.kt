package com.buhat.tracker.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.buhat.tracker.data.BuhatRepository
import com.buhat.tracker.data.SessionValidationException
import com.buhat.tracker.data.local.Gym
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

internal fun List<Gym>.gymName(id: String?): String =
    if (id == null) "Unassigned" else firstOrNull { it.id == id }?.name ?: "Gym unavailable"

@Composable
internal fun GymPickerDialog(
    repository: BuhatRepository,
    gyms: List<Gym>,
    onDismiss: () -> Unit,
    workoutCount: Int = 0,
    unassignedFirst: Boolean = false,
    onChoose: suspend (String?) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var adding by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    var destination by remember { mutableStateOf<String?>(null) }
    var confirming by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun submit(action: suspend () -> Unit) {
        if (saving) return
        error = null
        saving = true
        scope.launch(Dispatchers.Main.immediate) {
            try {
                action()
            } catch (e: CancellationException) {
                throw e
            } catch (e: SessionValidationException) {
                error = e.message
            } catch (_: Exception) {
                error = "Could not save. Try again."
            } finally {
                saving = false
            }
        }
    }

    fun saveGym() {
        if (!adding) return
        submit {
            repository.createGym(name)
            adding = false
            name = ""
        }
    }

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text(if (adding) "Add gym" else if (confirming) "Confirm gym" else "Choose gym") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                when {
                    adding -> OutlinedTextField(
                        value = name, onValueChange = { name = it; error = null },
                        label = { Text("Gym name") }, singleLine = true, enabled = !saving,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { saveGym() }),
                        modifier = Modifier.fillMaxWidth().testTag("gym-name"),
                    )
                    confirming -> {
                        val noun = if (workoutCount == 1) "workout" else "workouts"
                        Text("Assign $workoutCount $noun to ${gyms.gymName(destination)}?")
                    }
                    else -> {
                        if (gyms.isEmpty()) Text("No saved gyms yet.")
                        val choices = if (unassignedFirst) listOf(null) + gyms else gyms + listOf(null)
                        for (gym in choices) {
                            TextButton(
                                onClick = {
                                    if (workoutCount == 0) submit { onChoose(gym?.id) }
                                    else {
                                        destination = gym?.id
                                        confirming = true
                                    }
                                },
                                enabled = !saving,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                    .testTag("gym-choice-${gym?.id ?: "unassigned"}"),
                            ) { Text(gym?.name ?: "Unassigned") }
                        }
                    }
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("gym-error")) }
            }
        },
        confirmButton = {
            when {
                adding -> TextButton(onClick = ::saveGym, enabled = !saving, modifier = Modifier.testTag("gym-save")) {
                    Text("Save")
                }
                confirming -> TextButton(onClick = { submit { onChoose(destination) } }, enabled = !saving, modifier = Modifier.testTag("gym-confirm")) {
                    Text("Assign")
                }
                else -> TextButton(onClick = { adding = true; error = null }, enabled = !saving, modifier = Modifier.testTag("gym-add")) {
                    Text("Add gym")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !saving, modifier = Modifier.testTag("gym-cancel")) { Text("Cancel") }
        },
    )
}

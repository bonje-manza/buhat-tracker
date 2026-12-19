package com.buhat.tracker.ui.screens

import android.content.ActivityNotFoundException
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.buhat.tracker.domain.HistorySession
import com.buhat.tracker.domain.WeightUnit
import com.buhat.tracker.ui.WorkoutSharePage
import com.buhat.tracker.ui.components.BuhatScreen
import com.buhat.tracker.ui.components.BuhatSegmentedControl
import com.buhat.tracker.ui.renderWorkoutPages
import com.buhat.tracker.ui.workoutShareChooser
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun WorkoutSharePreview(
    workout: HistorySession,
    units: Map<String, WeightUnit>,
    globalUnit: WeightUnit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var full by rememberSaveable { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }
    var sending by remember { mutableStateOf(false) }
    val chooser = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { sending = false }
    BuhatScreen(title = "Share workout", onBack = onBack) {
        Column(
            Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            BuhatSegmentedControl(listOf("Compact", "Full record"), if (full) 1 else 0, {
                if (!sending) full = it == 1
            })
            key(full, attempt) {
                var pages by remember { mutableStateOf(emptyList<WorkoutSharePage>()) }
                var error by remember { mutableStateOf<String?>(null) }
                var index by rememberSaveable { mutableIntStateOf(0) }
                val scope = rememberCoroutineScope()
                LaunchedEffect(Unit) {
                    try {
                        pages = renderWorkoutPages(context, workout, units, globalUnit, full)
                        index = index.coerceIn(pages.indices)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        error = "Could not create the workout images."
                    }
                }
                val page = pages.getOrNull(index)
                var image by remember(page) { mutableStateOf<ImageBitmap?>(null) }
                LaunchedEffect(page) {
                    if (page != null) {
                        try {
                            image = withContext(Dispatchers.IO) {
                                BitmapFactory.decodeFile(page.file.path, BitmapFactory.Options().apply { inSampleSize = 2 })
                                    ?.asImageBitmap() ?: throw IOException("Missing preview")
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            error = "Could not read the workout image."
                        }
                    }
                }
                val message = error
                val bitmap = image
                when {
                    message != null -> {
                        Text(message, color = MaterialTheme.colorScheme.error)
                        TextButton(onClick = { attempt++ }, modifier = Modifier.testTag("share-retry")) { Text("Retry") }
                    }
                    page == null || bitmap == null -> Text("Preparing preview…", color = MaterialTheme.colorScheme.onBackground)
                    else -> {
                        Image(bitmap, page.description, Modifier.fillMaxWidth().aspectRatio(4f / 5f).testTag("share-page"))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (pages.size > 1) TextButton(enabled = index > 0, onClick = { index-- },
                                modifier = Modifier.testTag("share-previous")) { Text("Previous") }
                            Text("Page ${index + 1} of ${pages.size}", color = MaterialTheme.colorScheme.onBackground)
                            if (pages.size > 1) TextButton(enabled = index < pages.lastIndex, onClick = { index++ },
                                modifier = Modifier.testTag("share-next")) { Text("Next") }
                        }
                        Button(enabled = !sending, modifier = Modifier.testTag("share-send"), onClick = {
                            if (!sending) {
                                sending = true
                                scope.launch {
                                    try {
                                        chooser.launch(workoutShareChooser(context, pages))
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (_: ActivityNotFoundException) {
                                        sending = false
                                        error = "No app is available to share these images."
                                    } catch (_: Exception) {
                                        sending = false
                                        error = "Could not share the workout images."
                                    }
                                }
                            }
                        }) { Text("Share") }
                    }
                }
            }
        }
    }
}

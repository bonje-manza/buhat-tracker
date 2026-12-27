package com.buhat.tracker.ui

import androidx.activity.compose.setContent
import android.content.Intent
import android.app.Activity
import android.app.Instrumentation
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.test.platform.app.InstrumentationRegistry
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.buhat.tracker.BuhatApplication
import com.buhat.tracker.MainActivity
import com.buhat.tracker.data.BuhatRepository
import com.buhat.tracker.data.SettingsStore
import com.buhat.tracker.data.StrongMapping
import com.buhat.tracker.data.seededId
import com.buhat.tracker.data.local.Exercise
import com.buhat.tracker.data.local.LoggedSet
import com.buhat.tracker.data.local.SessionExercise
import com.buhat.tracker.data.local.WorkoutSession
import com.buhat.tracker.data.local.WorkoutStatus
import com.buhat.tracker.domain.SetSide
import com.buhat.tracker.domain.SetType
import com.buhat.tracker.domain.TemplateExerciseDraft
import com.buhat.tracker.domain.TrainingLevel
import com.buhat.tracker.domain.WeightUnit
import com.buhat.tracker.timer.RestTimer
import com.buhat.tracker.ui.screens.WorkoutSummaryScreen
import com.buhat.tracker.ui.theme.BuhatTheme
import java.io.File
import java.io.IOException
import java.util.UUID
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.emitAll
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runner.RunWith
import org.junit.runners.model.Statement

@RunWith(AndroidJUnit4::class)
class WorkoutSummaryScreenTest {
    @get:Rule(order = 0)
    val reset = TestRule { base: Statement, _: Description ->
        object : Statement() {
            override fun evaluate() {
                ApplicationProvider.getApplicationContext<BuhatApplication>().resetForTest()
                base.evaluate()
            }
        }
    }

    @get:Rule(order = 1) val compose = createAndroidComposeRule<MainActivity>()
    private val container get() = ApplicationProvider.getApplicationContext<BuhatApplication>().container
    private val storeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val storeFile by lazy { File(compose.activity.cacheDir, "summary-${UUID.randomUUID()}.preferences_pb") }
    private val preferences by lazy { PreferenceDataStoreFactory.create(scope = storeScope) { storeFile } }

    @After fun closeStore() {
        storeScope.cancel()
        storeFile.delete()
    }

    private fun awaitTag(tag: String) {
        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun summaryItem(tag: String): SemanticsNodeInteraction {
        compose.onNodeWithTag("screen-WorkoutSummary").performScrollToNode(hasTestTag(tag))
        return compose.onNodeWithTag(tag)
    }

    /** Section 4.9.6 fixture: 3 exercises, 6 working/failure sets, 61 reps, 1,940 kg, 45:00. */
    private fun seedSummaryFixture(): String = runBlocking {
        val dao = container.database.dao()
        val startedAt = 1_700_000_000_000L
        fun at(minutes: Int) = startedAt + minutes * 60_000L
        dao.insertSessions(
            listOf(
                WorkoutSession(
                    id = "summary-fixture",
                    templateIdSnapshot = "fixture-template",
                    templateNameSnapshot = "Phase 24 Fixture",
                    startedAt = startedAt,
                    finishedAt = at(45),
                    status = WorkoutStatus.FINISHED,
                    note = "Imported workout note",
                ),
            ),
        )
        dao.insertSessionExercises(
            listOf(
                SessionExercise("occ-bench-1", "summary-fixture", "fixture-bench", "Bench Press", 1, 3, 6, 10, 2, note = "Bench note only"),
                SessionExercise("occ-cable", "summary-fixture", "fixture-cable", "Unilateral Cable Raise", 2, 2, 10, 12, 2, note = "Cable note only"),
                SessionExercise("occ-pushup", "summary-fixture", "fixture-pushup", "Push-up", 3, 3, 10, 15, 2),
                SessionExercise("occ-bench-2", "summary-fixture", "fixture-bench", "Bench Press", 4, 3, 6, 10, 2, note = "Second bench occurrence"),
                SessionExercise("occ-calf", "summary-fixture", "fixture-calf", "Calf Raise", 5, 4, 12, 15, 2),
                SessionExercise("occ-unperformed", "summary-fixture", "fixture-unperformed", "Unperformed exercise", 6, 3, 8, 12, 2, note = "Skipped today"),
            ),
        )
        dao.insertSets(
            listOf(
                LoggedSet("set-bench-warmup", "occ-bench-1", SetType.WARMUP, null, 40.0, 10, null, at(1)),
                LoggedSet("set-bench-working", "occ-bench-1", SetType.WORKING, 1, 80.0, 8, 2, at(2)),
                LoggedSet("set-bench-failure", "occ-bench-1", SetType.FAILURE, 2, 80.0, 6, 0, at(3)),
                LoggedSet("set-cable-left", "occ-cable", SetType.WORKING, 1, 10.0, 12, 4, at(5), SetSide.LEFT),
                LoggedSet("set-cable-right", "occ-cable", SetType.WORKING, 2, 10.0, 10, null, at(6), SetSide.RIGHT),
                LoggedSet("set-pushup", "occ-pushup", SetType.WORKING, 1, 0.0, 15, null, at(8)),
                LoggedSet("set-bench-later", "occ-bench-2", SetType.WORKING, 1, 60.0, 10, null, at(10)),
                LoggedSet("set-calf-warmup", "occ-calf", SetType.WARMUP, null, 20.0, 5, null, at(12)),
            ),
        )
        "summary-fixture"
    }

    private fun openHistorySummary(id: String) {
        compose.onNodeWithTag("tab-Progress").performClick()
        awaitTag("segmented-History")
        compose.onNodeWithTag("segmented-History").performClick()
        awaitTag("workout-history-$id")
        compose.onNodeWithTag("workout-history-$id").performClick()
        compose.onNodeWithTag("view-summary-$id").performScrollTo().performClick()
        awaitTag("screen-WorkoutSummary")
    }

    @Test fun historyOpensTheSavedSummaryAndBackKeepsHistoryMode() {
        val id = seedSummaryFixture()
        val finishedAt = 1_700_000_000_000L + 45 * 60_000L
        val expectedDate = SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(finishedAt))
        openHistorySummary(id)

        compose.onNodeWithTag("summary-name").assertTextEquals("Phase 24 Fixture")
        compose.onNodeWithTag("summary-date").assertTextEquals(expectedDate)
        compose.onNodeWithTag("summary-duration").assertTextEquals("45:00")
        summaryItem("summary-exercises-value").assertTextEquals("3")
        summaryItem("summary-sets-value").assertTextEquals("6")
        summaryItem("summary-reps-value").assertTextEquals("61")
        summaryItem("summary-volume-value").assertTextEquals("1940 kg")
        summaryItem("summary-set-set-bench-warmup").assertTextContains("40 kg × 10", substring = true)
        summaryItem("summary-set-set-bench-working").assertTextContains("80 kg × 8", substring = true)
            .assertTextContains("RIR 2", substring = true)
        summaryItem("summary-set-set-bench-failure").assertTextContains("80 kg × 6", substring = true)
            .assertTextContains("Failure", substring = true).assertTextContains("RIR 0", substring = true)
        summaryItem("summary-set-set-cable-left").assertTextContains("L1", substring = true)
            .assertTextContains("RIR 4+", substring = true)
        summaryItem("summary-set-set-cable-right").assertTextContains("R1", substring = true)
            .assertTextEquals("R1", "Working", "10 kg × 10")
        summaryItem("summary-set-set-pushup").assertTextContains("0 kg × 15", substring = true)
        summaryItem("summary-set-set-bench-later").assertTextContains("60 kg × 10", substring = true)
        summaryItem("summary-set-set-calf-warmup").assertTextContains("20 kg × 5", substring = true)
        listOf("Imported workout note", "Bench note only", "Cable note only", "Second bench occurrence",
            "Skipped today", "No sets logged").forEach { text ->
            compose.onNodeWithTag("screen-WorkoutSummary").performScrollToNode(hasText(text))
            compose.onNodeWithText(text).assertExists()
        }

        compose.onNodeWithTag("back").performClick()
        awaitTag("screen-Progress")
        compose.onNodeWithTag("segmented-History").assertIsSelected()
        compose.onNodeWithTag("workout-history-$id").assertExists()
        compose.onNodeWithTag("view-summary-$id").assertExists()
    }

    /** Intercept the chooser only. Preview, PNG generation, provider and intent are real. */
    @Suppress("DEPRECATION")
    private fun shareStreams(expectedAction: String): List<Uri> {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        var chooser: Intent? = null
        val monitor = object : Instrumentation.ActivityMonitor() {
            override fun onStartActivity(intent: Intent): Instrumentation.ActivityResult? {
                if (intent.action != Intent.ACTION_CHOOSER) return null
                chooser = intent
                return Instrumentation.ActivityResult(Activity.RESULT_CANCELED, null)
            }
        }
        instrumentation.addMonitor(monitor)
        try {
            compose.onNodeWithText("Share").performClick()
            compose.waitUntil(5_000) { chooser != null }
        } finally {
            instrumentation.removeMonitor(monitor)
        }
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasTestTag("share-send") and isEnabled()).fetchSemanticsNodes().isNotEmpty()
        }
        val target = requireNotNull(chooser!!.getParcelableExtra<Intent>(Intent.EXTRA_INTENT))
        assertEquals(expectedAction, target.action)
        assertEquals("image/png", target.type)
        assertEquals(Intent.FLAG_GRANT_READ_URI_PERMISSION, target.flags and
            (Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION))
        assertFalse(target.hasExtra(Intent.EXTRA_TEXT))
        val streams = if (expectedAction == Intent.ACTION_SEND) {
            listOf(requireNotNull(target.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)))
        } else requireNotNull(target.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM))
        val clip = requireNotNull(target.clipData)
        assertEquals(streams, (0 until clip.itemCount).map { clip.getItemAt(it).uri })
        val resolver = compose.activity.contentResolver
        streams.forEach { uri ->
            assertEquals("content", uri.scheme)
            assertEquals("${compose.activity.packageName}.workout-share", uri.authority)
            assertEquals("image/png", resolver.getType(uri))
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, bounds) }
            assertEquals("image/png", bounds.outMimeType)
            assertEquals(1080, bounds.outWidth)
            assertEquals(1350, bounds.outHeight)
        }
        return streams
    }

    @Test fun sharePageCounterStaysReadableInDarkTheme() {
        val id = seedSummaryFixture()
        openHistorySummary(id)
        compose.onNodeWithTag("summary-share").performClick()
        awaitTag("share-page")
        val pixels = compose.onNodeWithText("Page 1 of 1").captureToImage().toPixelMap()
        var darkest = 1f
        var lightest = 0f
        for (y in 0 until pixels.height) for (x in 0 until pixels.width) {
            val value = pixels[x, y].luminance()
            darkest = minOf(darkest, value)
            lightest = maxOf(lightest, value)
        }
        // WCAG AA: the label and its background must differ by at least 4.5:1.
        val contrast = (lightest + 0.05f) / (darkest + 0.05f)
        assertTrue("Page counter contrast was $contrast", contrast >= 4.5f)
    }

    @Test fun savedWorkoutSharesOnlyPerformedExercisesAndFullAddsTheirSets() {
        val id = seedSummaryFixture()
        val gym = runBlocking {
            val store = container.profileStore
            store.save(store.profile.first().copy(trainingLevel = TrainingLevel.INTERMEDIATE))
            container.database.dao().insertExercises(listOf(
                Exercise("fixture-bench", "Library name", muscleGroup = "Chest", equipment = "Barbell",
                    isCustom = true, createdAt = 1L, weightUnitOverride = "LB", note = "Private cue"),
            ))
            val gymId = container.repository.createGym("Private North")
            container.repository.assignGym(setOf(id), gymId)
            gymId
        }
        openHistorySummary(id)
        summaryItem("summary-gym").assertTextEquals("Private North")
        compose.onNodeWithText("Share").performClick()
        awaitTag("share-page")
        compose.onNodeWithTag("segmented-Compact").assertIsSelected()
        fun pageText() = compose.onNodeWithTag("share-page").fetchSemanticsNode()
            .config[SemanticsProperties.ContentDescription].single()
        val compact = pageText()
        val originalFile = shareStreams(Intent.ACTION_SEND)
        assertEquals(originalFile, shareStreams(Intent.ACTION_SEND))
        assertEquals(listOf("Bench Press", "Unilateral Cable Raise", "Push-up", "Bench Press", "Calf Raise"),
            compact.lines().filter { it in listOf("Bench Press", "Unilateral Cable Raise", "Push-up", "Calf Raise") })
        assertTrue("×" !in compact)
        compose.onNodeWithTag("segmented-Full record").performClick()
        awaitTag("share-page")
        val full = pageText()
        listOf(compact, full).forEach { text ->
            listOf("Phase 24 Fixture", "45:00", "3 exercises", "6 sets", "61 reps", "1940 kg").forEach {
                assertTrue("Missing $it", it in text)
            }
            listOf("Private North", gym, "Intermediate", "Private cue", "Imported workout note", "Bench note only", "Cable note only",
                "Second bench occurrence", "Skipped today", "Unperformed exercise").forEach {
                assertFalse("Unexpected $it", text.contains(it, ignoreCase = true))
            }
        }
        assertEquals(listOf("Warmup  88.2 lb × 10", "Working  176.4 lb × 8  RIR 2",
            "Failure  176.4 lb × 6  RIR 0", "L1  Working  10 kg × 12  RIR 4+",
            "R1  Working  10 kg × 10", "Working  0 kg × 15", "Working  132.3 lb × 10",
            "Warmup  20 kg × 5"), full.lines().filter { "×" in it })
        runBlocking { container.repository.deleteFinishedSession(id) }
        awaitTag("summary-missing")
        compose.onNodeWithTag("share-page").assertDoesNotExist()
    }

    @Test fun copiedWorkoutSurvivesShareAndRestoreWithWorkoutOnlyEdits() =
        finishAndRestoreCopy(updateTemplate = false)

    @Test fun copiedWorkoutSurvivesShareAndRestoreWithTemplateUpdates() =
        finishAndRestoreCopy(updateTemplate = true)

    private fun finishAndRestoreCopy(updateTemplate: Boolean) {
        val repo = container.repository
        val source = "Phase 28 custom block"
        val copy = "$source (copy)"
        val bench = seededId("exercise", "Bench Press")
        val cable = seededId("exercise", "Cable Fly")
        val sourceId = runBlocking {
            container.settingsStore.update { it.copy(restWorkingSeconds = 0, restFailureSeconds = 0, restWarmupSeconds = 0) }
            repo.saveExercisePreferences(cable, null, null, "Cable cue", true)
            val rows = listOf(bench, cable).map { TemplateExerciseDraft(it, workingSets = 2, repMin = 6, repMax = 12) }
            repo.saveTemplate(null, source, rows)
        }
        fun tap(tag: String) = compose.onNodeWithTag(tag).performScrollTo().performClick()
        fun selectExercise(name: String) {
            compose.onNodeWithTag("screen-Active")
                .performScrollToNode(hasTestTag("exercise-chip-$name"))
            tap("exercise-chip-$name")
        }
        fun writeNote(note: String) {
            awaitTag("edit-workout-note")
            compose.onNodeWithTag("edit-workout-note").performScrollTo().performClick()
            compose.onNodeWithTag("workout-note-input").performTextReplacement(note)
            compose.onNodeWithTag("save-workout-note").performClick()
            compose.waitUntil(5_000) {
                compose.onAllNodes(hasTestTag("workout-note-input")).fetchSemanticsNodes().isEmpty()
            }
            compose.waitUntil(5_000) { compose.onAllNodes(hasText(note)).fetchSemanticsNodes().isNotEmpty() }
        }
        fun log(type: String, kg: String, reps: String, row: Int) {
            tap("segmented-$type")
            compose.onNodeWithTag("weight-input").performScrollTo().performTextReplacement(kg)
            compose.onNodeWithTag("reps-input").performScrollTo().performTextReplacement(reps)
            tap("log-set")
            awaitTag("set-row-$row")
        }

        compose.onNodeWithTag("tab-Workouts").performClick()
        awaitTag("template-menu-$source")
        tap("segmented-My templates")
        tap("template-menu-$source")
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("Duplicate template")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Duplicate template").performClick()
        awaitTag("start-workout-$copy")
        tap("start-workout-$copy")
        awaitTag("gym-choice-unassigned")
        compose.onNodeWithTag("gym-choice-unassigned").performClick()
        awaitTag("weight-input")
        val session = runBlocking { repo.activeSession().first()!! }
        writeNote("Bench note only")
        selectExercise("Cable Fly")
        compose.onNodeWithTag("exercise-chip-Cable Fly").assertIsSelected()
        awaitTag("segmented-Left")
        writeNote("Cable note only")
        selectExercise("Bench Press")
        log("Warmup", "40", "10", 1)
        log("Working", "80", "8", 2)
        log("Failure", "80", "6", 3)
        selectExercise("Cable Fly")
        compose.onNodeWithTag("exercise-chip-Cable Fly").assertIsSelected()
        awaitTag("segmented-Left")
        tap("segmented-Left")
        log("Working", "10", "12", 1)
        compose.onNodeWithTag("segmented-Right").assertIsSelected()
        log("Working", "10", "10", 2)
        tap("edit-session-exercise")
        compose.onNodeWithTag("session-sets").performTextReplacement("4")
        compose.onNodeWithTag("save-session-exercise").performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasTestTag("save-session-exercise")).fetchSemanticsNodes().isEmpty()
        }
        assertEquals(4, runBlocking {
            repo.sessionExercises(session.id).first().single { it.exerciseId == cable }.workingSets
        })
        tap("active-menu")
        compose.onNodeWithText("Finish workout").performClick()
        awaitTag("finish-prompt")
        compose.onNodeWithTag(if (updateTemplate) "finish-update-template" else "finish-this-workout-only").performClick()
        awaitTag("summary-name")
        compose.onNodeWithTag("summary-name").assertTextEquals(copy)
        // 80×8 + 80×6 + 10×12 + 10×10 = 1,340 kg. The warmup is a record only.
        summaryItem("summary-volume-value").assertTextEquals("1340 kg")
        compose.onNodeWithTag("summary-share").performClick()
        for (full in listOf(false, true)) {
            if (full) tap("segmented-Full record")
            awaitTag("share-page")
            val page = compose.onNodeWithTag("share-page").fetchSemanticsNode()
                .config[SemanticsProperties.ContentDescription].single()
            for (text in listOf(copy, "2 exercises", "4 sets", "36 reps", "1340 kg", "Bench Press", "Cable Fly")) {
                assertTrue("Missing $text", text in page)
            }
            for (privateText in listOf("Bench note only", "Cable note only", "Cable cue")) assertFalse(privateText in page)
            val sets = page.lines().filter { "×" in it }.map { it.substringBefore("  RIR") }
            assertEquals(if (full) listOf("Warmup  40 kg × 10", "Working  80 kg × 8", "Failure  80 kg × 6",
                "L1  Working  10 kg × 12", "R1  Working  10 kg × 10") else emptyList<String>(), sets)
            shareStreams(Intent.ACTION_SEND)
        }
        compose.onNodeWithTag("back").performClick()
        awaitTag("screen-WorkoutSummary")
        compose.onNodeWithTag("back").performClick()
        awaitTag("screen-Workouts")
        runBlocking {
            val finished = requireNotNull(repo.finishedWorkout(session.id).first())
            val prescriptions = repo.sessionExercises(session.id).first()
            assertEquals(listOf("Bench note only", "Cable note only"), finished.exercises.map { it.note })
            assertEquals(4, prescriptions.single { it.exerciseId == cable }.workingSets)
            val backup = repo.exportBackup()
            repo.deleteFinishedSession(session.id)
            repo.deleteTemplate(session.templateIdSnapshot)
            repo.importBackup(backup)
            assertEquals(source, repo.template(sourceId)!!.name)
            assertEquals(2, repo.loadTemplateDraft(sourceId)!!.exercises.last().workingSets)
            assertEquals(if (updateTemplate) 4 else 2, repo.loadTemplateDraft(session.templateIdSnapshot)!!.exercises.last().workingSets)
            assertEquals("Cable cue", repo.exercise(cable)!!.note)
            assertEquals(finished, repo.finishedWorkout(session.id).first())
            assertEquals(prescriptions, repo.sessionExercises(session.id).first())
        }
        openHistorySummary(session.id)
        compose.onNodeWithTag("summary-name").assertTextEquals(copy)
        summaryItem("summary-volume-value").assertTextEquals("1340 kg")
        compose.onNodeWithTag("screen-WorkoutSummary").performScrollToNode(hasText("Cable note only"))
    }

    @Test fun longCompactAndFullRecordsShareEveryPreviewPageInOrder() {
        val id = seedSummaryFixture()
        val name = "Cable raise with a deliberately long exercise name for wrapping"
        runBlocking {
            val dao = container.database.dao()
            for (i in 1..30) {
                val occ = "long-$i"
                dao.insertSessionExercises(listOf(SessionExercise(occ, id, occ, "$name $i", 6 + i, 1, 1, 30, null)))
                dao.insertSets((1..(if (i == 30) 30 else 1)).map { rep ->
                    LoggedSet("$occ-$rep", occ, SetType.WORKING, rep, i.toDouble(), rep, null, rep.toLong())
                })
            }
        }
        openHistorySummary(id)
        compose.onNodeWithText("Share").performClick()
        for (full in listOf(false, true)) {
            if (full) compose.onNodeWithTag("segmented-Full record").performClick()
            awaitTag("share-page")
            val streams = shareStreams(Intent.ACTION_SEND_MULTIPLE)
            assertTrue(streams.size > 1)
            val descriptions = streams.mapIndexed { index, uri ->
                assertEquals("page-${index + 1}.png", uri.lastPathSegment)
                if (index > 0) compose.onNodeWithText("Next").performClick()
                awaitTag("share-page")
                compose.onNodeWithText("Page ${index + 1} of ${streams.size}").assertExists()
                compose.onNodeWithTag("share-page").fetchSemanticsNode()
                    .config[SemanticsProperties.ContentDescription].single()
            }
            val lines = descriptions.flatMap { it.lines() }
            assertEquals((1..30).map { "$name $it" }, lines.filter { it.startsWith(name) && "continued" !in it })
            if (full) {
                assertTrue(descriptions.drop(1).any { "$name 30 (continued)" in it })
                assertEquals((1..30).map { "Working  30 kg × $it" }, lines.filter { it.startsWith("Working  30 kg ×") })
            } else assertTrue(lines.none { "×" in it })
        }
        compose.onNodeWithTag("back").performClick()
        awaitTag("screen-WorkoutSummary")
    }

    @Test fun importedWorkoutCanRegenerateAnEvictedPageAndPrunesOnlyExpiredExports() {
        val context = compose.activity
        val fixture = InstrumentationRegistry.getInstrumentation().context.assets
            .open("strong-export-sanitized.csv").bufferedReader().use { it.readText() }
        val workout = runBlocking {
            container.repository.importStrong(fixture, listOf(
                StrongMapping(sourceName = "Seated Row (Cable)", existingExerciseId = seededId("exercise", "Seated Cable Row")),
            ))
            container.repository.history().first().first { it.templateNameSnapshot == "FBEOD" }
        }
        compose.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                BuhatTheme { WorkoutSummaryScreen(container.repository, workout.id, false, container.restTimer, {}) }
            }
        }
        awaitTag("summary-share")
        compose.onNodeWithTag("summary-share").performClick()
        awaitTag("share-page")
        val compact = shareStreams(Intent.ACTION_SEND).single()
        val expired = File(context.cacheDir, "workout-share/${UUID.randomUUID()}")
        assertTrue(expired.mkdir())
        File(expired, "page-1.png").writeText("expired")
        assertTrue(expired.setLastModified(1_000L))
        try {
            compose.onNodeWithTag("segmented-Full record").performClick()
            awaitTag("share-page")
            compose.waitUntil(5_000) { !expired.exists() }
            assertFalse("Starting a new export should prune expired files even if the chooser is cancelled", expired.exists())
            context.contentResolver.openInputStream(compact)!!.use { assertTrue(it.read() != -1) }
            val description = compose.onNodeWithTag("share-page").fetchSemanticsNode()
                .config[SemanticsProperties.ContentDescription].single()
            assertTrue("Failure  90 kg × 5  RIR 1" in description)
            assertFalse("Felt strong" in description)
            val full = shareStreams(Intent.ACTION_SEND).single()
            // Simulate Android reclaiming the cache while the preview is still on screen.
            assertEquals(1, context.contentResolver.delete(full, null, null))
            compose.onNodeWithText("Share").performClick()
            awaitTag("share-retry")
            compose.onNodeWithTag("share-retry").performClick()
            awaitTag("share-page")
            assertTrue(full != shareStreams(Intent.ACTION_SEND).single())
        } finally {
            expired.deleteRecursively()
        }
    }

    @Test fun maximumWidthWorkoutAndExerciseNamesFitWithTheirFirstSet() = runBlocking {
        val id = seedSummaryFixture()
        val saved = container.repository.finishedWorkout(id).first()!!
        val wideName = List(13) { "W".repeat(14) }.joinToString(" ")
        val exercise = saved.exercises.first().copy(exerciseNameSnapshot = "$wideName lift")
        val workout = saved.copy(templateNameSnapshot = wideName, exercises = listOf(exercise))
        for (full in listOf(false, true)) {
            val pages = renderWorkoutPages(compose.activity, workout, emptyMap(), WeightUnit.KG, full)
            assertTrue(wideName in pages.first().description)
            val exercisePage = pages.single { exercise.exerciseNameSnapshot in it.description.lines() }
            if (full) assertTrue("Warmup  40 kg × 10" in exercisePage.description)
        }
    }

    @Test fun restoringPreviewDuringReceiverLookupKeepsShareUsable() {
        val id = seedSummaryFixture()
        val visible = mutableStateOf(true)
        val lookup = CountDownLatch(1)
        val resume = CountDownLatch(1)
        val context = object : ContextWrapper(compose.activity) {
            override fun getPackageManager(): PackageManager {
                if (android.os.Looper.myLooper() != android.os.Looper.getMainLooper()) {
                    lookup.countDown()
                    check(resume.await(15, TimeUnit.SECONDS))
                }
                return super.getPackageManager()
            }
        }
        compose.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                val holder = rememberSaveableStateHolder()
                if (visible.value) holder.SaveableStateProvider(id) {
                    CompositionLocalProvider(LocalContext provides context) {
                        BuhatTheme { WorkoutSummaryScreen(container.repository, id, false, container.restTimer, {}) }
                    }
                }
            }
        }
        awaitTag("summary-share")
        compose.onNodeWithTag("summary-share").performClick()
        awaitTag("share-page")
        try {
            compose.onNodeWithText("Share").performClick()
            assertTrue(lookup.await(5, TimeUnit.SECONDS))
            compose.runOnIdle { visible.value = false }
            compose.waitForIdle()
        } finally {
            resume.countDown()
        }
        compose.runOnIdle { visible.value = true }
        awaitTag("share-page")
        compose.onNodeWithTag("share-send").assertIsEnabled()
    }

    @Test fun summarySurvivesActivityRecreation() {
        val id = seedSummaryFixture()
        openHistorySummary(id)

        compose.activityRule.scenario.recreate()
        awaitTag("screen-WorkoutSummary")
        compose.onNodeWithTag("summary-name").assertTextEquals("Phase 24 Fixture")
        compose.onNodeWithTag("summary-duration").assertTextEquals("45:00")
    }

    @Test fun deletingTheWorkoutWhileOpenShowsTheMissingState() {
        val id = seedSummaryFixture()
        openHistorySummary(id)

        runBlocking { container.repository.deleteFinishedSession(id) }
        awaitTag("summary-missing")
        compose.onNodeWithTag("summary-name").assertDoesNotExist()
    }

    @Test fun archivedExerciseOverrideAndGlobalVolumeConvertIndependently() {
        val id = seedSummaryFixture()
        runBlocking {
            container.database.dao().insertExercises(listOf(
                Exercise("fixture-bench", "Renamed bench", muscleGroup = "Chest", equipment = "Barbell",
                    isCustom = true, createdAt = 1L, archivedAt = 2L, weightUnitOverride = "LB"),
            ))
        }
        openHistorySummary(id)
        summaryItem("summary-volume-value").assertTextEquals("1940 kg")
        summaryItem("summary-set-set-bench-working").assertTextContains("176.4 lb × 8", substring = true)
        summaryItem("summary-set-set-bench-later").assertTextContains("132.3 lb × 10", substring = true)
        runBlocking { container.settingsStore.update { it.copy(unit = WeightUnit.LB) } }
        summaryItem("summary-volume-value").assertTextEquals("4277 lb")
        compose.onNodeWithTag("summary-share").performClick()
        for (mode in listOf("Compact", "Full record")) {
            compose.onNodeWithTag("segmented-$mode").performClick()
            awaitTag("share-page")
            val page = compose.onNodeWithTag("share-page").fetchSemanticsNode()
                .config[SemanticsProperties.ContentDescription].single()
            assertTrue("Expected 4,277 lb in $mode", "4277 lb volume" in page)
            if (mode == "Compact") assertFalse(page.contains("×"))
            else assertTrue("Expected the converted Bench set in Full record", "Working  176.4 lb × 8" in page)
        }
        assertEquals(80.0, runBlocking { container.database.dao().setById("set-bench-working")!!.weightKg }, 0.0)
    }

    @Test fun readWaitFailureAndRetryAreDistinctFromMissing() {
        val id = seedSummaryFixture()
        val gate = CompletableDeferred<Unit>()
        var failReads = true
        val disk = object : DataStore<Preferences> by preferences {
            override val data = flow {
                gate.await()
                if (failReads) throw IOException("read failed")
                emitAll(preferences.data)
            }
        }
        val repo = BuhatRepository(container.database, SettingsStore(disk), container.profileStore)
        compose.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                BuhatTheme {
                    WorkoutSummaryScreen(repo, id, false, container.restTimer, onBack = {})
                }
            }
        }
        awaitTag("summary-loading")
        gate.complete(Unit)
        awaitTag("summary-error")
        compose.onNodeWithTag("summary-missing").assertDoesNotExist()
        failReads = false
        compose.onNodeWithTag("summary-retry").performClick()
        awaitTag("summary-name")
        compose.onNodeWithTag("summary-name").assertTextEquals("Phase 24 Fixture")
    }

    @Test fun postCommitDiskFailureOpensSavedSummaryAndCleanupCanRetry() {
        var failWrites = false
        val disk = object : DataStore<Preferences> by preferences {
            override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences {
                if (failWrites) throw IOException("disk full")
                return preferences.updateData(transform)
            }
        }
        val store = SettingsStore(disk)
        val repo = BuhatRepository(container.database, store, container.profileStore)
        val timer = RestTimer(compose.activity.applicationContext, store)
        val id = runBlocking {
            store.update { it.copy(restWorkingSeconds = 0) }
            val id = repo.startSession(seededId("template", "Push Day A"), null)
            repo.logSet(repo.sessionExercises(id).first().first().id, SetType.WORKING, 80.0, 8, 2)
            id
        }
        compose.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                BuhatTheme {
                    BuhatApp(repo, container.profileStore, timer, container.backupController, container.diagnosticsController)
                }
            }
        }
        compose.onNodeWithTag("tab-Active").performClick()
        awaitTag("active-template")
        failWrites = true
        compose.onNodeWithTag("active-menu").performClick()
        compose.onNodeWithText("Finish workout").performClick()
        awaitTag("summary-cleanup-error")
        assertEquals(id, runBlocking { repo.finishedWorkout(id).first()!!.id })
        assertNull(runBlocking { repo.activeSession().first() })
        summaryItem("summary-cleanup-retry").performClick()
        awaitTag("summary-cleanup-error")
        failWrites = false
        summaryItem("summary-cleanup-retry").performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasTestTag("summary-cleanup-error")).fetchSemanticsNodes().isEmpty()
        }
        assertNull(runBlocking { store.settings.first().restEndsAt })
        assertEquals(1, runBlocking { repo.history().first().size })
        compose.onNodeWithTag("back").performClick()
        awaitTag("screen-Workouts")
    }
}

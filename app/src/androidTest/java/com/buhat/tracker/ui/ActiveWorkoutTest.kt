package com.buhat.tracker.ui

import android.Manifest
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.dp
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.buhat.tracker.BuhatApplication
import com.buhat.tracker.MainActivity
import com.buhat.tracker.data.seededId
import com.buhat.tracker.data.local.Gym
import com.buhat.tracker.domain.PreviousSetSource
import com.buhat.tracker.domain.SetSide
import com.buhat.tracker.domain.SetType
import com.buhat.tracker.domain.TemplateExerciseDraft
import com.buhat.tracker.domain.TrainingLevel
import com.buhat.tracker.domain.lbToKg
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runner.RunWith
import org.junit.runners.model.Statement
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class ActiveWorkoutTest {

    // Reset the container before the activity launches, so the UI never reads a closed database.
    @get:Rule(order = 0)
    val reset = TestRule { base: Statement, _: Description ->
        object : Statement() {
            override fun evaluate() {
                val app = ApplicationProvider.getApplicationContext<BuhatApplication>()
                app.resetForTest()
                // Timer/permission behavior has its own suite; keep logging tests out of the system prompt.
                runBlocking { app.container.settingsStore.update { it.copy(restWorkingSeconds = 0) } }
                base.evaluate()
            }
        }
    }

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    @Before
    fun grantNotifications() {
        InstrumentationRegistry.getInstrumentation().uiAutomation.grantRuntimePermission(
            ApplicationProvider.getApplicationContext<BuhatApplication>().packageName,
            Manifest.permission.POST_NOTIFICATIONS,
        )
    }

    private fun startPushDayA() {
        compose.onNodeWithTag("tab-Workouts").performClick()
        awaitTag("start-workout-Push Day A")
        compose.onNodeWithTag("start-workout-Push Day A").performClick()
        awaitTag("gym-choice-unassigned")
        compose.onNodeWithTag("gym-choice-unassigned").performClick()
        awaitTag("weight-input")
    }

    /** Captured fixture: the user's last Bench Press session was 80 kg for 10, 9, 8 reps. */
    private fun seedPreviousBenchSession() = runBlocking {
        val repo = ApplicationProvider.getApplicationContext<BuhatApplication>().container.repository
        val session = repo.startSession(seededId("template", "Push Day A"), null)
        val bench = repo.sessionExercises(session).first().first()
        repo.logSet(bench.id, SetType.WORKING, weightKg = 80.0, reps = 10, rir = 2)
        repo.logSet(bench.id, SetType.WORKING, weightKg = 80.0, reps = 9, rir = 2)
        repo.logSet(bench.id, SetType.WORKING, weightKg = 80.0, reps = 8, rir = 2)
        repo.finishSession(session)
    }

    private fun setLevel(level: TrainingLevel?) = runBlocking {
        val store = ApplicationProvider.getApplicationContext<BuhatApplication>().container.profileStore
        store.save(store.profile.first().copy(trainingLevel = level))
    }

    private fun awaitTag(tag: String) {
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun closeSummary() {
        awaitTag("screen-WorkoutSummary")
        compose.onNodeWithTag("back").performClick()
        awaitTag("screen-Workouts")
    }

    private fun awaitText(text: String) {
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun awaitPrescription(name: String, workingSets: Int, repMin: Int, repMax: Int) {
        compose.waitUntil(5_000) {
            runBlocking {
                val repo = ApplicationProvider.getApplicationContext<BuhatApplication>().container.repository
                val session = repo.activeSession().first() ?: return@runBlocking false
                val row = repo.sessionExercises(session.id).first().singleOrNull {
                    it.exerciseNameSnapshot == name
                }
                row != null && row.workingSets == workingSets &&
                    row.repMin == repMin && row.repMax == repMax
            }
        }
    }

    @Test
    fun idleRestCardExplainsAutomaticStartWithoutSkip() {
        startPushDayA()
        compose.onNodeWithText("Ready for next set").assertIsDisplayed()
        compose.onNodeWithText("Starts automatically after each set").assertIsDisplayed()
        compose.onNodeWithTag("skip-rest").assertDoesNotExist()
    }

    @Test
    fun loggingCardCarriesTheDesignRirHint() {
        startPushDayA()
        compose.onNodeWithText("RIR · 0 = failure, 1 = one more rep possible").assertExists()
    }

    @Test
    fun rirSelectorOffersExactlyZeroThroughFourPlus() {
        startPushDayA()
        for (tag in listOf("rir-0", "rir-1", "rir-2", "rir-3", "rir-4+")) {
            compose.onNodeWithTag(tag).performScrollTo().assertIsDisplayed()
        }
        compose.onNodeWithTag("rir-5").assertDoesNotExist()
        compose.onNodeWithTag("rir-2").assertIsSelected()
    }

    @Test
    fun loggingFourPlusStoresFourAndTheRowReadsFourPlus() {
        startPushDayA()
        compose.onNodeWithTag("weight-input").performScrollTo().performTextReplacement("80")
        compose.onNodeWithTag("reps-input").performScrollTo().performTextReplacement("8")
        compose.onNodeWithTag("rir-4+").performScrollTo().performClick()
        compose.onNodeWithTag("log-set").performScrollTo().performClick()

        awaitTag("set-row-1")
        compose.onNodeWithText("RIR 4+").assertExists()
        val stored = runBlocking {
            val repo = ApplicationProvider.getApplicationContext<BuhatApplication>().container.repository
            val session = repo.activeSession().first()!!
            val exercise = repo.sessionExercises(session.id).first().first()
            repo.loggedSets(exercise.id).first().single().rir
        }
        assertEquals(4, stored)
    }

    @Test
    fun storedRirFiveRendersAsFourPlusInTheLoggedRow() {
        runBlocking {
            val repo = ApplicationProvider.getApplicationContext<BuhatApplication>().container.repository
            val session = repo.startSession(seededId("template", "Push Day A"), null)
            val bench = repo.sessionExercises(session).first().first()
            repo.logSet(bench.id, SetType.WORKING, weightKg = 80.0, reps = 8, rir = 5)
        }
        compose.onNodeWithTag("tab-Active").performClick()

        awaitTag("set-row-1")
        compose.onNodeWithText("RIR 4+").assertExists()
    }

    @Test
    fun targetCardRendersStoredFiveAsFourPlus() {
        runBlocking {
            val repo = ApplicationProvider.getApplicationContext<BuhatApplication>().container.repository
            val template = repo.saveTemplate(
                id = null,
                name = "RIR five day",
                exercises = listOf(
                    TemplateExerciseDraft(
                        exerciseId = seededId("exercise", "Bench Press"),
                        workingSets = 1,
                        repMin = 6,
                        repMax = 8,
                        targetRir = 5,
                    ),
                ),
            )
            repo.startSession(template, null)
        }
        compose.onNodeWithTag("tab-Active").performClick()

        awaitTag("target-card")
        compose.onNodeWithText("Target RIR 4+").assertExists()
    }

    @Test
    fun setEditDialogUsesTheSameFourPlusSelector() {
        startPushDayA()
        compose.onNodeWithTag("weight-input").performScrollTo().performTextReplacement("80")
        compose.onNodeWithTag("reps-input").performScrollTo().performTextReplacement("8")
        compose.onNodeWithTag("log-set").performScrollTo().performClick()

        awaitTag("set-row-1")
        compose.onNodeWithTag("set-row-1").performScrollTo().performClick()
        for (tag in listOf("edit-rir-0", "edit-rir-1", "edit-rir-2", "edit-rir-3", "edit-rir-4+")) {
            compose.onNodeWithTag(tag).performScrollTo().assertIsDisplayed()
        }
        compose.onNodeWithTag("edit-rir-5").assertDoesNotExist()
        compose.onNodeWithTag("edit-rir-2").assertIsSelected()
    }

    @Test
    fun numericInputsHaveNamed48dpTouchTargetsIncludingTheEditor() {
        seedPreviousBenchSession()
        startPushDayA()
        awaitTag("weight-input")
        for ((tag, label) in listOf("weight-input" to "Weight (kg)", "reps-input" to "Reps")) {
            compose.onNodeWithTag(tag).performScrollTo().assertHeightIsAtLeast(48.dp)
                .assertContentDescriptionEquals(label)
        }
        compose.onNodeWithTag("log-set").performScrollTo().performClick()
        awaitTag("set-row-1")
        compose.onNodeWithTag("set-row-1").performScrollTo().performClick()
        for ((tag, label) in listOf("edit-weight-input" to "Weight (kg)", "edit-reps-input" to "Reps")) {
            compose.onNodeWithTag(tag).assertHeightIsAtLeast(48.dp).assertContentDescriptionEquals(label)
        }
    }

    @Test
    fun logsAWorkingSetAndShowsTheNextPositionTarget() {
        seedPreviousBenchSession()
        startPushDayA()

        // Position 1 source was 10 reps at 80 kg on a 6-8 exercise: 80 + 2.5 kg, restart at 6.
        awaitText("82.5 kg × 6")
        compose.onNodeWithText("Top of range reached. Add 2.5 kg, restart at 6.").assertExists()
        // Prefill is the raw source, not the target.
        compose.onNodeWithTag("weight-input").assertTextContains("80")
        compose.onNodeWithTag("reps-input").assertTextContains("10")

        compose.onNodeWithTag("weight-input").performTextReplacement("82.5")
        compose.onNodeWithTag("reps-input").performTextReplacement("7")
        compose.onNodeWithTag("log-set").performScrollTo().performClick()

        awaitRowText(1, "82.5 kg ↑ × 7")
        compose.onNodeWithTag("set-row-1").assert(hasStateDescription("Weight increased"))
        compose.onNode(hasTestTag("set-row-1") and hasText("RIR 2", substring = true)).assertExists()
        // Position 2 source was 9 reps at 80 kg: still top of range.
        compose.onNodeWithText("82.5 kg × 6").assertExists()

        compose.activityRule.scenario.recreate()
        compose.waitForIdle()

        awaitText("Push Day A")
        awaitRowText(1, "82.5 kg ↑ × 7")
    }

    @Test
    fun secondSetImprovementClearsBeginnerWarningOnlyWhileLoggedAsWork() {
        repeat(3) { seedPreviousBenchSession() }
        setLevel(TrainingLevel.BEGINNER)
        startPushDayA()
        val warning = "No increase in 2 workouts at this gym"
        awaitText(warning)
        awaitTagText("reps-input", "10")
        compose.onNodeWithTag("log-set").performScrollTo().performClick()
        awaitRowText(1, "80 kg × 10")
        awaitTagText("reps-input", "9")
        compose.onNodeWithTag("use-target").performScrollTo().performClick()
        compose.onNodeWithText(warning).assertExists()

        val db = ApplicationProvider.getApplicationContext<BuhatApplication>().container.database.openHelper.writableDatabase
        db.execSQL("CREATE TRIGGER ignore_set BEFORE INSERT ON LoggedSet BEGIN SELECT RAISE(IGNORE); END")
        compose.onNodeWithTag("log-set").performScrollTo().performClick()
        awaitText("Could not save the set. Try again.")
        compose.onNodeWithTag("set-row-2").assertDoesNotExist()
        compose.onNodeWithText(warning).assertExists()
        db.execSQL("DROP TRIGGER ignore_set")

        // Ten ties position 1, but beats position 2 by one rep.
        compose.onNodeWithTag("weight-input").performScrollTo().performTextReplacement("80")
        compose.onNodeWithTag("reps-input").performScrollTo().performTextReplacement("10")
        compose.onNodeWithText(warning).assertExists()
        compose.onNodeWithTag("log-set").performScrollTo().performClick()
        awaitRowText(2, "80 kg × 10 ↑")
        compose.onNodeWithTag("set-row-2").assert(hasStateDescription("Reps increased"))
        compose.onNodeWithText(warning).assertDoesNotExist()

        compose.onNodeWithTag("set-row-2").performScrollTo().performClick()
        compose.onNode(hasTestTag("segmented-Warmup") and hasAnyAncestor(isDialog())).performClick()
        compose.onNodeWithTag("save-set").performClick()
        awaitRowText(2, "80 kg × 10")
        awaitText(warning)

        compose.onNodeWithTag("weight-input").performScrollTo().performTextReplacement("82.5")
        compose.onNodeWithTag("reps-input").performScrollTo().performTextReplacement("10")
        compose.onNodeWithTag("log-set").performScrollTo().performClick()
        awaitRowText(3, "82.5 kg ↑ × 10 ↑")
        compose.onNodeWithTag("set-row-3").assert(hasStateDescription("Weight and reps increased"))
        compose.onNodeWithText(warning).assertDoesNotExist()
        compose.onNodeWithTag("set-row-3").performScrollTo().performClick()
        compose.onNodeWithTag("delete-set").performClick()
        awaitText(warning)
    }

    @Test
    fun changingLevelReevaluatesTwoStallsAndAnUnsetLevelOnlyPromptsForProfile() {
        repeat(3) { seedPreviousBenchSession() }
        startPushDayA()
        awaitText("Set your training level in Profile for plateau alerts.")
        val warning = "No increase in 2 workouts at this gym"
        compose.onNodeWithText(warning).assertDoesNotExist()
        for (level in listOf(TrainingLevel.INTERMEDIATE, TrainingLevel.ADVANCED)) {
            setLevel(TrainingLevel.BEGINNER)
            awaitText(warning)
            setLevel(level)
            compose.waitUntil(5_000) { compose.onAllNodes(hasText(warning)).fetchSemanticsNodes().isEmpty() }
        }
    }

    @Test
    fun intermediateAndAdvancedRequireFourFinishedRepeatsAndFollowGymCorrections() {
        repeat(5) { seedPreviousBenchSession() }
        setLevel(TrainingLevel.ADVANCED)
        startPushDayA()
        val warning = "No increase in 4 workouts at this gym"
        awaitText(warning)
        setLevel(null)
        awaitText("Set your training level in Profile for plateau alerts.")
        compose.onNodeWithText(warning).assertDoesNotExist()
        setLevel(TrainingLevel.INTERMEDIATE)
        awaitText(warning)

        val repo = ApplicationProvider.getApplicationContext<BuhatApplication>().container.repository
        val visits = runBlocking { repo.historyForExercise(seededId("exercise", "Bench Press")).first() }
        val south = runBlocking { repo.createGym("South") }
        runBlocking { repo.assignGym(setOf(visits.first().id), south) }
        compose.waitUntil(5_000) { compose.onAllNodes(hasText(warning)).fetchSemanticsNodes().isEmpty() }
        setLevel(TrainingLevel.BEGINNER)
        awaitText("No increase in 3 workouts at this gym")
        compose.onNodeWithTag("reps-input").performScrollTo().performTextReplacement("12")
        runBlocking { repo.assignGym(setOf(visits[1].id, visits[2].id), south) }
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasText("No increase in", substring = true)).fetchSemanticsNodes().isEmpty()
        }
        compose.onNodeWithTag("reps-input").assertTextEquals("12")
    }

    @Test
    fun lbExerciseLogsAndTargetsInPounds() {
        runBlocking {
            val repo = ApplicationProvider.getApplicationContext<BuhatApplication>().container.repository
            repo.saveExercisePreferences(seededId("exercise", "Bench Press"), "LB", null, null, false)
            val session = repo.startSession(seededId("template", "Push Day A"), null)
            val bench = repo.sessionExercises(session).first().first()
            repo.logSet(bench.id, SetType.WORKING, weightKg = lbToKg(135.0), reps = 10, rir = 2)
            repo.finishSession(session)
        }
        startPushDayA()

        // 135 lb top of range: 135 + 5 lb, restart at 6.
        awaitText("140 lb × 6")
        compose.onNodeWithText("Top of range reached. Add 5 lb, restart at 6.").assertExists()
        compose.onNodeWithTag("target-exercise-settings").assertExists()
        compose.onNodeWithTag("weight-input").assertTextContains("135")
        compose.onNodeWithTag("weight-input-plus").performScrollTo().performClick()
        compose.onNodeWithTag("weight-input").assertTextContains("140")

        compose.onNodeWithTag("weight-input").performTextReplacement("135")
        compose.onNodeWithTag("reps-input").performTextReplacement("8")
        compose.onNodeWithTag("log-set").performScrollTo().performClick()
        awaitText("135 lb × 8")

        val stored = runBlocking {
            val repo = ApplicationProvider.getApplicationContext<BuhatApplication>().container.repository
            val session = repo.activeSession().first()!!
            val exercise = repo.sessionExercises(session.id).first().first()
            repo.loggedSets(exercise.id).first().last().weightKg
        }
        assertEquals(lbToKg(135.0), stored, 0.0001)
    }

    @Test
    fun eachExerciseUsesItsOwnUnitInTheSameWorkout() {
        runBlocking {
            val repo = ApplicationProvider.getApplicationContext<BuhatApplication>().container.repository
            repo.saveExercisePreferences(seededId("exercise", "Bench Press"), "LB", null, null, false)
            repo.saveExercisePreferences(seededId("exercise", "Leg Extension"), "KG", null, null, false)
            val template = repo.saveTemplate(
                id = null,
                name = "Mixed units day",
                exercises = listOf(
                    TemplateExerciseDraft(
                        exerciseId = seededId("exercise", "Bench Press"),
                        workingSets = 1,
                        repMin = 6,
                        repMax = 10,
                        targetRir = 2,
                    ),
                    TemplateExerciseDraft(
                        exerciseId = seededId("exercise", "Leg Extension"),
                        workingSets = 1,
                        repMin = 6,
                        repMax = 10,
                        targetRir = 2,
                    ),
                ),
            )
            repo.startSession(template, null)
        }
        compose.onNodeWithTag("tab-Active").performClick()
        awaitTag("weight-input")

        compose.onNodeWithTag("weight-input").performScrollTo().performTextReplacement("100")
        compose.onNodeWithTag("reps-input").performScrollTo().performTextReplacement("8")
        compose.onNodeWithTag("log-set").performScrollTo().performClick()
        awaitText("100 lb × 8")

        compose.onNodeWithTag("active-menu").performScrollTo()
        compose.onNodeWithTag("exercise-chip-Leg Extension").performClick()
        compose.onNodeWithTag("exercise-chip-Leg Extension").assertIsSelected()
        compose.onNodeWithTag("weight-input").performScrollTo().performTextReplacement("50")
        compose.onNodeWithTag("reps-input").performScrollTo().performTextReplacement("8")
        compose.onNodeWithTag("log-set").performScrollTo().performClick()
        awaitText("50 kg × 8")

        compose.onNodeWithTag("active-menu").performScrollTo()
        compose.onNodeWithTag("exercise-chip-Bench Press").performClick()
        awaitText("100 lb × 8")
    }

    @Test
    fun targetCardSettingsChangesUnitMidSessionWithoutTouchingTheLoggedSetOrRest() {
        seedPreviousBenchSession()
        runBlocking {
            ApplicationProvider.getApplicationContext<BuhatApplication>().container.settingsStore
                .update { it.copy(restWorkingSeconds = 120) }
        }
        startPushDayA()
        awaitText("82.5 kg × 6")
        compose.onNodeWithTag("weight-input").performScrollTo().performTextReplacement("80")
        compose.onNodeWithTag("reps-input").performScrollTo().performTextReplacement("10")
        compose.onNodeWithTag("log-set").performScrollTo().performClick()
        awaitTag("set-row-1")

        awaitTag("skip-rest")
        val restBefore = runBlocking {
            ApplicationProvider.getApplicationContext<BuhatApplication>().container
                .settingsStore.settings.first().restEndsAt
        }
        assertNotNull(restBefore)

        compose.onNodeWithTag("target-exercise-settings").performScrollTo().performClick()
        awaitTag("exercise-settings")
        compose.onNodeWithTag("segmented-lb").performClick()
        compose.onNodeWithTag("pref-rest-value-plus").performClick()
        compose.onNodeWithTag("save-exercise-prefs").performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasTestTag("exercise-settings")).fetchSemanticsNodes().isEmpty()
        }

        // The logged 80 kg now reads 176.4 lb; the next target adds 5 lb. The running rest is untouched.
        awaitText("181.4 lb × 6")
        compose.onNodeWithText("Top of range reached. Add 5 lb, restart at 6.").assertExists()
        compose.onNodeWithTag("weight-input").assertTextContains("176.4")

        val after = runBlocking {
            val app = ApplicationProvider.getApplicationContext<BuhatApplication>()
            val session = app.container.repository.activeSession().first()!!
            val exercise = app.container.repository.sessionExercises(session.id).first().first()
            Triple(
                app.container.repository.exercise(exercise.exerciseId)!!,
                app.container.repository.loggedSets(exercise.id).first().single().weightKg,
                app.container.settingsStore.settings.first().restEndsAt,
            )
        }
        assertEquals("LB", after.first.weightUnitOverride)
        assertEquals(135, after.first.restWorkingSecondsOverride)
        assertEquals(80.0, after.second, 0.0001)
        assertEquals(restBefore, after.third)
    }

    @Test
    fun exerciseNoteEditsPersistIntoNextWorkoutAndClearWithoutChangingHistory() {
        val container = ApplicationProvider.getApplicationContext<BuhatApplication>().container
        runBlocking {
            container.repository.saveExercisePreferences(seededId("exercise", "Bench Press"), null, null, null, true)
        }
        startPushDayA()
        awaitTag("target-exercise-settings")
        compose.onNodeWithTag("exercise-note").assertDoesNotExist()
        compose.onNodeWithTag("target-exercise-settings").performScrollTo().performClick()
        compose.onNodeWithTag("pref-note").performScrollTo().performTextReplacement("Keep elbows tucked")
        compose.onNodeWithTag("save-exercise-prefs").performClick()
        awaitText("Keep elbows tucked")
        compose.onNodeWithTag("exercise-note").performScrollTo().assertTextEquals("Keep elbows tucked")
        assertTrue(runBlocking { container.repository.exercise(seededId("exercise", "Bench Press"))!!.isUnilateral })

        compose.onNodeWithTag("target-exercise-settings").performScrollTo().performClick()
        compose.onNodeWithTag("pref-note").assertTextContains("Keep elbows tucked")
        compose.onNodeWithTag("pref-note").performScrollTo().performTextReplacement("Unsaved draft")
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithTag("exercise-note").assertTextEquals("Keep elbows tucked")

        compose.activityRule.scenario.recreate()
        awaitTag("exercise-note")
        compose.onNodeWithTag("exercise-note").assertTextEquals("Keep elbows tucked")
        compose.onNodeWithTag("weight-input").performScrollTo().performTextReplacement("80")
        compose.onNodeWithTag("reps-input").performScrollTo().performTextReplacement("8")
        compose.onNodeWithTag("log-set").performScrollTo().performClick()
        awaitTag("set-row-1")
        compose.onNodeWithTag("active-menu").performScrollTo().performClick()
        compose.onNodeWithText("Finish workout").performClick()
        closeSummary()
        startPushDayA()
        awaitTag("exercise-note")
        compose.onNodeWithTag("exercise-note").assertTextEquals("Keep elbows tucked")
        compose.onNodeWithTag("target-exercise-settings").performScrollTo().performClick()
        compose.onNodeWithTag("pref-note").performScrollTo().performTextReplacement(" \n\t")
        compose.onNodeWithTag("save-exercise-prefs").performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasTestTag("exercise-settings")).fetchSemanticsNodes().isEmpty()
        }
        compose.onNodeWithTag("exercise-note").assertDoesNotExist()
        runBlocking {
            assertNull(container.repository.exercise(seededId("exercise", "Bench Press"))!!.note)
            assertTrue(container.repository.exercise(seededId("exercise", "Bench Press"))!!.isUnilateral)
            assertNull(container.repository.history().first().single().exercises.first().note)
            assertEquals(false, container.repository.activeSession().first()!!.structureDirty)
        }
    }

    @Test
    fun exerciseNoteLimitRejectsOverlongDraftWithoutTruncating() {
        startPushDayA()
        awaitTag("target-exercise-settings")
        compose.onNodeWithTag("target-exercise-settings").performScrollTo().performClick()
        compose.onNodeWithTag("pref-note").performScrollTo().performTextReplacement("n".repeat(2000))
        compose.onNodeWithTag("save-exercise-prefs").performClick()
        awaitTag("exercise-note")
        compose.onNodeWithTag("exercise-note").assertTextEquals("n".repeat(2000))
        compose.onNodeWithTag("target-exercise-settings").performScrollTo().performClick()
        compose.onNodeWithTag("pref-note").performScrollTo().performTextReplacement("n".repeat(2001))
        compose.onNodeWithTag("save-exercise-prefs").assertIsNotEnabled()
        compose.onNodeWithTag("pref-note").assertTextContains("n".repeat(2001))
        compose.onNodeWithText("Note must be 2000 characters or fewer.").assertExists()
        compose.onNodeWithText("Cancel").performClick()
        assertEquals("n".repeat(2000), runBlocking {
            ApplicationProvider.getApplicationContext<BuhatApplication>().container.repository
                .exercise(seededId("exercise", "Bench Press"))!!.note
        })
    }

    @Test
    fun failedExerciseNoteSaveKeepsDraftAndCanRetry() {
        startPushDayA()
        val database = ApplicationProvider.getApplicationContext<BuhatApplication>().container.database
        database.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER fail_note BEFORE UPDATE ON Exercise BEGIN SELECT RAISE(ABORT, 'disk write failed'); END",
        )
        compose.onNodeWithTag("target-exercise-settings").performScrollTo().performClick()
        compose.onNodeWithTag("pref-note").performScrollTo().performTextReplacement("Keep elbows tucked")
        compose.onNodeWithTag("save-exercise-prefs").performClick()
        awaitText("Could not save exercise settings. Try again.")
        compose.onNodeWithTag("pref-note").assertTextContains("Keep elbows tucked")
        assertNull(runBlocking { database.dao().exerciseById(seededId("exercise", "Bench Press"))!!.note })
        database.openHelper.writableDatabase.execSQL("DROP TRIGGER fail_note")
        compose.onNodeWithTag("save-exercise-prefs").performClick()
        awaitTag("exercise-note")
        compose.onNodeWithTag("exercise-note").assertTextEquals("Keep elbows tucked")
    }

    @Test
    fun selectingExerciseHidesPreviousNoteWhileItsDatabaseReadIsPending() {
        val container = ApplicationProvider.getApplicationContext<BuhatApplication>().container
        runBlocking {
            container.repository.saveExercisePreferences(
                seededId("exercise", "Bench Press"), null, null, "Keep elbows tucked", false,
            )
            container.repository.saveExercisePreferences(
                seededId("exercise", "Incline Dumbbell Press"), null, null, "Pause at the bottom", false,
            )
        }
        startPushDayA()
        awaitTag("exercise-note")
        compose.onNodeWithTag("exercise-note").assertTextEquals("Keep elbows tucked")
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        // Hold the real in-memory SQLite connection so the next exercise query cannot finish.
        val blocker = Thread {
            runBlocking {
                container.database.withTransaction {
                    container.database.dao().deleteSetById("transaction-blocker")
                    entered.countDown()
                    release.await(20, TimeUnit.SECONDS)
                }
            }
        }.apply { start() }
        try {
            assertTrue(entered.await(5, TimeUnit.SECONDS))
            compose.onNodeWithTag("exercise-chip-Incline Dumbbell Press").performScrollTo().performClick()
            compose.onNodeWithTag("exercise-chip-Incline Dumbbell Press").assertIsSelected()
            compose.onNodeWithTag("exercise-note").assertDoesNotExist()
            compose.onNodeWithTag("target-exercise-settings").assertDoesNotExist()
        } finally {
            release.countDown()
            blocker.join(5_000)
        }
        awaitText("Pause at the bottom")
        compose.onNodeWithTag("exercise-note").assertTextEquals("Pause at the bottom")
        compose.onNodeWithTag("target-exercise-settings").assertExists()
    }

    @Test
    fun reorderKeepsSelectionSetsAndRestThroughRecreationAndFinish() {
        val container = ApplicationProvider.getApplicationContext<BuhatApplication>().container
        runBlocking { container.settingsStore.update { it.copy(restWorkingSeconds = 600) } }
        startPushDayA()
        compose.onNodeWithTag("weight-input").performScrollTo().performTextReplacement("80")
        compose.onNodeWithTag("reps-input").performScrollTo().performTextReplacement("8")
        compose.onNodeWithTag("log-set").performScrollTo().performClick()
        awaitTag("set-row-1")
        val restBefore = runBlocking { container.settingsStore.settings.first().restEndsAt }
        assertNotNull(restBefore)

        compose.onNodeWithTag("active-menu").performScrollTo().performClick()
        compose.onNodeWithTag("edit-order").performClick()
        compose.onNodeWithTag("order-up-Bench Press").assertIsNotEnabled()
        compose.onNodeWithTag("order-down-Cable Fly").assertIsNotEnabled()
        compose.onNodeWithTag("order-up-Cable Fly").assertHeightIsAtLeast(48.dp)
            .assertContentDescriptionEquals("Move Cable Fly up").performClick()
        awaitOrder(listOf("Bench Press", "Cable Fly", "Incline Dumbbell Press"))
        compose.onNodeWithTag("order-up-Cable Fly").performClick()
        awaitOrder(listOf("Cable Fly", "Bench Press", "Incline Dumbbell Press"))
        compose.onNodeWithTag("order-up-Cable Fly").assertIsNotEnabled()
        val rowTops = listOf("Cable Fly", "Bench Press", "Incline Dumbbell Press").map {
            compose.onNodeWithTag("order-up-$it").getUnclippedBoundsInRoot().top
        }
        assertTrue(rowTops[0] < rowTops[1] && rowTops[1] < rowTops[2])
        compose.onNodeWithTag("close-order").performClick()

        assertReorderedChips()
        compose.onNodeWithTag("exercise-chip-Bench Press").assertIsSelected()
        compose.onNodeWithText("80 kg × 8").assertExists()
        assertEquals(restBefore, runBlocking { container.settingsStore.settings.first().restEndsAt })

        compose.activityRule.scenario.recreate()
        awaitTag("exercise-chip-Bench Press")
        assertReorderedChips()
        compose.onNodeWithTag("exercise-chip-Bench Press").assertIsSelected()
        awaitText("80 kg × 8")
        assertEquals(restBefore, runBlocking { container.settingsStore.settings.first().restEndsAt })

        compose.onNodeWithTag("active-menu").performScrollTo().performClick()
        compose.onNodeWithText("Finish workout").performClick()
        awaitTag("finish-prompt")
        compose.onNodeWithTag("finish-this-workout-only").performClick()
        closeSummary()
        runBlocking {
            val history = container.repository.history().first().single()
            assertEquals(listOf("Cable Fly", "Bench Press", "Incline Dumbbell Press"),
                history.exercises.map { it.exerciseNameSnapshot })
            assertEquals(80.0, history.exercises[1].sets.single().weightKg, 0.0)
            assertEquals(listOf("Bench Press", "Incline Dumbbell Press", "Cable Fly"),
                container.repository.loadTemplateDraft(seededId("template", "Push Day A"))!!
                    .exercises.map { it.exerciseName })
        }
        compose.onNodeWithTag("tab-Home").performClick()
        val homeTags = listOf("Cable Fly", "Bench Press", "Incline Dumbbell Press")
            .map { "home-exercise-${seededId("exercise", it)}" }
        awaitTag(homeTags[0])
        val lefts = homeTags.map { compose.onNodeWithTag(it).getUnclippedBoundsInRoot().left }
        assertTrue(lefts[0] < lefts[1] && lefts[1] < lefts[2])
    }

    @Test
    fun singleExerciseOrderHasDisabledArrows() {
        val container = ApplicationProvider.getApplicationContext<BuhatApplication>().container
        runBlocking {
            val template = container.repository.saveTemplate(null, "Bench only",
                listOf(TemplateExerciseDraft(seededId("exercise", "Bench Press"), workingSets = 3, repMin = 6, repMax = 8)))
            container.repository.startSession(template, null)
        }
        compose.onNodeWithTag("tab-Active").performClick()
        awaitTag("active-menu")
        compose.onNodeWithTag("active-menu").performClick()
        compose.onNodeWithTag("edit-order").performClick()

        compose.onNodeWithTag("order-up-Bench Press").assertIsNotEnabled()
        compose.onNodeWithTag("order-down-Bench Press").assertIsNotEnabled()
        compose.onNodeWithTag("close-order").performClick()
        compose.onNodeWithTag("exercise-chip-Bench Press").assertIsSelected()
    }

    @Test
    fun failedReorderShowsErrorAndCanBeRetried() {
        startPushDayA()
        val database = ApplicationProvider.getApplicationContext<BuhatApplication>().container.database
        database.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER fail_reorder BEFORE UPDATE OF position ON SessionExercise " +
                "WHEN NEW.position = 2 BEGIN SELECT RAISE(ABORT, 'disk write failed'); END",
        )
        compose.onNodeWithTag("active-menu").performClick()
        compose.onNodeWithTag("edit-order").performClick()
        compose.onNodeWithTag("order-up-Cable Fly").performClick()
        awaitTag("order-error")
        compose.onNodeWithTag("order-error").assertIsDisplayed()
        awaitOrder(listOf("Bench Press", "Incline Dumbbell Press", "Cable Fly"))

        database.openHelper.writableDatabase.execSQL("DROP TRIGGER fail_reorder")
        compose.onNodeWithTag("order-up-Cable Fly").performClick()
        awaitOrder(listOf("Bench Press", "Cable Fly", "Incline Dumbbell Press"))
        compose.onNodeWithTag("order-error").assertDoesNotExist()
        // Exercise the downward move as well as the upward path.
        compose.onNodeWithTag("order-down-Cable Fly").performClick()
        awaitOrder(listOf("Bench Press", "Incline Dumbbell Press", "Cable Fly"))
    }

    @Test
    fun reorderDisablesArrowsWhileTheDatabaseWriteIsPending() {
        startPushDayA()
        compose.onNodeWithTag("active-menu").performClick()
        compose.onNodeWithTag("edit-order").performClick()
        val database = ApplicationProvider.getApplicationContext<BuhatApplication>().container.database
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val blocker = Thread {
            runBlocking {
                database.withTransaction {
                    database.dao().deleteSetById("transaction-blocker")
                    entered.countDown()
                    release.await(10, TimeUnit.SECONDS)
                }
            }
        }.apply { start() }
        try {
            assertTrue(entered.await(5, TimeUnit.SECONDS))
            compose.onNodeWithTag("order-up-Cable Fly").performClick()
            for (name in listOf("Bench Press", "Incline Dumbbell Press", "Cable Fly")) {
                compose.onNodeWithTag("order-up-$name").assertIsNotEnabled()
                compose.onNodeWithTag("order-down-$name").assertIsNotEnabled()
            }
        } finally {
            release.countDown()
            blocker.join(5_000)
        }
        awaitOrder(listOf("Bench Press", "Cable Fly", "Incline Dumbbell Press"))
    }

    @Test
    fun twoMovesInTheSameFrameKeepTheFirstAndRejectTheSecond() {
        startPushDayA()
        compose.onNodeWithTag("active-menu").performClick()
        compose.onNodeWithTag("edit-order").performClick()
        awaitTag("order-up-Cable Fly")

        // Both handlers come from one composition, before anything can disable them.
        val up = compose.onNodeWithTag("order-up-Cable Fly").fetchSemanticsNode()
        val down = compose.onNodeWithTag("order-down-Bench Press").fetchSemanticsNode()
        compose.runOnIdle {
            up.config[SemanticsActions.OnClick].action!!.invoke()
            down.config[SemanticsActions.OnClick].action!!.invoke()
        }

        awaitOrder(listOf("Bench Press", "Cable Fly", "Incline Dumbbell Press"))
    }

    private fun awaitOrder(names: List<String>) {
        compose.waitUntil(5_000) {
            runBlocking {
                val repo = ApplicationProvider.getApplicationContext<BuhatApplication>().container.repository
                val session = repo.activeSession().first()!!
                repo.sessionExercises(session.id).first().map { it.exerciseNameSnapshot } == names
            }
        }
        compose.waitForIdle()
    }

    private fun assertReorderedChips() {
        val lefts = listOf("Cable Fly", "Bench Press", "Incline Dumbbell Press").map {
            compose.onNodeWithTag("exercise-chip-$it").getUnclippedBoundsInRoot().left
        }
        assertTrue(lefts[0] < lefts[1] && lefts[1] < lefts[2])
    }

    @Test
    fun addExerciseMidWorkoutPersistsAndPromptsOnFinish() {
        startPushDayA()

        compose.onNodeWithTag("active-menu").performClick()
        compose.onNodeWithTag("add-session-exercise").performClick()
        awaitTag("session-picker-search")
        compose.onNodeWithTag("session-picker-search").performTextReplacement("cable row")
        compose.onNodeWithTag("session-picker-Seated Cable Row").performClick()
        awaitTag("session-sets")
        compose.onNodeWithTag("session-sets").performTextReplacement("4")
        compose.onNodeWithTag("session-rep-min").performTextReplacement("6")
        compose.onNodeWithTag("session-rep-max").performTextReplacement("8")
        compose.onNodeWithTag("session-rir").performTextReplacement("1")
        compose.onNodeWithTag("save-session-exercise").performClick()

        awaitTag("exercise-chip-Seated Cable Row")
        runBlocking {
            val repo = ApplicationProvider.getApplicationContext<BuhatApplication>().container.repository
            val session = repo.activeSession().first()!!
            val added = repo.sessionExercises(session.id).first()
                .single { it.exerciseNameSnapshot == "Seated Cable Row" }
            assertEquals(
                listOf(4, 4, 6, 8, 1),
                listOf(added.position, added.workingSets, added.repMin, added.repMax, added.targetRir),
            )
            assertTrue(session.structureDirty)
        }

        compose.onNodeWithTag("active-menu").performScrollTo().performClick()
        compose.onNodeWithText("Finish workout").performClick()
        awaitTag("finish-prompt")
    }

    @Test
    fun editExerciseUpdatesTheTargetRangeAndThisWorkoutOnlyLeavesTheTemplate() {
        startPushDayA()
        compose.onNodeWithTag("weight-input").performScrollTo().performTextReplacement("80")
        compose.onNodeWithTag("reps-input").performScrollTo().performTextReplacement("8")
        compose.onNodeWithTag("log-set").performScrollTo().performClick()
        awaitTag("set-row-1")

        compose.onNodeWithTag("edit-session-exercise").performScrollTo().performClick()
        awaitTag("session-sets")
        compose.onNodeWithTag("session-sets").performTextReplacement("4")
        compose.onNodeWithTag("session-rep-min").performTextReplacement("8")
        compose.onNodeWithTag("session-rep-max").performTextReplacement("10")
        compose.onNodeWithTag("save-session-exercise").performClick()
        awaitPrescription("Bench Press", 4, 8, 10)
        compose.onNodeWithText("Target today · 8–10 rep range").assertExists()

        val sessionId = runBlocking {
            ApplicationProvider.getApplicationContext<BuhatApplication>().container.repository
                .activeSession().first()!!.id
        }
        compose.onNodeWithTag("active-menu").performScrollTo().performClick()
        compose.onNodeWithText("Finish workout").performClick()
        awaitTag("finish-prompt")
        compose.onNodeWithTag("finish-this-workout-only").performClick()
        closeSummary()

        runBlocking {
            val repo = ApplicationProvider.getApplicationContext<BuhatApplication>().container.repository
            val bench = repo.sessionExercises(sessionId).first().first()
            assertEquals(listOf(4, 8, 10), listOf(bench.workingSets, bench.repMin, bench.repMax))
            val templateBench = repo.loadTemplateDraft(seededId("template", "Push Day A"))!!.exercises.first()
            assertEquals(listOf(3, 6, 8), listOf(templateBench.workingSets, templateBench.repMin, templateBench.repMax))
        }
    }

    @Test
    fun replaceAfterSetsKeepsEarlierSetsAndSelectsTheReplacement() {
        startPushDayA()
        compose.onNodeWithTag("weight-input").performScrollTo().performTextReplacement("80")
        compose.onNodeWithTag("reps-input").performScrollTo().performTextReplacement("8")
        compose.onNodeWithTag("log-set").performScrollTo().performClick()
        awaitTag("set-row-1")
        compose.onNodeWithTag("weight-input").performScrollTo().performTextReplacement("80")
        compose.onNodeWithTag("reps-input").performScrollTo().performTextReplacement("7")
        compose.onNodeWithTag("log-set").performScrollTo().performClick()
        awaitTag("set-row-2")

        compose.onNodeWithTag("replace-session-exercise").performScrollTo().performClick()
        awaitTag("session-picker-search")
        compose.onNodeWithTag("session-picker-Seated Cable Row").performScrollTo().performClick()
        awaitTag("exercise-chip-Seated Cable Row")
        compose.onNodeWithTag("exercise-chip-Seated Cable Row").assertIsSelected()
        compose.onNodeWithTag("weight-input").performScrollTo().performTextReplacement("85")
        compose.onNodeWithTag("reps-input").performScrollTo().performTextReplacement("6")
        compose.onNodeWithTag("log-set").performScrollTo().performClick()
        awaitTag("set-row-1")
        compose.onNodeWithTag("weight-input").performScrollTo().performTextReplacement("85")
        compose.onNodeWithTag("reps-input").performScrollTo().performTextReplacement("5")
        compose.onNodeWithTag("log-set").performScrollTo().performClick()
        awaitTag("set-row-2")

        compose.onNodeWithTag("active-menu").performScrollTo().performClick()
        compose.onNodeWithText("Finish workout").performClick()
        awaitTag("finish-prompt")
        compose.onNodeWithTag("finish-this-workout-only").performClick()
        closeSummary()

        runBlocking {
            val history = ApplicationProvider.getApplicationContext<BuhatApplication>()
                .container.repository.history().first().single()
            assertEquals(
                listOf("Bench Press", "Seated Cable Row", "Incline Dumbbell Press", "Cable Fly"),
                history.exercises.map { it.exerciseNameSnapshot },
            )
            assertEquals(listOf(80.0, 80.0), history.exercises[0].sets.map { it.weightKg })
            assertEquals(listOf(85.0, 85.0), history.exercises[1].sets.map { it.weightKg })
        }
    }

    @Test
    fun unloggedExerciseCanBeRemovedAndALoggedOneCannot() {
        startPushDayA()
        compose.onNodeWithTag("exercise-chip-Incline Dumbbell Press").performScrollTo().performClick()
        compose.onNodeWithTag("remove-session-exercise").performScrollTo().performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasTestTag("exercise-chip-Incline Dumbbell Press"))
                .fetchSemanticsNodes().isEmpty()
        }
        runBlocking {
            val repo = ApplicationProvider.getApplicationContext<BuhatApplication>().container.repository
            val session = repo.activeSession().first()!!
            val rows = repo.sessionExercises(session.id).first()
            assertEquals(listOf("Bench Press", "Cable Fly"), rows.map { it.exerciseNameSnapshot })
            assertEquals(listOf(1, 2), rows.map { it.position })
        }

        compose.onNodeWithTag("exercise-chip-Bench Press").performScrollTo().performClick()
        compose.onNodeWithTag("weight-input").performScrollTo().performTextReplacement("80")
        compose.onNodeWithTag("reps-input").performScrollTo().performTextReplacement("8")
        compose.onNodeWithTag("log-set").performScrollTo().performClick()
        awaitTag("set-row-1")
        compose.onNodeWithTag("remove-session-exercise").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun finishWithUpdateTemplateCreatesACustomCopyOfThePremade() {
        startPushDayA()
        compose.onNodeWithTag("weight-input").performScrollTo().performTextReplacement("80")
        compose.onNodeWithTag("reps-input").performScrollTo().performTextReplacement("8")
        compose.onNodeWithTag("log-set").performScrollTo().performClick()
        awaitTag("set-row-1")
        compose.onNodeWithTag("edit-session-exercise").performScrollTo().performClick()
        awaitTag("session-sets")
        compose.onNodeWithTag("session-sets").performTextReplacement("4")
        compose.onNodeWithTag("save-session-exercise").performClick()
        awaitPrescription("Bench Press", 4, 6, 8)

        compose.onNodeWithTag("active-menu").performScrollTo().performClick()
        compose.onNodeWithText("Finish workout").performClick()
        awaitTag("finish-prompt")
        compose.onNodeWithTag("finish-update-template").performClick()
        closeSummary()

        runBlocking {
            val repo = ApplicationProvider.getApplicationContext<BuhatApplication>().container.repository
            val premade = repo.loadTemplateDraft(seededId("template", "Push Day A"))!!
            assertEquals(3, premade.exercises.first().workingSets)
            val copy = repo.templates().first().single { it.name == "Push Day A (copy)" }
            assertEquals(false, copy.isPremade)
            assertEquals(4, repo.loadTemplateDraft(copy.id)!!.exercises.first().workingSets)
        }
    }

    @Test
    fun failedTemplateSaveBackShowsTheErrorAndKeepsTheWorkoutActive() {
        startPushDayA()
        val container = ApplicationProvider.getApplicationContext<BuhatApplication>().container
        runBlocking {
            val session = container.repository.activeSession().first()!!
            val bench = container.repository.sessionExercises(session.id).first().first()
            container.repository.editSessionExercise(bench.id, workingSets = 4, repMin = 6, repMax = 8, targetRir = null)
            container.repository.logSet(bench.id, SetType.WORKING, 80.0, 8, 2)
        }
        container.database.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER fail_finish_template BEFORE INSERT ON TemplateExercise " +
                "BEGIN SELECT RAISE(ABORT, 'disk write failed'); END",
        )

        compose.onNodeWithTag("active-menu").performScrollTo().performClick()
        compose.onNodeWithText("Finish workout").performClick()
        awaitTag("finish-prompt")
        compose.onNodeWithTag("finish-update-template").performClick()
        awaitTag("finish-error")
        runBlocking {
            val session = container.repository.activeSession().first()!!
            assertTrue(session.structureDirty)
            assertNull(container.repository.templates().first().singleOrNull { it.name == "Push Day A (copy)" })
        }

        container.database.openHelper.writableDatabase.execSQL("DROP TRIGGER fail_finish_template")
        compose.onNodeWithTag("finish-update-template").performClick()
        closeSummary()
        runBlocking {
            assertNull(container.repository.activeSession().first())
            assertNotNull(container.repository.templates().first().singleOrNull { it.name == "Push Day A (copy)" })
        }
    }

    @Test
    fun finishFailureWithoutAStructureChangeShowsTheErrorAndKeepsTheWorkoutActive() {
        startPushDayA()
        compose.onNodeWithTag("weight-input").performScrollTo().performTextReplacement("80")
        compose.onNodeWithTag("reps-input").performScrollTo().performTextReplacement("8")
        compose.onNodeWithTag("log-set").performScrollTo().performClick()
        awaitTag("set-row-1")
        val container = ApplicationProvider.getApplicationContext<BuhatApplication>().container
        container.database.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER fail_finish_session BEFORE UPDATE ON WorkoutSession " +
                "BEGIN SELECT RAISE(ABORT, 'disk write failed'); END",
        )

        compose.onNodeWithTag("active-menu").performScrollTo().performClick()
        compose.onNodeWithText("Finish workout").performClick()
        awaitTag("finish-error")
        runBlocking {
            assertNotNull(container.repository.activeSession().first())
        }

        container.database.openHelper.writableDatabase.execSQL("DROP TRIGGER fail_finish_session")
        compose.onNodeWithTag("active-menu").performScrollTo().performClick()
        compose.onNodeWithText("Finish workout").performClick()
        closeSummary()
    }

    @Test
    fun workoutNotesSurviveRecreationAndFinishUnderTheirOwnExercise() {
        startPushDayA()
        val repo = ApplicationProvider.getApplicationContext<BuhatApplication>().container.repository
        val session = runBlocking { repo.activeSession().first()!!.id }
        runBlocking {
            repo.saveExercisePreferences(seededId("exercise", "Bench Press"), null, null, "Keep elbows tucked", false)
        }
        compose.onNodeWithText("Add note").performScrollTo().performClick()
        compose.onNodeWithTag("workout-note-input").performTextReplacement("Grip slipped today")
        compose.onNodeWithText("Save").performClick()
        awaitText("Grip slipped today")
        compose.onNodeWithTag("exercise-chip-Incline Dumbbell Press").performScrollTo().performClick()
        compose.onNodeWithText("Grip slipped today").assertDoesNotExist()
        compose.onNodeWithText("Add note").performScrollTo().performClick()
        compose.onNodeWithTag("workout-note-input").performTextReplacement("Lowered the bench")
        compose.activityRule.scenario.recreate()
        awaitTag("workout-note-input")
        compose.onNodeWithTag("workout-note-input").assertTextContains("Lowered the bench")
        compose.onNodeWithText("Save").performClick()
        awaitText("Lowered the bench")
        compose.onNodeWithTag("exercise-chip-Bench Press").performScrollTo().performClick()
        compose.onNodeWithTag("exercise-note").assertTextEquals("Keep elbows tucked")
        compose.onNodeWithText("Grip slipped today").assertExists()
        compose.onNodeWithTag("edit-workout-note").performScrollTo().performClick()
        compose.onNodeWithTag("workout-note-input").assertTextContains("Grip slipped today")
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithTag("weight-input").performScrollTo().performTextReplacement("80")
        compose.onNodeWithTag("reps-input").performScrollTo().performTextReplacement("8")
        compose.onNodeWithTag("log-set").performScrollTo().performClick()
        awaitTag("set-row-1")
        compose.onNodeWithTag("active-menu").performScrollTo().performClick()
        compose.onNodeWithText("Finish workout").performClick()
        awaitTag("screen-WorkoutSummary")
        for (note in listOf("Grip slipped today", "Lowered the bench")) {
            compose.onNodeWithTag("screen-WorkoutSummary").performScrollToNode(hasText(note))
            compose.onNodeWithText(note).assertExists()
        }
        closeSummary()
        compose.onNodeWithTag("tab-Progress").performClick()
        compose.onNodeWithTag("segmented-History").performClick()
        awaitTag("workout-history-$session")
        compose.onNodeWithTag("workout-history-$session").performClick()
        compose.onNodeWithText("Grip slipped today").assertExists()
        compose.onNodeWithText("Lowered the bench").assertExists()
    }

    @Test
    fun savedWorkoutNoteSurvivesCancelledRemovalAndOnlyConfirmedReplacementClearsIt() {
        startPushDayA()
        val repo = ApplicationProvider.getApplicationContext<BuhatApplication>().container.repository
        val session = runBlocking { repo.activeSession().first()!!.id }
        val bench = runBlocking { repo.sessionExercises(session).first().first() }
        compose.onNodeWithText("Add note").performScrollTo().performClick()
        compose.onNodeWithTag("workout-note-input").performTextReplacement("Left shoulder sore")
        compose.onNodeWithText("Save").performClick()
        awaitText("Left shoulder sore")

        compose.onNodeWithTag("remove-session-exercise").performScrollTo().performClick()
        awaitText("Remove exercise and workout note?")
        compose.onNodeWithText("Cancel").performClick()
        fun pickReplacement() {
            compose.onNodeWithTag("replace-session-exercise").performScrollTo().performClick()
            compose.onNodeWithTag("session-picker-Seated Cable Row").performScrollTo().performClick()
            awaitText("Replace exercise and remove workout note?")
        }
        pickReplacement()
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithTag("exercise-chip-Bench Press").assertIsSelected()
        compose.onNodeWithText("Left shoulder sore").assertExists()
        pickReplacement()
        compose.onNodeWithTag("confirm-note-removal").performClick()
        awaitTag("exercise-chip-Seated Cable Row")
        val rows = runBlocking { repo.sessionExercises(session).first() }
        assertEquals(3, rows.size)
        assertEquals("Seated Cable Row", rows.single { it.id == bench.id }.exerciseNameSnapshot)
        assertNull(rows.single { it.id == bench.id }.note)
    }

    @Test
    fun confirmedRemovalOfANotedExerciseDeletesItWithItsNote() {
        startPushDayA()
        val repo = ApplicationProvider.getApplicationContext<BuhatApplication>().container.repository
        val session = runBlocking { repo.activeSession().first()!!.id }
        val bench = runBlocking { repo.sessionExercises(session).first().first() }
        runBlocking { repo.saveSessionExerciseNote(bench.id, "Left shoulder sore") }
        awaitText("Left shoulder sore")

        compose.onNodeWithTag("remove-session-exercise").performScrollTo().performClick()
        awaitText("Remove exercise and workout note?")
        compose.onNodeWithTag("confirm-note-removal").performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasTestTag("exercise-chip-Bench Press")).fetchSemanticsNodes().isEmpty()
        }
        assertNull(runBlocking { repo.sessionExercises(session).first().singleOrNull { it.id == bench.id } })
    }

    @Test
    fun workoutNoteSaveFailureKeepsEditableDraftForRetry() {
        startPushDayA()
        val db = ApplicationProvider.getApplicationContext<BuhatApplication>().container.database.openHelper.writableDatabase
        db.execSQL("CREATE TRIGGER fail_note BEFORE UPDATE OF note ON SessionExercise BEGIN SELECT RAISE(ABORT, 'disk write failed'); END")
        compose.onNodeWithText("Add note").performScrollTo().performClick()
        compose.onNodeWithTag("workout-note-input").performTextReplacement("Left shoulder sore")
        compose.onNodeWithText("Save").performClick()
        awaitTag("workout-note-error")
        compose.onNodeWithTag("workout-note-input").assertTextContains("Left shoulder sore")
        db.execSQL("DROP TRIGGER fail_note")
        compose.onNodeWithText("Save").performClick()
        awaitText("Edit note")
        compose.onNodeWithText("Left shoulder sore").assertExists()
    }

    @Test
    fun failedNoteSaveErrorSurvivesRecreationAndRetries() {
        startPushDayA()
        val container = ApplicationProvider.getApplicationContext<BuhatApplication>().container
        val db = container.database.openHelper.writableDatabase
        db.execSQL("CREATE TRIGGER fail_note BEFORE UPDATE OF note ON SessionExercise BEGIN SELECT RAISE(ABORT, 'disk write failed'); END")
        compose.onNodeWithText("Add note").performScrollTo().performClick()
        compose.onNodeWithTag("workout-note-input").performTextReplacement("Grip slipped")
        compose.onNodeWithText("Save").performClick()
        awaitTag("workout-note-error")

        compose.activityRule.scenario.recreate()
        awaitTag("workout-note-input")
        awaitTag("workout-note-error")
        compose.onNodeWithTag("workout-note-input").assertTextContains("Grip slipped")
        db.execSQL("DROP TRIGGER fail_note")
        compose.onNodeWithText("Save").performClick()
        awaitText("Edit note")
        assertEquals(
            "Grip slipped",
            runBlocking {
                container.repository.sessionExercises(
                    container.repository.activeSession().first()!!.id,
                ).first().first().note
            },
        )
    }

    @Test
    fun finishOpensTheSavedWorkoutSummaryAndBackReturnsToWorkouts() {
        startPushDayA()
        compose.onNodeWithTag("weight-input").performScrollTo().performTextReplacement("80")
        compose.onNodeWithTag("reps-input").performScrollTo().performTextReplacement("8")
        compose.onNodeWithTag("log-set").performScrollTo().performClick()
        awaitTag("set-row-1")

        compose.onNodeWithTag("active-menu").performScrollTo().performClick()
        compose.onNodeWithText("Finish workout").performClick()
        awaitTag("screen-WorkoutSummary")
        compose.onNodeWithTag("summary-name").assertTextEquals("Push Day A")
        val saved = runBlocking {
            ApplicationProvider.getApplicationContext<BuhatApplication>().container.repository.history().first().single()
        }
        assertEquals(1, saved.exercises.first().sets.size)

        compose.onNodeWithTag("back").performClick()
        awaitTag("screen-Workouts")
        compose.onNodeWithTag("screen-WorkoutSummary").assertDoesNotExist()
        runBlocking {
            assertNull(
                ApplicationProvider.getApplicationContext<BuhatApplication>()
                    .container.repository.activeSession().first(),
            )
        }
    }

    @Test
    fun finishDoesNotNavigateUnlessSessionIsConfirmedFinished() {
        startPushDayA()
        val container = ApplicationProvider.getApplicationContext<BuhatApplication>().container
        runBlocking {
            val id = container.repository.activeSession().first()!!.id
            val bench = container.repository.sessionExercises(id).first().first()
            container.repository.logSet(bench.id, SetType.WORKING, 80.0, 8, 2)
        }
        container.database.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER ignore_finish BEFORE UPDATE ON WorkoutSession " +
                "WHEN NEW.status = 'FINISHED' BEGIN SELECT RAISE(IGNORE); END",
        )
        compose.onNodeWithTag("active-menu").performClick()
        compose.onNodeWithText("Finish workout").performClick()
        awaitTag("finish-error")
        compose.onNodeWithTag("screen-WorkoutSummary").assertDoesNotExist()
        assertNotNull(runBlocking { container.repository.activeSession().first() })
    }

    @Test
    fun doubleTappingFinishOpensOneSummary() {
        startPushDayA()
        compose.onNodeWithTag("weight-input").performScrollTo().performTextReplacement("80")
        compose.onNodeWithTag("reps-input").performScrollTo().performTextReplacement("8")
        compose.onNodeWithTag("log-set").performScrollTo().performClick()
        awaitTag("set-row-1")
        compose.onNodeWithTag("edit-session-exercise").performScrollTo().performClick()
        awaitTag("session-sets")
        compose.onNodeWithTag("session-sets").performTextReplacement("4")
        compose.onNodeWithTag("save-session-exercise").performClick()
        awaitPrescription("Bench Press", 4, 6, 8)

        compose.onNodeWithTag("active-menu").performScrollTo().performClick()
        compose.onNodeWithText("Finish workout").performClick()
        awaitTag("finish-prompt")
        compose.onNodeWithTag("finish-this-workout-only").performTouchInput { doubleClick() }
        awaitTag("screen-WorkoutSummary")
        compose.onNodeWithTag("back").performClick()
        awaitTag("screen-Workouts")
        compose.onNodeWithTag("screen-WorkoutSummary").assertDoesNotExist()
        runBlocking {
            assertEquals(
                1,
                ApplicationProvider.getApplicationContext<BuhatApplication>()
                    .container.repository.history().first().size,
            )
        }
    }

    @Test
    fun finishingWithNoWorkingSetsOffersDiscard() {
        startPushDayA()

        compose.onNodeWithTag("active-menu").performClick()
        compose.onNodeWithText("Finish workout").performClick()

        awaitText("No working sets yet.")
        compose.onNodeWithTag("confirm-discard").performClick()

        awaitTag("active-empty")
        compose.onNodeWithText("Start a workout from Workouts.").assertExists()
    }

    @Test
    fun startingASecondWorkoutAsksToResumeOrDiscard() {
        startPushDayA()

        compose.onNodeWithTag("tab-Workouts").performClick()
        awaitTag("start-workout-Pull Day A")
        compose.onNodeWithTag("start-workout-Pull Day A").performClick()

        awaitText("Workout in progress")
        compose.onNodeWithTag("resume-workout").performClick()

        awaitTag("screen-Active")
        awaitText("Push Day A")
    }

    @Test
    fun activeTabWithoutASessionPointsAtWorkouts() {
        compose.onNodeWithTag("tab-Active").performClick()

        awaitTag("active-empty")
        compose.onNodeWithTag("active-empty").assertIsDisplayed()
        compose.onNodeWithText("Start a workout from Workouts.").assertExists()
    }

    private fun markUnilateral(name: String) = runBlocking {
        ApplicationProvider.getApplicationContext<BuhatApplication>().container.repository
            .saveExercisePreferences(seededId("exercise", name), null, null, null, true)
    }

    @Test
    fun unilateralSwitchStartsFreshSidesAndCanReturnToUnsidedHistory() {
        seedPreviousBenchSession()
        startPushDayA()
        awaitTag("target-exercise-settings")
        compose.onNodeWithTag("target-exercise-settings").performScrollTo().performClick()
        compose.onNodeWithTag("pref-unilateral").performScrollTo().performClick()
        compose.onNodeWithTag("save-exercise-prefs").performClick()
        awaitTag("segmented-Left")
        compose.onNodeWithTag("target-value").assertTextEquals("— × 6")
        compose.onNodeWithTag("weight-input").assertTextEquals("")
        compose.onNodeWithTag("segmented-Right").performScrollTo().performClick()
        compose.onNodeWithTag("target-value").assertTextEquals("— × 6")
        compose.onNodeWithTag("weight-input").assertTextEquals("")
        compose.activityRule.scenario.recreate()
        awaitTag("segmented-Right")
        compose.onNodeWithTag("segmented-Right").assertIsSelected()
        compose.onNodeWithTag("target-exercise-settings").performScrollTo().performClick()
        compose.onNodeWithTag("pref-unilateral").performScrollTo().performClick()
        compose.onNodeWithTag("save-exercise-prefs").performClick()
        awaitTagText("target-value", "82.5 kg × 6")
        compose.onNodeWithTag("segmented-Left").assertDoesNotExist()
        runBlocking {
            val repo = ApplicationProvider.getApplicationContext<BuhatApplication>().container.repository
            assertEquals(false, repo.exercise(seededId("exercise", "Bench Press"))!!.isUnilateral)
            assertEquals(listOf(80.0, 80.0, 80.0), repo.history().first().single().exercises.first().sets.map { it.weightKg })
        }
    }

    @Test
    fun manualSideAlternatesAndSixSetsCompleteBothPrescriptions() {
        markUnilateral("Bench Press")
        startPushDayA()
        awaitTag("segmented-Right")
        compose.onNodeWithTag("segmented-Right").performScrollTo().performClick()
        for (index in 1..6) {
            val side = if (index % 2 == 1) "Right" else "Left"
            compose.onNodeWithTag("segmented-$side").assertIsSelected()
            if (index > 2) {
                compose.onNodeWithTag("weight-input").assertTextEquals(if (side == "Right") "20" else "40")
                compose.onNodeWithTag("reps-input").assertTextEquals("8")
            }
            compose.onNodeWithTag("weight-input").performScrollTo().performTextReplacement(if (side == "Right") "20" else "40")
            compose.onNodeWithTag("reps-input").performScrollTo().performTextReplacement("8")
            compose.onNodeWithTag("log-set").performScrollTo().performClick()
            awaitRowText(index, if (side == "Right") "R" else "L")
            if (index < 6) compose.onNodeWithText("All prescribed sets logged.").assertDoesNotExist()
        }
        compose.onNodeWithText("All prescribed sets logged.").assertExists()
        runBlocking {
            val repo = ApplicationProvider.getApplicationContext<BuhatApplication>().container.repository
            val session = repo.activeSession().first()!!
            val bench = repo.sessionExercises(session.id).first().first()
            val sets = repo.loggedSets(bench.id).first()
            assertEquals(listOf(SetSide.RIGHT, SetSide.LEFT, SetSide.RIGHT, SetSide.LEFT, SetSide.RIGHT, SetSide.LEFT), sets.map { it.side })
            assertEquals(listOf(1, 2, 3, 4, 5, 6), sets.map { it.workingIndex })
        }
    }

    @Test
    fun sideTargetsAndPrefillUseIndependentPositions() {
        markUnilateral("Bench Press")
        runBlocking {
            val repo = ApplicationProvider.getApplicationContext<BuhatApplication>().container.repository
            val session = repo.startSession(seededId("template", "Push Day A"), null)
            val bench = repo.sessionExercises(session).first().first()
            repo.logSet(bench.id, SetType.WORKING, 40.0, 8, 2, SetSide.LEFT)
            repo.logSet(bench.id, SetType.WORKING, 20.0, 7, 1, SetSide.RIGHT)
            repo.logSet(bench.id, SetType.WORKING, 35.0, 6, 3, SetSide.LEFT)
            repo.logSet(bench.id, SetType.WORKING, 15.0, 5, 4, SetSide.RIGHT)
            repo.finishSession(session)
        }
        startPushDayA()
        awaitTagText("target-value", "42.5 kg × 6")
        compose.onNodeWithTag("weight-input").assertTextEquals("40")
        compose.onNodeWithTag("rir-2").assertIsSelected()
        compose.onNodeWithTag("segmented-Right").performScrollTo().performClick()
        compose.onNodeWithTag("target-value").assertTextEquals("20 kg × 8")
        compose.onNodeWithTag("weight-input").assertTextEquals("20")
        compose.onNodeWithTag("reps-input").assertTextEquals("7")
        compose.onNodeWithTag("rir-1").assertIsSelected()
        compose.onNodeWithTag("segmented-Left").performClick()
        compose.onNodeWithTag("log-set").performScrollTo().performClick()
        awaitRowText(1, "L")
        compose.onNodeWithTag("log-set").performScrollTo().performClick()
        awaitRowText(2, "R")
        compose.onNodeWithTag("target-value").assertTextEquals("35 kg × 7")
        compose.onNodeWithTag("weight-input").assertTextEquals("35")
        compose.onNodeWithTag("rir-3").assertIsSelected()
        compose.onNodeWithTag("segmented-Right").performScrollTo().performClick()
        compose.onNodeWithTag("target-value").assertTextEquals("15 kg × 6")
        compose.onNodeWithTag("weight-input").assertTextEquals("15")
        compose.onNodeWithTag("rir-4+").assertIsSelected()

        // Only right position 2 has a 15 kg reference. Left position 2 used 35 kg.
        compose.onNodeWithTag("use-target").performScrollTo().performClick()
        compose.onNodeWithTag("log-set").performScrollTo().performClick()
        awaitRowText(3, "15 kg × 6 ↑")
        compose.onNodeWithTag("set-row-3").performScrollTo().performClick()
        compose.onNodeWithTag("edit-side-Left").performClick()
        compose.onNodeWithTag("save-set").performClick()
        awaitRowText(3, "15 kg × 6")
    }

    @Test
    fun editingUnsidedSetPreservesSideUnlessExplicitlyChanged() {
        startPushDayA()
        compose.onNodeWithTag("weight-input").performScrollTo().performTextReplacement("40")
        compose.onNodeWithTag("reps-input").performScrollTo().performTextReplacement("8")
        compose.onNodeWithTag("log-set").performScrollTo().performClick()
        awaitTag("set-row-1")
        markUnilateral("Bench Press")
        awaitTag("segmented-Left")
        compose.onNodeWithTag("set-row-1").performScrollTo().performClick()
        compose.onNodeWithTag("edit-reps-input").performScrollTo().performTextReplacement("9")
        compose.onNodeWithTag("save-set").performClick()
        awaitRowText(1, "40 kg × 9")
        runBlocking {
            val repo = ApplicationProvider.getApplicationContext<BuhatApplication>().container.repository
            val session = repo.activeSession().first()!!
            val bench = repo.sessionExercises(session.id).first().first()
            assertNull(repo.loggedSets(bench.id).first().single().side)
        }
        compose.onNodeWithTag("set-row-1").performScrollTo().performClick()
        compose.onNodeWithTag("edit-side-Right").performScrollTo().performClick()
        compose.onNodeWithTag("save-set").performClick()
        awaitRowText(1, "R")
    }

    @Test
    fun changingSideKeepsWarmupAndFailureTypes() {
        markUnilateral("Bench Press")
        startPushDayA()
        awaitTag("segmented-Left")
        compose.onNodeWithTag("segmented-Warmup").performScrollTo().performClick()
        compose.onNodeWithTag("segmented-Right").performScrollTo().performClick()
        compose.onNodeWithTag("segmented-Warmup").assertIsSelected()
        compose.onNodeWithTag("weight-input").performScrollTo().performTextReplacement("20")
        compose.onNodeWithTag("reps-input").performScrollTo().performTextReplacement("8")
        compose.onNodeWithTag("log-set").performScrollTo().performClick()
        awaitRowText(1, "R")
        compose.onNodeWithTag("segmented-Warmup").assertIsSelected()
        compose.onNodeWithTag("segmented-Left").assertIsSelected()
        compose.onNodeWithTag("segmented-Failure").performScrollTo().performClick()
        compose.onNodeWithTag("segmented-Right").performScrollTo().performClick()
        compose.onNodeWithTag("segmented-Failure").assertIsSelected()
    }

    private fun awaitTagText(tag: String, text: String) {
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasTestTag(tag) and hasText(text)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun awaitRowText(index: Int, text: String) {
        awaitTagText("set-row-$index", text)
    }

    @Test
    fun unilateralLoggingAlternatesSidesAndKeepsEachSet() {
        markUnilateral("Bench Press")
        startPushDayA()
        awaitTag("segmented-Left")
        compose.onNodeWithTag("segmented-Left").assertIsSelected()

        compose.onNodeWithTag("weight-input").performScrollTo().performTextReplacement("40")
        compose.onNodeWithTag("reps-input").performScrollTo().performTextReplacement("8")
        compose.onNodeWithTag("log-set").performScrollTo().performClick()
        awaitRowText(1, "L")
        compose.onNodeWithTag("segmented-Right").assertIsSelected()

        compose.onNodeWithTag("weight-input").performScrollTo().performTextReplacement("20")
        compose.onNodeWithTag("reps-input").performScrollTo().performTextReplacement("8")
        compose.onNodeWithTag("log-set").performScrollTo().performClick()
        awaitRowText(2, "R")

        compose.onNodeWithTag("set-row-1").assert(hasText("L"))
        compose.onNodeWithTag("set-row-2").assert(hasText("R"))
        runBlocking {
            val repo = ApplicationProvider.getApplicationContext<BuhatApplication>().container.repository
            val session = repo.activeSession().first()!!
            val bench = repo.sessionExercises(session.id).first()
                .single { it.exerciseNameSnapshot == "Bench Press" }
            val sets = repo.loggedSets(bench.id).first()
            assertEquals(listOf(SetSide.LEFT, SetSide.RIGHT), sets.map { it.side })
            assertEquals(listOf(1, 2), sets.map { it.workingIndex })
        }
    }

    @Test
    fun sideSelectionSurvivesRecreation() {
        markUnilateral("Bench Press")
        startPushDayA()
        awaitTag("segmented-Right")
        compose.onNodeWithTag("segmented-Right").performClick()
        compose.onNodeWithTag("segmented-Right").assertIsSelected()

        compose.activityRule.scenario.recreate()
        awaitTag("segmented-Right")
        compose.onNodeWithTag("segmented-Right").assertIsSelected()
        compose.onNodeWithTag("segmented-Left").assertIsNotSelected()
    }

    @Test
    fun editingASetCanCorrectItsSide() {
        markUnilateral("Bench Press")
        startPushDayA()
        compose.onNodeWithTag("weight-input").performScrollTo().performTextReplacement("40")
        compose.onNodeWithTag("reps-input").performScrollTo().performTextReplacement("8")
        compose.onNodeWithTag("log-set").performScrollTo().performClick()
        awaitRowText(1, "L")

        compose.onNodeWithTag("set-row-1").performClick()
        awaitTag("edit-side-Right")
        compose.onNodeWithTag("edit-side-Right").performClick()
        compose.onNodeWithTag("save-set").performClick()

        awaitRowText(1, "R")
        runBlocking {
            val repo = ApplicationProvider.getApplicationContext<BuhatApplication>().container.repository
            val session = repo.activeSession().first()!!
            val bench = repo.sessionExercises(session.id).first()
                .single { it.exerciseNameSnapshot == "Bench Press" }
            assertEquals(SetSide.RIGHT, repo.loggedSets(bench.id).first().single().side)
        }
    }

    /** Captured fixture: 40 kg x 10 warmup, then 80 kg for 8, 8, 7 working reps, from a Push Day A session. */
    private fun seedPreviousBenchSessionWithWarmup() = runBlocking {
        val repo = ApplicationProvider.getApplicationContext<BuhatApplication>().container.repository
        val session = repo.startSession(seededId("template", "Push Day A"), null)
        val bench = repo.sessionExercises(session).first().first()
        repo.logSet(bench.id, SetType.WARMUP, weightKg = 40.0, reps = 10, rir = 4)
        repo.logSet(bench.id, SetType.WORKING, weightKg = 80.0, reps = 8, rir = 2)
        repo.logSet(bench.id, SetType.WORKING, weightKg = 80.0, reps = 8, rir = 1)
        repo.logSet(bench.id, SetType.WORKING, weightKg = 80.0, reps = 7, rir = 0)
        repo.finishSession(session)
    }

    private fun lastSessionDate(at: Long): String =
        java.text.SimpleDateFormat("MMM d, yyyy", java.util.Locale.getDefault()).format(java.util.Date(at))

    @Test
    fun pendingWarmupsEditLogAndSkipWithoutChangingTheReferenceOrWorkingForm() {
        val repo = ApplicationProvider.getApplicationContext<BuhatApplication>().container.repository
        runBlocking {
            val session = repo.startSession(seededId("template", "Push Day A"), null)
            val bench = repo.sessionExercises(session).first().first()
            repo.logSet(bench.id, SetType.WARMUP, 20.0, 10, 4)
            repo.logSet(bench.id, SetType.WARMUP, 40.0, 5, 3)
            repo.logSet(bench.id, SetType.WORKING, 80.0, 8, 2)
            repo.finishSession(session)
        }
        startPushDayA()
        awaitTagText("target-value", "82.5 kg × 6")
        awaitTag("pending-2")
        compose.onNodeWithTag("pending-1").assertTextContains("20 kg × 10", substring = true)
        compose.onNodeWithText("0 logged").assertExists()
        compose.onNodeWithTag("skip-rest").assertDoesNotExist()
        compose.onNodeWithTag("weight-input").performTextReplacement("81")
        compose.onNodeWithTag("pending-edit-1").performScrollTo().performClick()
        compose.onNodeWithTag("edit-weight-input").performTextReplacement("22.5")
        compose.onNodeWithTag("save-set").performClick()
        awaitText("Warm-up 1 · 22.5 kg × 10 · RIR 4+")
        compose.onNodeWithTag("pending-log-1").performScrollTo().performClick()
        awaitRowText(1, "22.5 kg × 10")
        awaitTag("skip-rest")
        awaitText("Warm-up 1 · 40 kg × 5 · RIR 3")
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasTestTag("pending-skip-1") and isEnabled()).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("pending-skip-1").performScrollTo().performClick()
        awaitText("No pending warm-ups.")
        compose.onNodeWithTag("weight-input").assertTextEquals("81")
        compose.activityRule.scenario.recreate()
        awaitText("No pending warm-ups.")
        awaitRowText(1, "22.5 kg × 10")
        compose.onNodeWithTag("set-row-2").assertDoesNotExist()
        compose.onNodeWithTag("last-session-set-1").assert(hasText("20 kg × 10", substring = true))
        compose.onNodeWithTag("target-value").assertTextEquals("82.5 kg × 6")
    }

    @Test
    fun warmupCalculatorRequiresPositiveWeightAndAppliesOnlyEditedPreview() {
        startPushDayA()
        awaitTag("calculate-warmups")
        compose.onNodeWithTag("calculate-warmups").performScrollTo().performClick()
        compose.onNodeWithTag("warmup-working").assertTextContains("")
        compose.onNodeWithTag("warmup-step").assertTextContains("2.5")
        compose.onNodeWithTag("apply-warmups").assertIsNotEnabled()
        compose.onNodeWithTag("warmup-working").performTextReplacement("100")
        compose.onNodeWithTag("warmup-step").performTextReplacement("0")
        compose.onNodeWithTag("apply-warmups").assertIsNotEnabled()
        compose.onNodeWithTag("warmup-step").performTextReplacement("100")
        compose.onNodeWithText("Lower the step or log a warm-up manually.").assertExists()
        compose.onNodeWithTag("warmup-step").performTextReplacement("2.5")
        compose.onNodeWithTag("preview-1").assertTextContains("40 kg × 8", substring = true)
        compose.onNodeWithTag("preview-2").assertTextContains("60 kg × 5", substring = true)
        compose.onNodeWithTag("preview-3").assertTextContains("80 kg × 3", substring = true)
        compose.onNodeWithTag("preview-edit-2").performScrollTo().performClick()
        compose.onNodeWithTag("edit-reps-input").performTextReplacement("6")
        compose.onNodeWithTag("edit-rir-1").performScrollTo().performClick()
        compose.onNodeWithTag("save-set").performClick()
        compose.onNodeWithTag("apply-warmups").performClick()
        awaitText("Warm-up 2 · 60 kg × 6 · RIR 1")
        compose.onNodeWithTag("pending-3").assertTextContains("80 kg × 3 · RIR 2", substring = true)
        compose.onNodeWithTag("weight-input").assertTextEquals("")
        compose.onNodeWithText("0 logged").assertExists()
        compose.onNodeWithTag("skip-rest").assertDoesNotExist()
        compose.onNodeWithTag("calculate-warmups").performScrollTo().performClick()
        compose.onNodeWithTag("warmup-working").performTextReplacement("50")
        compose.onNodeWithTag("cancel-warmups").performClick()
        compose.onNodeWithTag("pending-2").assertTextContains("60 kg × 6 · RIR 1", substring = true)
    }

    @Test
    fun warmupEditorRejectsNonFinitePasteBeforeStepping() {
        seedPreviousBenchSessionWithWarmup()
        startPushDayA()
        awaitTag("pending-edit-1")
        compose.onNodeWithTag("pending-edit-1").performScrollTo().performClick()
        compose.onNodeWithTag("edit-weight-input").performTextReplacement("NaN")
        compose.onNodeWithTag("save-set").performClick()
        compose.onNodeWithTag("edit-weight-input-plus").performScrollTo().performClick()
        compose.onNodeWithTag("edit-weight-input").assertTextEquals("2.5")
        compose.onNodeWithTag("save-set").performClick()
        awaitText("Warm-up 1 · 2.5 kg × 10 · RIR 4+")
        compose.onNodeWithText("0 logged").assertExists()
    }

    @Test
    fun correctedSetUpdatesUntouchedPrefillAndPreservesAnEditedDraft() {
        startPushDayA()
        compose.onNodeWithTag("weight-input").performTextReplacement("80")
        compose.onNodeWithTag("reps-input").performTextReplacement("8")
        compose.onNodeWithTag("log-set").performScrollTo().performClick()
        awaitRowText(1, "80 kg × 8")
        fun correct(weight: String) {
            compose.onNodeWithTag("set-row-1").performScrollTo().performClick()
            compose.onNodeWithTag("edit-weight-input").performTextReplacement(weight)
            compose.onNodeWithTag("save-set").performClick()
            awaitRowText(1, "$weight kg × 8")
        }
        correct("60")
        compose.onNodeWithTag("weight-input").assertTextEquals("60")
        compose.onNodeWithTag("weight-input").performTextReplacement("65")
        correct("55")
        compose.onNodeWithTag("weight-input").assertTextEquals("65")
    }

    @Test
    fun firstVisitPendingLogPreservesTheWorkingDraft() {
        startPushDayA()
        awaitTag("calculate-warmups")
        compose.onNodeWithTag("weight-input").performTextReplacement("75")
        compose.onNodeWithTag("reps-input").performTextReplacement("7")
        compose.onNodeWithTag("rir-1").performScrollTo().performClick()
        compose.onNodeWithTag("calculate-warmups").performScrollTo().performClick()
        compose.onNodeWithTag("warmup-working").performTextReplacement("100")
        compose.onNodeWithTag("apply-warmups").performClick()
        awaitTag("pending-log-1")
        compose.onNodeWithTag("pending-log-1").performScrollTo().performClick()
        awaitRowText(1, "40 kg × 8")
        compose.onNodeWithTag("weight-input").assertTextEquals("75")
        compose.onNodeWithTag("reps-input").assertTextEquals("7")
        compose.onNodeWithTag("rir-1").assertIsSelected()
    }

    @Test
    fun warmupCalculatorUsesFirstTargetAndExerciseUnitOnTheSelectedSide() {
        val repo = ApplicationProvider.getApplicationContext<BuhatApplication>().container.repository
        runBlocking {
            repo.saveExercisePreferences(seededId("exercise", "Bench Press"), "LB", null, null, true)
            val session = repo.startSession(seededId("template", "Push Day A"), null)
            val bench = repo.sessionExercises(session).first().first()
            repo.logSet(bench.id, SetType.WARMUP, lbToKg(25.0), 10, 4, SetSide.LEFT)
            repo.logSet(bench.id, SetType.WORKING, 0.0, 6, 2, SetSide.LEFT)
            repo.logSet(bench.id, SetType.WORKING, lbToKg(130.0), 8, 2, SetSide.RIGHT)
            repo.logSet(bench.id, SetType.WORKING, lbToKg(120.0), 7, 2, SetSide.RIGHT)
            repo.finishSession(session)
        }
        startPushDayA()
        awaitTagText("target-value", "0 lb × 7")
        compose.onNodeWithTag("calculate-warmups").performScrollTo().performClick()
        compose.onNodeWithTag("warmup-working").assertTextContains("")
        compose.onNodeWithTag("cancel-warmups").performClick()
        compose.onNodeWithTag("segmented-Right").performScrollTo().performClick()
        compose.onNodeWithTag("log-set").performScrollTo().performClick()
        awaitRowText(1, "130 lb × 8")
        compose.onNodeWithTag("segmented-Right").performScrollTo().performClick()
        awaitTagText("target-value", "120 lb × 8")
        compose.onNodeWithTag("calculate-warmups").performScrollTo().performClick()
        compose.onNodeWithTag("warmup-working").assertTextContains("135")
        compose.onNodeWithTag("warmup-step").assertTextContains("5")
        compose.onNodeWithTag("preview-1").assertTextContains("55 lb × 8", substring = true)
        compose.onNodeWithTag("preview-2").assertTextContains("80 lb × 5", substring = true)
        compose.onNodeWithTag("preview-3").assertTextContains("110 lb × 3", substring = true)
        compose.onNodeWithTag("warmup-step").performTextReplacement("10")
        compose.onNodeWithTag("preview-edit-3").performScrollTo().performClick()
        compose.onNodeWithTag("edit-weight-input").performTextReplacement("135")
        compose.onNodeWithTag("save-set").performClick()
        compose.onNodeWithText("Enter a positive weight below the working weight.").assertExists()
        compose.onNodeWithTag("edit-weight-input").performTextReplacement("105")
        compose.onNodeWithTag("save-set").performClick()
        compose.onNodeWithTag("apply-warmups").performClick()
        awaitTag("pending-4")
        compose.onNodeWithTag("pending-1").assertTextContains("Left · 25 lb × 10", substring = true)
        compose.onNodeWithTag("pending-2").assertTextContains("Right · 50 lb × 8", substring = true)
        compose.onNodeWithTag("pending-4").assertTextContains("Right · 105 lb × 3", substring = true)
        compose.onNodeWithTag("target-value").assertTextEquals("120 lb × 8")
        compose.onNodeWithTag("set-row-2").assertDoesNotExist()
    }

    @Test
    fun warmupPreviewCannotReplaceAQueueChangedWhileOpen() {
        seedPreviousBenchSessionWithWarmup()
        startPushDayA()
        awaitTag("pending-1")
        compose.onNodeWithTag("calculate-warmups").performScrollTo().performClick()
        compose.onNodeWithTag("warmup-working").assertTextContains("82.5")
        compose.onNodeWithTag("warmup-replacing").assertTextContains("40 kg × 10", substring = true)
        runBlocking {
            val repo = ApplicationProvider.getApplicationContext<BuhatApplication>().container.repository
            val bench = repo.sessionExercises(repo.activeSession().first()!!.id).first().first()
            repo.skipPendingWarmup(repo.pendingWarmups(bench.id).first().single())
        }
        compose.onNodeWithTag("apply-warmups").performClick()
        awaitText("Workout changed. Reopen the calculator.")
        compose.onNodeWithTag("cancel-warmups").performClick()
        awaitText("No pending warm-ups.")
        compose.onNodeWithText("0 logged").assertExists()
    }

    @Test
    fun lastSessionCardListsWarmupsAndWorkingSetsFromTheTargetSession() {
        val finishedAt = runBlocking {
            val repo = ApplicationProvider.getApplicationContext<BuhatApplication>().container.repository
            seedPreviousBenchSessionWithWarmup()
            repo.history().first().single().finishedAt
        }
        startPushDayA()
        awaitTag("last-session-card")

        // Target source is the 8-rep first working set: top of range, 80 + 2.5 kg, restart at 6.
        awaitTagText("target-value", "82.5 kg × 6")
        compose.onNodeWithTag("last-session-meta", useUnmergedTree = true)
            .assertTextEquals("${lastSessionDate(finishedAt)} · Push Day A")
        val rows = listOf("40 kg × 10", "80 kg × 8", "80 kg × 8", "80 kg × 7")
        rows.forEachIndexed { index, text ->
            compose.onNodeWithTag("last-session-set-${index + 1}").performScrollTo()
                .assert(hasText(text, substring = true))
        }
        compose.onNodeWithTag("last-session-set-1").assert(hasText("RIR 4+", substring = true))
        compose.onNodeWithTag("last-session-set-2").assert(hasText("RIR 2", substring = true))
        compose.onNodeWithTag("last-session-set-3").assert(hasText("RIR 1", substring = true))
        compose.onNodeWithTag("last-session-set-4").assert(hasText("RIR 0", substring = true))
        compose.onNodeWithTag("last-session-set-1").assert(hasText("Warmup", substring = true))
        compose.onNodeWithTag("last-session-set-2").assert(hasText("Working", substring = true))
    }

    @Test
    fun exerciseWithoutSetsInTheSourceSessionShowsNoLastSessionCard() {
        runBlocking {
            val repo = ApplicationProvider.getApplicationContext<BuhatApplication>().container.repository
            val session = repo.startSession(seededId("template", "Push Day A"), null)
            val bench = repo.sessionExercises(session).first().first()
            repo.logSet(bench.id, SetType.WORKING, weightKg = 80.0, reps = 8, rir = 2)
            repo.finishSession(session)
        }
        startPushDayA()
        awaitTag("last-session-card")
        compose.onNodeWithTag("exercise-chip-Incline Dumbbell Press").performScrollTo().performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasTestTag("last-session-card")).fetchSemanticsNodes().isEmpty()
        }

        // Incline has a row in the finished session but no sets, so it has no reference to show.
        compose.onNodeWithTag("last-session-card").assertDoesNotExist()
        compose.onNodeWithText("First time. Set your working weight.").assertExists()
    }

    @Test
    fun choosingGymControlsReferencePrefillAndTargetAfterRecreation() {
        val container = ApplicationProvider.getApplicationContext<BuhatApplication>().container
        val repo = container.repository
        runBlocking {
            val template = repo.saveTemplate(null, "Bench", listOf(
                TemplateExerciseDraft(seededId("exercise", "Bench Press"), "Bench Press", 3, 6, 10),
            ))
            val dao = container.database.dao()
            dao.insertGyms(listOf(Gym("a", "North"), Gym("b", "South")))
            for ((gym, weight) in listOf("a" to 80.0, "b" to 100.0)) {
                val id = repo.startSession(template, gym)
                repo.logSet(repo.sessionExercises(id).first().first().id, SetType.WORKING, weight, 10, 2)
                repo.finishSession(id)
            }
        }
        compose.onNodeWithTag("tab-Workouts").performClick()
        awaitTag("start-workout-Bench")
        compose.onNodeWithTag("start-workout-Bench").performScrollTo().performClick()
        awaitTag("gym-choice-a")
        assertNull(runBlocking { repo.activeSession().first() })
        compose.onNodeWithTag("gym-choice-a").performClick()
        awaitTagText("target-value", "82.5 kg × 6")
        compose.activityRule.scenario.recreate()
        awaitTagText("active-gym", "North")
        awaitTagText("last-session-set-1", "80 kg × 10")
        awaitTagText("weight-input", "80")
        awaitTagText("reps-input", "10")
        awaitTagText("target-value", "82.5 kg × 6")
        compose.onNodeWithTag("use-target").performScrollTo().performClick()
        awaitTagText("weight-input", "82.5")
        awaitTagText("reps-input", "6")
        compose.onNodeWithTag("log-set").performScrollTo().performClick()
        awaitRowText(1, "82.5 kg ↑ × 6")
    }

    @Test
    fun cancelLeavesNoWorkoutAndNewGymStartsBlank() {
        seedPreviousBenchSession()
        val repo = ApplicationProvider.getApplicationContext<BuhatApplication>().container.repository
        val unused = runBlocking { repo.createGym("South") }
        compose.onNodeWithTag("tab-Workouts").performClick()
        awaitTag("start-workout-Push Day A")
        compose.onNodeWithTag("start-workout-Push Day A").performClick()
        awaitTag("gym-cancel")
        val unassigned = compose.onNodeWithTag("gym-choice-unassigned").getUnclippedBoundsInRoot().top
        assertTrue(unassigned < compose.onNodeWithTag("gym-choice-$unused").getUnclippedBoundsInRoot().top)
        compose.onNodeWithTag("gym-cancel").performClick()
        assertNull(runBlocking { repo.activeSession().first() })
        compose.onNodeWithTag("start-workout-Push Day A").performClick()
        awaitTag("gym-add")
        compose.onNodeWithTag("gym-add").performClick()
        compose.onNodeWithTag("gym-name").performTextReplacement(" Unassigned ")
        compose.onNodeWithTag("gym-save").performClick()
        awaitTag("gym-error")
        compose.onNodeWithTag("gym-name").performTextReplacement(" North ")
        val save = compose.onNodeWithTag("gym-save").fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
        compose.onNodeWithTag("gym-save").performClick()
        awaitText("North")
        // A delayed Save from the dismissed name field must not start Unassigned.
        compose.runOnIdle { save() }
        compose.onNodeWithText("North").performClick()
        awaitTagText("active-gym", "North")
        awaitText("First time. Set your working weight.")
        compose.onNodeWithTag("weight-input").assertTextEquals("")
        compose.onNodeWithTag("last-session-card").assertDoesNotExist()
    }

    @Test
    fun lastSessionCardFollowsThePreviousSetSourceSetting() {
        runBlocking {
            val repo = ApplicationProvider.getApplicationContext<BuhatApplication>().container.repository
            val otherTemplate = repo.saveTemplate(
                id = null,
                name = "Other day",
                exercises = listOf(
                    TemplateExerciseDraft(seededId("exercise", "Bench Press"), workingSets = 1, repMin = 6, repMax = 8, targetRir = 2),
                ),
            )
            val sameTemplateSession = repo.startSession(seededId("template", "Push Day A"), null)
            val sameBench = repo.sessionExercises(sameTemplateSession).first().first()
            repo.logSet(sameBench.id, SetType.WORKING, weightKg = 70.0, reps = 10, rir = 2)
            repo.finishSession(sameTemplateSession)
            val otherSession = repo.startSession(otherTemplate, null)
            val otherBench = repo.sessionExercises(otherSession).first().first()
            repo.logSet(otherBench.id, SetType.WORKING, weightKg = 60.0, reps = 10, rir = 2)
            repo.finishSession(otherSession)
            repo.settingsStore.update { it.copy(previousSetSource = PreviousSetSource.SAME_TEMPLATE) }
        }
        startPushDayA()
        awaitTagText("target-value", "72.5 kg × 6")
        awaitTagText("last-session-set-1", "70 kg × 10")

        runBlocking {
            ApplicationProvider.getApplicationContext<BuhatApplication>().container.settingsStore
                .update { it.copy(previousSetSource = PreviousSetSource.ANY_WORKOUT) }
        }
        awaitTagText("target-value", "62.5 kg × 6")
        awaitTagText("last-session-set-1", "60 kg × 10")
        // The card stays a single session: only the newer workout's set remains.
        compose.onNodeWithTag("last-session-set-2").assertDoesNotExist()
    }

    @Test
    fun lastSessionCardUsesTheExerciseEffectiveUnit() {
        runBlocking {
            val repo = ApplicationProvider.getApplicationContext<BuhatApplication>().container.repository
            repo.saveExercisePreferences(seededId("exercise", "Bench Press"), "LB", null, null, false)
            val session = repo.startSession(seededId("template", "Push Day A"), null)
            val bench = repo.sessionExercises(session).first().first()
            repo.logSet(bench.id, SetType.WORKING, weightKg = lbToKg(135.0), reps = 10, rir = 2)
            repo.finishSession(session)
        }
        startPushDayA()
        awaitTag("last-session-card")

        compose.onNodeWithTag("last-session-set-1").assert(hasText("135 lb × 10", substring = true))
    }

    @Test
    fun lastSessionCardLabelsBothSidesWithWorkingPositions() {
        markUnilateral("Bench Press")
        runBlocking {
            val repo = ApplicationProvider.getApplicationContext<BuhatApplication>().container.repository
            val session = repo.startSession(seededId("template", "Push Day A"), null)
            val bench = repo.sessionExercises(session).first().first()
            repo.logSet(bench.id, SetType.WARMUP, weightKg = 20.0, reps = 10, rir = null, side = SetSide.LEFT)
            repo.logSet(bench.id, SetType.WORKING, weightKg = 40.0, reps = 8, rir = 2, side = SetSide.LEFT)
            repo.logSet(bench.id, SetType.WORKING, weightKg = 20.0, reps = 8, rir = 2, side = SetSide.RIGHT)
            repo.logSet(bench.id, SetType.FAILURE, weightKg = 35.0, reps = 6, rir = 0, side = SetSide.LEFT)
            repo.finishSession(session)
        }
        startPushDayA()
        awaitTag("last-session-card")

        // Warmups have no working position; each side numbers its own working and failure sets.
        compose.onNodeWithTag("last-session-set-1").assert(hasText("L", substring = false))
        compose.onNodeWithTag("last-session-set-2").assert(hasText("L1", substring = false))
        compose.onNodeWithTag("last-session-set-3").assert(hasText("R1", substring = false))
        compose.onNodeWithTag("last-session-set-4").assert(hasText("L2", substring = false))
        compose.onNodeWithTag("last-session-set-2").assert(hasText("40 kg × 8", substring = true))
        compose.onNodeWithTag("last-session-set-3").assert(hasText("20 kg × 8", substring = true))
    }

    @Test
    fun lastSessionCardCollapsesExpandsAndSurvivesRecreation() {
        seedPreviousBenchSessionWithWarmup()
        startPushDayA()
        awaitTag("last-session-toggle")
        compose.onNodeWithTag("last-session-toggle").assertHeightIsAtLeast(48.dp)
            .assertContentDescriptionEquals("Collapse last session")
        compose.onNodeWithTag("last-session-set-1").assertExists()

        compose.onNodeWithTag("last-session-toggle").performClick()
        compose.onNodeWithTag("last-session-set-1").assertDoesNotExist()
        compose.onNodeWithTag("last-session-toggle").assertContentDescriptionEquals("Expand last session")
        compose.activityRule.scenario.recreate()
        awaitTag("last-session-toggle")
        compose.onNodeWithTag("last-session-toggle").assertContentDescriptionEquals("Expand last session")
        compose.onNodeWithTag("last-session-set-1").assertDoesNotExist()

        compose.onNodeWithTag("last-session-toggle").performClick()
        compose.onNodeWithTag("last-session-set-1").assertExists()
    }

    @Test
    fun switchingExercisesShowsThatExercisesReferenceExpanded() {
        runBlocking {
            val repo = ApplicationProvider.getApplicationContext<BuhatApplication>().container.repository
            val session = repo.startSession(seededId("template", "Push Day A"), null)
            val rows = repo.sessionExercises(session).first()
            repo.logSet(rows[0].id, SetType.WORKING, weightKg = 80.0, reps = 8, rir = 2)
            repo.logSet(rows[2].id, SetType.WORKING, weightKg = 20.0, reps = 12, rir = 2)
            repo.finishSession(session)
        }
        startPushDayA()
        awaitTag("last-session-toggle")
        compose.onNodeWithTag("last-session-toggle").performClick()
        compose.onNodeWithTag("last-session-set-1").assertDoesNotExist()

        compose.onNodeWithTag("exercise-chip-Cable Fly").performScrollTo().performClick()
        awaitTagText("last-session-set-1", "20 kg × 12")
        compose.onNodeWithTag("last-session-toggle").assertContentDescriptionEquals("Collapse last session")
    }

    @Test
    fun lastSessionRowsAreReadOnly() {
        seedPreviousBenchSession()
        startPushDayA()
        awaitTag("last-session-card")
        compose.onNodeWithTag("weight-input").assertTextEquals("80")
        compose.onNodeWithTag("reps-input").assertTextEquals("10")

        val row = compose.onNodeWithTag("last-session-set-1").fetchSemanticsNode()
        assertNull(row.config.getOrNull(SemanticsActions.OnClick))
        compose.onNodeWithTag("last-session-set-1").performScrollTo().performTouchInput { click() }
        compose.onNodeWithTag("weight-input").assertTextEquals("80")
        compose.onNodeWithTag("reps-input").assertTextEquals("10")
    }

    @Test
    fun perSidePrescriptionCopy() {
        markUnilateral("Seated Cable Row")
        startPushDayA()

        compose.onNodeWithTag("active-menu").performClick()
        compose.onNodeWithTag("add-session-exercise").performClick()
        awaitTag("session-picker-search")
        compose.onNodeWithTag("session-picker-search").performTextReplacement("cable row")
        compose.onNodeWithTag("session-picker-Seated Cable Row").performClick()
        awaitTag("session-sets")
        compose.onNodeWithText("Sets/side").assertExists()
        compose.onNodeWithText("Sets").assertDoesNotExist()
        compose.onNodeWithText("Cancel").performClick()

        compose.onNodeWithTag("active-menu").performClick()
        compose.onNodeWithTag("add-session-exercise").performClick()
        awaitTag("session-picker-search")
        compose.onNodeWithTag("session-picker-search").performTextReplacement("leg extension")
        compose.onNodeWithTag("session-picker-Leg Extension").performClick()
        awaitTag("session-sets")
        compose.onNodeWithText("Sets").assertExists()
        compose.onNodeWithText("Sets/side").assertDoesNotExist()
    }
}

package com.buhat.tracker.ui

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.semantics.SemanticsActions
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.buhat.tracker.BuhatApplication
import com.buhat.tracker.MainActivity
import com.buhat.tracker.data.seededId
import com.buhat.tracker.domain.TemplateExerciseDraft
import com.buhat.tracker.ui.screens.ProfileEditorScreen
import com.buhat.tracker.ui.theme.BuhatTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runner.RunWith
import org.junit.runners.model.Statement
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class ScreenTest {

    // Reset the container before the activity launches, so the UI never reads a closed database.
    @get:Rule(order = 0)
    val reset = TestRule { base: Statement, _: Description ->
        object : Statement() {
            override fun evaluate() {
                ApplicationProvider.getApplicationContext<BuhatApplication>().resetForTest()
                base.evaluate()
            }
        }
    }

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    private fun openWorkouts() {
        compose.onNodeWithTag("tab-Workouts").performClick()
        awaitTag("template-card-Push Day A")
    }

    private fun type(tag: String, text: String) {
        compose.onNodeWithTag(tag).performTextReplacement(text)
    }

    private fun addExercise(query: String, name: String) {
        compose.onNodeWithTag("add-exercise").performClick()
        type("picker-search", query)
        compose.onNodeWithTag("picker-$name").performClick()
    }

    private fun awaitText(tag: String, text: String) {
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasTestTag(tag) and hasText(text), useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun awaitTag(tag: String) {
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasTestTag(tag), useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
    }

    // Dropdown items live in a popup that is composed a frame or more after the menu button click,
    // so the item has to be awaited before it can be clicked or asserted on.
    private fun awaitMenuItem(text: String) {
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun clickMenuItem(text: String) {
        awaitMenuItem(text)
        compose.onNodeWithText(text).performClick()
    }

    private fun clickMenuTag(tag: String) {
        awaitTag(tag)
        compose.onNodeWithTag(tag).performClick()
    }

    @Test
    fun bottomTabLabelsFitAtLargeFontScale() {
        var measurer: TextMeasurer? = null
        var tabStyle: TextStyle? = null
        compose.runOnUiThread {
            compose.activity.setContent {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1.3f)) {
                    BuhatTheme {
                        measurer = rememberTextMeasurer()
                        tabStyle = MaterialTheme.typography.titleSmall
                        Box(Modifier.requiredWidth(384.dp)) {
                            BuhatBottomBar(selected = BuhatTab.Home, onSelect = {})
                        }
                    }
                }
            }
        }
        compose.waitForIdle()
        for (tab in listOf("Home", "Workouts", "Active", "Progress")) {
            val tabWidth = compose.onNodeWithTag("tab-$tab").fetchSemanticsNode().size.width
            val labelWidth = measurer!!.measure(AnnotatedString(tab), style = tabStyle!!).size.width
            assertTrue(
                "$tab needs ${labelWidth}px but its tab is ${tabWidth}px; the label is clipped or wrapped",
                labelWidth <= tabWidth,
            )
        }
    }

    @Test
    fun workoutsFiltersAndCreatesTemplate() {
        runBlocking {
            ApplicationProvider.getApplicationContext<BuhatApplication>().container.repository
                .saveExercisePreferences(seededId("exercise", "Bench Press"), null, null, null, true)
        }
        openWorkouts()
        compose.onNodeWithText("6 templates").assertExists()

        compose.onNodeWithTag("segmented-My templates").performClick()
        compose.onNodeWithText("No custom templates").assertExists()

        compose.onNodeWithTag("new-template").performClick()
        compose.onNodeWithTag("screen-TemplateEditor").assertIsDisplayed()
        type("template-name", "Leg Day C")
        addExercise("Bench", "Bench Press")
        compose.onNodeWithText("Sets/side", useUnmergedTree = true).assertExists()
        type("sets-Bench Press", "4")
        type("repmin-Bench Press", "8")
        type("repmax-Bench Press", "12")
        compose.onNodeWithTag("save-template").performClick()

        compose.onNodeWithTag("screen-Workouts").assertIsDisplayed()
        compose.onNodeWithText("1 template").assertExists()
        compose.onNodeWithTag("template-card-Leg Day C").assertExists()
        compose.onNodeWithText("Bench Press").assertExists()
    }

    @Test
    fun templateDraftSurvivesActivityRecreation() {
        openWorkouts()
        compose.onNodeWithTag("new-template").performClick()
        type("template-name", "Rotate Probe")
        addExercise("Bench", "Bench Press")
        addExercise("Cable Fly", "Cable Fly")

        compose.activityRule.scenario.recreate()
        compose.waitForIdle()

        compose.onNodeWithTag("screen-TemplateEditor").assertIsDisplayed()
        compose.onNodeWithTag("template-name").assertTextContains("Rotate Probe")
        compose.onNodeWithTag("draft-Bench Press").assertExists()
        compose.onNodeWithTag("draft-Cable Fly").assertExists()
    }

    @Test
    fun archivedUnilateralTemplateRowKeepsPerSidePrescription() {
        runBlocking {
            val repo = ApplicationProvider.getApplicationContext<BuhatApplication>().container.repository
            val exercise = repo.saveExercise(null, "Single leg", "Legs", "Machine")
            repo.saveExercisePreferences(exercise, null, null, null, true)
            repo.saveTemplate(null, "Archived sides", listOf(
                TemplateExerciseDraft(exercise, workingSets = 3, repMin = 6, repMax = 10),
            ))
            repo.archiveExercise(exercise)
        }
        openWorkouts()
        compose.onNodeWithTag("segmented-My templates").performClick()
        awaitTag("template-card-Archived sides")
        compose.onNodeWithTag("template-menu-Archived sides").performClick()
        clickMenuItem("Edit template")
        awaitTag("draft-Single leg")
        compose.onNodeWithTag("sets-Single leg").assertTextContains("Sets/side")
        compose.onNodeWithTag("remove-Single leg").performClick()
        compose.onNodeWithTag("add-exercise").performClick()
        awaitTag("picker-Bench Press")
        compose.onNodeWithTag("picker-Single leg").assertDoesNotExist()
    }

    @Test
    fun existingTemplateEditsSurviveActivityRecreation() {
        openWorkouts()
        compose.onNodeWithTag("segmented-My templates").performClick()
        compose.onNodeWithTag("new-template").performClick()
        type("template-name", "Edit Probe")
        addExercise("Bench", "Bench Press")
        compose.onNodeWithTag("save-template").performClick()
        awaitTag("template-card-Edit Probe")

        compose.onNodeWithTag("template-menu-Edit Probe").performClick()
        clickMenuItem("Edit template")
        awaitTag("draft-Bench Press")
        addExercise("Cable Fly", "Cable Fly")

        compose.activityRule.scenario.recreate()
        compose.waitForIdle()

        compose.onNodeWithTag("screen-TemplateEditor").assertIsDisplayed()
        compose.onNodeWithTag("template-name").assertTextContains("Edit Probe")
        compose.onNodeWithTag("draft-Bench Press").assertExists()
        compose.onNodeWithTag("draft-Cable Fly").assertExists()
    }

    @Test
    fun templateValidationBlocksBadInput() {
        openWorkouts()
        compose.onNodeWithTag("new-template").performClick()

        compose.onNodeWithTag("save-template").performClick()
        compose.onNodeWithTag("error-message").assertTextEquals("Name is required.")

        type("template-name", "Bad template")
        compose.onNodeWithTag("save-template").performClick()
        compose.onNodeWithTag("error-message").assertTextEquals("Add at least one exercise.")

        addExercise("Bench", "Bench Press")
        type("repmin-Bench Press", "12")
        type("repmax-Bench Press", "8")
        compose.onNodeWithTag("save-template").performClick()
        compose.onNodeWithTag("error-message")
            .assertTextEquals("Minimum reps cannot exceed maximum reps.")
    }

    @Test
    fun exercisePickerRowsMeetThe48dpTouchTarget() {
        openWorkouts()
        compose.onNodeWithTag("new-template").performClick()
        compose.onNodeWithTag("add-exercise").performClick()
        awaitTag("picker-Bench Press")
        compose.onNodeWithTag("picker-Bench Press").assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun premadeIsReadOnlyAndDuplicates() {
        openWorkouts()
        compose.onNodeWithTag("template-menu-Push Day A").performClick()
        awaitMenuItem("Duplicate template")
        compose.onNodeWithText("Edit template").assertDoesNotExist()
        compose.onNodeWithText("Delete template").assertDoesNotExist()
        compose.onNodeWithText("Duplicate template").performClick()

        compose.onNodeWithTag("template-card-Push Day A (copy)").assertExists()
        compose.onNodeWithTag("segmented-My templates").performClick()
        compose.onNodeWithTag("template-card-Push Day A (copy)").assertExists()
    }

    @Test
    fun customTemplateDuplicatesFromBothFiltersAndCopiesRemainIndependent() {
        openWorkouts()
        compose.onNodeWithTag("new-template").performClick()
        type("template-name", "Custom push")
        addExercise("Bench", "Bench Press")
        type("sets-Bench Press", "4")
        type("repmin-Bench Press", "5")
        type("repmax-Bench Press", "8")
        type("rir-Bench Press", "2")
        addExercise("Cable Fly", "Cable Fly")
        awaitTag("draft-Cable Fly")
        type("sets-Cable Fly", "2")
        type("repmin-Cable Fly", "12")
        type("repmax-Cable Fly", "15")
        compose.onNodeWithTag("up-Cable Fly").performScrollTo().performClick()
        compose.onNodeWithTag("save-template").performScrollTo().performClick()
        awaitTag("template-card-Custom push")

        val repo = ApplicationProvider.getApplicationContext<BuhatApplication>().container.repository
        for ((filter, copyName) in listOf("All" to "Custom push (copy)", "My templates" to "Custom push (copy 2)")) {
            compose.onNodeWithTag("segmented-$filter").performScrollTo().performClick()
            compose.onNodeWithTag("template-menu-Custom push").performScrollTo().performClick()
            awaitMenuItem("Edit template")
            compose.onNodeWithText("Delete template").assertExists()
            // This fails on the old custom menu, which has no Duplicate action.
            compose.onNodeWithText("Duplicate template").assertExists().performClick()
            awaitTag("template-card-$copyName")
            compose.onNodeWithTag("screen-Workouts").assertIsDisplayed()
            compose.onNodeWithTag("segmented-$filter").assertIsSelected()
            compose.onNodeWithTag("template-card-$copyName").performScrollTo().assertIsDisplayed()
            runBlocking {
                val copy = repo.templateCards().first().single { it.template.name == copyName }
                assertFalse(copy.template.isPremade)
                assertEquals(listOf("Cable Fly", "Bench Press"), copy.exercises.map { it.exerciseName })
                assertEquals(listOf(2, 4), copy.exercises.map { it.workingSets })
                assertEquals(listOf(12, 5), copy.exercises.map { it.repMin })
                assertEquals(listOf(15, 8), copy.exercises.map { it.repMax })
                assertEquals(listOf(null, 2), copy.exercises.map { it.targetRir })
            }
        }

        compose.onNodeWithTag("template-menu-Custom push (copy)").performScrollTo().performClick()
        clickMenuItem("Edit template")
        awaitTag("draft-Cable Fly")
        type("template-name", "Edited copy")
        type("sets-Cable Fly", "5")
        compose.onNodeWithTag("save-template").performScrollTo().performClick()
        awaitTag("template-card-Edited copy")
        compose.onNodeWithTag("template-menu-Edited copy").performScrollTo().performClick()
        clickMenuItem("Delete template")
        compose.onNodeWithTag("confirm-delete-template").performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasTestTag("template-card-Edited copy")).fetchSemanticsNodes().isEmpty()
        }
        runBlocking {
            val cards = repo.templateCards().first().filter { !it.template.isPremade }
            assertEquals(listOf("Custom push", "Custom push (copy 2)"), cards.map { it.template.name })
            assertEquals(listOf(2, 4), cards.first().exercises.map { it.workingSets })
        }
    }

    @Test
    fun customTemplateDuplicateRejectsOverlappingClicks() {
        val container = ApplicationProvider.getApplicationContext<BuhatApplication>().container
        runBlocking {
            container.repository.saveTemplate(null, "Slow copy", listOf(
                TemplateExerciseDraft(seededId("exercise", "Bench Press"), workingSets = 3, repMin = 6, repMax = 10),
            ))
        }
        openWorkouts()
        compose.onNodeWithTag("segmented-My templates").performClick()
        compose.onNodeWithTag("template-menu-Slow copy").performClick()
        awaitMenuItem("Edit template")
        val duplicate = compose.onNodeWithText("Duplicate template").fetchSemanticsNode()
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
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
            compose.runOnIdle {
                duplicate.config[SemanticsActions.OnClick].action!!.invoke()
                duplicate.config[SemanticsActions.OnClick].action!!.invoke()
            }
            compose.onNodeWithTag("segmented-All").performScrollTo().performClick()
            compose.onNodeWithTag("template-menu-Slow copy").performScrollTo().performClick()
            awaitMenuItem("Duplicate template")
            compose.onNodeWithText("Duplicate template").assertIsNotEnabled()
        } finally {
            release.countDown()
            blocker.join(5_000)
        }
        awaitTag("template-card-Slow copy (copy)")
        compose.onNodeWithText("Duplicate template").assertIsEnabled()
        runBlocking {
            assertEquals(listOf("Slow copy", "Slow copy (copy)"),
                container.database.dao().allTemplates().filter { !it.isPremade }.map { it.name })
        }
    }

    @Test
    fun customTemplateDuplicateFailureShowsErrorAndCanRetry() {
        val container = ApplicationProvider.getApplicationContext<BuhatApplication>().container
        runBlocking {
            container.repository.saveTemplate(null, "Retry copy", listOf(
                TemplateExerciseDraft(seededId("exercise", "Bench Press"), workingSets = 4, repMin = 5, repMax = 8),
                TemplateExerciseDraft(seededId("exercise", "Cable Fly"), workingSets = 2, repMin = 12, repMax = 15),
            ))
        }
        val before = runBlocking { container.database.dao().allTemplateExercises() }
        container.database.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER fail_copy BEFORE INSERT ON TemplateExercise WHEN NEW.position = 2 " +
                "BEGIN SELECT RAISE(ABORT, 'copy write failed'); END",
        )
        openWorkouts()
        compose.onNodeWithTag("segmented-My templates").performClick()
        compose.onNodeWithTag("template-menu-Retry copy").performClick()
        awaitMenuItem("Edit template")
        compose.onNodeWithText("Duplicate template").assertExists().performClick()
        awaitTag("error-message")
        compose.onNodeWithTag("error-message").performScrollTo().assertTextContains("copy write failed", substring = true)
        compose.onNodeWithTag("segmented-My templates").assertIsSelected()
        runBlocking {
            assertEquals(7, container.database.dao().templateCount())
            assertEquals(before, container.database.dao().allTemplateExercises())
        }
        container.database.openHelper.writableDatabase.execSQL("DROP TRIGGER fail_copy")
        compose.onNodeWithTag("template-menu-Retry copy").performScrollTo().performClick()
        awaitMenuItem("Duplicate template")
        compose.onNodeWithText("Duplicate template").assertIsEnabled().performClick()
        awaitTag("template-card-Retry copy (copy)")
        compose.onNodeWithTag("error-message").assertDoesNotExist()
    }

    @Test
    fun customExerciseEditsAndArchives() {
        openWorkouts()
        compose.onNodeWithTag("workouts-menu").performClick()
        clickMenuTag("open-library")
        compose.onNodeWithTag("screen-Library").assertIsDisplayed()

        compose.onNodeWithTag("new-exercise").performClick()
        type("exercise-name", "Belt Squat")
        compose.onNodeWithTag("muscle-Quads").performClick()
        compose.onNodeWithTag("equipment-Machine").performClick()
        compose.onNodeWithTag("save-exercise").performScrollTo().performClick()
        awaitTag("screen-Library")
        compose.onNodeWithTag("screen-Library").assertIsDisplayed()
        compose.onNodeWithTag("exercise-row-Belt Squat").assertExists()
        compose.onNodeWithTag("custom-badge-Belt Squat").assertExists()

        compose.onNodeWithTag("exercise-menu-Belt Squat").performClick()
        clickMenuItem("Edit exercise")
        compose.onNodeWithTag("screen-ExerciseEditor").assertIsDisplayed()
        type("exercise-name", "Belt Squat Machine")
        compose.onNodeWithTag("save-exercise").performScrollTo().performClick()
        awaitTag("screen-Library")

        compose.onNodeWithTag("exercise-row-Belt Squat Machine").assertExists()
        compose.onNodeWithTag("exercise-menu-Belt Squat Machine").performClick()
        clickMenuItem("Archive exercise")
        compose.onNodeWithTag("exercise-row-Belt Squat Machine").assertDoesNotExist()
    }

    @Test
    fun premadeExerciseSettingsChangeUnitAndRestAndKeepContent() {
        openWorkouts()
        compose.onNodeWithTag("workouts-menu").performClick()
        clickMenuTag("open-library")
        awaitTag("exercise-menu-Bench Press")
        compose.onNodeWithTag("exercise-menu-Bench Press").performClick()
        awaitMenuItem("Exercise settings")
        compose.onNodeWithText("Edit exercise").assertDoesNotExist()
        compose.onNodeWithText("Archive exercise").assertDoesNotExist()
        compose.onNodeWithText("Delete exercise").assertDoesNotExist()
        compose.onNodeWithText("Exercise settings").performClick()

        awaitTag("exercise-settings")
        compose.onNodeWithTag("segmented-lb").performClick()
        // Default working rest is 2:00; one 15-second step makes it 2:15.
        compose.onNodeWithTag("pref-rest-value-plus").performClick()
        compose.onNodeWithTag("save-exercise-prefs").performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasTestTag("exercise-settings")).fetchSemanticsNodes().isEmpty()
        }

        val bench = runBlocking {
            ApplicationProvider.getApplicationContext<BuhatApplication>().container.repository
                .exercise(seededId("exercise", "Bench Press"))!!
        }
        assertEquals("LB", bench.weightUnitOverride)
        assertEquals(135, bench.restWorkingSecondsOverride!!)
        assertEquals("Bench Press", bench.name)
        assertEquals("Chest", bench.muscleGroup)
        assertEquals("Barbell", bench.equipment)

        // Reopen and clear both overrides: Default unit and Use default rest.
        compose.onNodeWithTag("exercise-menu-Bench Press").performClick()
        awaitMenuItem("Exercise settings")
        compose.onNodeWithText("Exercise settings").performClick()
        awaitTag("exercise-settings")
        compose.onNodeWithTag("segmented-Default").performClick()
        compose.onNodeWithTag("pref-rest-default").performClick()
        compose.onNodeWithTag("save-exercise-prefs").performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasTestTag("exercise-settings")).fetchSemanticsNodes().isEmpty()
        }

        val cleared = runBlocking {
            ApplicationProvider.getApplicationContext<BuhatApplication>().container.repository
                .exercise(seededId("exercise", "Bench Press"))!!
        }
        assertNull(cleared.weightUnitOverride)
        assertNull(cleared.restWorkingSecondsOverride)
    }

    @Test
    fun libraryNotesFollowPremadeAndCustomExercisesIntoWorkouts() {
        val repo = ApplicationProvider.getApplicationContext<BuhatApplication>().container.repository
        runBlocking {
            val custom = repo.saveExercise(null, "Belt Squat", "Quads", "Machine")
            repo.saveTemplate(null, "Notes day", listOf(
                TemplateExerciseDraft(seededId("exercise", "Bench Press"), workingSets = 3, repMin = 6, repMax = 10),
                TemplateExerciseDraft(custom, workingSets = 3, repMin = 6, repMax = 10),
            ))
        }
        openWorkouts()
        compose.onNodeWithTag("workouts-menu").performClick()
        clickMenuTag("open-library")
        for ((name, note) in listOf("Bench Press" to "Keep elbows tucked", "Belt Squat" to "Pause at the bottom\n控制")) {
            compose.onNodeWithTag("library-search").performTextReplacement(name)
            awaitTag("exercise-menu-$name")
            compose.onNodeWithTag("exercise-menu-$name").performClick()
            clickMenuItem("Exercise settings")
            compose.onNodeWithTag("pref-note").performScrollTo().performTextReplacement(note)
            compose.onNodeWithTag("save-exercise-prefs").performClick()
            compose.waitUntil(5_000) {
                compose.onAllNodes(hasTestTag("exercise-settings")).fetchSemanticsNodes().isEmpty()
            }
        }
        compose.activityRule.scenario.recreate()
        awaitTag("screen-Library")
        compose.onNodeWithTag("back").performClick()
        awaitTag("start-workout-Notes day")
        compose.onNodeWithTag("start-workout-Notes day").performScrollTo().performClick()
        awaitTag("gym-choice-unassigned")
        compose.onNodeWithTag("gym-choice-unassigned").performClick()
        awaitText("exercise-note", "Keep elbows tucked")
        compose.onNodeWithTag("exercise-note").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("exercise-chip-Belt Squat").performScrollTo().performClick()
        awaitText("exercise-note", "Pause at the bottom\n控制")
        compose.onNodeWithTag("exercise-note").assertTextEquals("Pause at the bottom\n控制")
        compose.onNodeWithText("Keep elbows tucked").assertDoesNotExist()
        compose.activityRule.scenario.recreate()
        awaitText("exercise-note", "Pause at the bottom\n控制")
    }

    @Test
    fun recreatedLibraryDoesNotRestoreAnotherExercisesNoteDraft() {
        val repo = ApplicationProvider.getApplicationContext<BuhatApplication>().container.repository
        runBlocking {
            val custom = repo.saveExercise(null, "Belt Squat", "Quads", "Machine")
            repo.saveExercisePreferences(custom, null, null, "Pause at the bottom", false)
        }
        openWorkouts()
        compose.onNodeWithTag("workouts-menu").performClick()
        clickMenuTag("open-library")
        compose.onNodeWithTag("library-search").performTextReplacement("Bench Press")
        awaitTag("exercise-menu-Bench Press")
        compose.onNodeWithTag("exercise-menu-Bench Press").performClick()
        clickMenuItem("Exercise settings")
        compose.onNodeWithTag("pref-note").performScrollTo().performTextReplacement("Bench-only draft")

        compose.activityRule.scenario.recreate()
        awaitTag("screen-Library")
        compose.onNodeWithTag("library-search").performTextReplacement("Belt Squat")
        awaitTag("exercise-menu-Belt Squat")
        compose.onNodeWithTag("exercise-menu-Belt Squat").performClick()
        clickMenuItem("Exercise settings")
        compose.onNodeWithTag("pref-note").assertTextContains("Pause at the bottom")
        compose.onNodeWithText("Bench-only draft").assertDoesNotExist()
    }

    @Test
    fun customExerciseMenuKeepsItsActionsAndAddsSettings() {
        openWorkouts()
        compose.onNodeWithTag("workouts-menu").performClick()
        clickMenuTag("open-library")
        compose.onNodeWithTag("new-exercise").performClick()
        type("exercise-name", "Belt Squat")
        compose.onNodeWithTag("muscle-Quads").performClick()
        compose.onNodeWithTag("equipment-Machine").performClick()
        compose.onNodeWithTag("save-exercise").performScrollTo().performClick()
        awaitTag("screen-Library")

        compose.onNodeWithTag("exercise-menu-Belt Squat").performClick()
        awaitMenuItem("Exercise settings")
        compose.onNodeWithText("Exercise settings").assertExists()
        compose.onNodeWithText("Edit exercise").assertExists()
        compose.onNodeWithText("Archive exercise").assertExists()
        compose.onNodeWithText("Delete exercise").assertExists()
    }

    @Test
    fun deletingReferencedExerciseOffersArchive() {
        openWorkouts()
        compose.onNodeWithTag("workouts-menu").performClick()
        clickMenuTag("open-library")
        compose.onNodeWithTag("new-exercise").performClick()
        type("exercise-name", "Belt Squat")
        compose.onNodeWithTag("muscle-Quads").performClick()
        compose.onNodeWithTag("equipment-Machine").performClick()
        compose.onNodeWithTag("save-exercise").performScrollTo().performClick()
        awaitTag("screen-Library")
        compose.onNodeWithTag("back").performClick()
        awaitTag("new-template")

        compose.onNodeWithTag("new-template").performClick()
        type("template-name", "Belt Day")
        addExercise("Belt", "Belt Squat")
        compose.onNodeWithTag("save-template").performClick()

        awaitTag("workouts-menu")
        compose.onNodeWithTag("workouts-menu").performClick()
        clickMenuTag("open-library")
        compose.onNodeWithTag("exercise-menu-Belt Squat").performClick()
        clickMenuItem("Delete exercise")
        awaitMenuItem("Used in a template")
        compose.onNodeWithText("Used in a template").assertExists()
        compose.onNodeWithTag("confirm-archive").performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasTestTag("exercise-row-Belt Squat"))
                .fetchSemanticsNodes().isEmpty()
        }
    }

    @Test
    fun profileFieldsRemainReachableAfterValidationInAShortWindow() {
        val container = ApplicationProvider.getApplicationContext<BuhatApplication>().container
        compose.runOnUiThread {
            compose.activity.setContent {
                BuhatTheme {
                    // Simulate the space left above the keyboard in landscape.
                    Box(Modifier.requiredHeight(150.dp).consumeWindowInsets(WindowInsets.safeDrawing)) {
                        ProfileEditorScreen(container.profileStore, container.settingsStore, onBack = {})
                    }
                }
            }
        }
        awaitTag("profile-age")
        type("profile-age", "150")
        compose.onNodeWithTag("save-profile").performScrollTo().assertIsDisplayed().performClick()
        compose.onNodeWithText("Enter an age from 1 to 120.").assertIsDisplayed()
        compose.onNodeWithTag("profile-age").performScrollTo().assertIsDisplayed()
        type("profile-age", "30")
        compose.onNodeWithTag("profile-level-Advanced").performScrollTo().assertIsDisplayed().performClick()
    }

    @Test
    fun trainingLevelCanBeSetChangedAndClearedWithoutLosingProfile() {
        fun openProfile() {
            awaitTag("profile-card")
            compose.onNodeWithTag("profile-card").performClick()
            awaitTag("profile-name")
        }
        fun level(label: String) = compose.onNodeWithTag("profile-level-$label").performScrollTo()
        fun save() {
            compose.onNodeWithTag("save-profile").performScrollTo().assertIsDisplayed().performClick()
            awaitText("profile-card-name", "Alex")
        }

        openProfile()
        type("profile-name", "Alex")
        type("profile-weight", "72")
        level("Not set").assertIsSelected()
        level("Beginner").assertHeightIsAtLeast(48.dp).performClick()
        compose.activityRule.scenario.recreate()
        awaitTag("profile-name")
        level("Beginner").assertIsSelected()
        save()

        openProfile()
        level("Beginner").assertIsSelected()
        level("Intermediate").performClick()
        save()
        compose.activityRule.scenario.recreate()
        openProfile()
        level("Intermediate").assertIsSelected()
        level("Not set").performClick()
        save()
        openProfile()
        level("Not set").assertIsSelected()
        compose.onNodeWithTag("profile-weight").assertTextContains("72")
    }

    @Test
    fun profileEditsPersistAndSettingsOpens() {
        awaitTag("profile-card")
        compose.onNodeWithTag("profile-card").performClick()
        compose.onNodeWithTag("screen-ProfileEditor").assertIsDisplayed()
        type("profile-name", "Alex")
        type("profile-gender", "Male")
        type("profile-age", "30")
        type("profile-weight", "72")
        type("profile-height", "178")
        compose.onNodeWithTag("save-profile").performScrollTo().performClick()

        awaitText("profile-card-name", "Alex")
        compose.onNodeWithText("72 kg", useUnmergedTree = true).assertExists()

        compose.activityRule.scenario.recreate()
        compose.waitForIdle()
        awaitText("profile-card-name", "Alex")

        compose.onNodeWithTag("settings-button").performClick()
        compose.onNodeWithTag("screen-Settings").assertIsDisplayed()
        compose.onNodeWithTag("settings-profile").performClick()
        compose.onNodeWithTag("screen-ProfileEditor").assertIsDisplayed()
    }
}

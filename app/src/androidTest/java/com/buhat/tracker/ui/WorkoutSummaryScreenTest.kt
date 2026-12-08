package com.buhat.tracker.ui

import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.buhat.tracker.BuhatApplication
import com.buhat.tracker.MainActivity
import com.buhat.tracker.data.local.LoggedSet
import com.buhat.tracker.data.local.SessionExercise
import com.buhat.tracker.data.local.WorkoutSession
import com.buhat.tracker.data.local.WorkoutStatus
import com.buhat.tracker.domain.SetSide
import com.buhat.tracker.domain.SetType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.runBlocking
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
        summaryItem("summary-set-set-bench-failure").assertTextContains("80 kg × 6", substring = true)
        summaryItem("summary-set-set-cable-left").assertTextContains("L1", substring = true)
        summaryItem("summary-set-set-cable-right").assertTextContains("R1", substring = true)
        summaryItem("summary-set-set-pushup").assertTextContains("0 kg × 15", substring = true)
        summaryItem("summary-set-set-bench-later").assertTextContains("60 kg × 10", substring = true)
        summaryItem("summary-set-set-calf-warmup").assertTextContains("20 kg × 5", substring = true)
        compose.onAllNodes(hasText("RIR", substring = true)).fetchSemanticsNodes().let {
            assert(it.size == 3) { "Expected RIR 2, RIR 4+, RIR 0 only, found $it" }
        }
        compose.onNodeWithText("Bench note only").assertExists()
        compose.onNodeWithText("Cable note only").assertExists()
        compose.onNodeWithText("Second bench occurrence").assertExists()
        compose.onNodeWithText("Skipped today").assertExists()
        compose.onNodeWithText("No sets logged").assertExists()

        compose.onNodeWithTag("back").performClick()
        awaitTag("screen-Progress")
        compose.onNodeWithTag("segmented-History").assertIsSelected()
        compose.onNodeWithTag("workout-history-$id").assertExists()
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
}

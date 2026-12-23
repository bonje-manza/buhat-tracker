package com.buhat.tracker

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.buhat.tracker.data.recordBenchWorkout
import com.buhat.tracker.data.seededId
import com.buhat.tracker.domain.SetSide
import com.buhat.tracker.domain.SetType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class TabNavigationTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()
    private val app = ApplicationProvider.getApplicationContext<BuhatApplication>()

    @Before
    fun setUp() {
        app.resetForTest()
        compose.waitForIdle()
    }

    @Test
    fun tabsSwitchScreens() {
        compose.onNodeWithTag("screen-Home").assertIsDisplayed()
        listOf("Workouts", "Active", "Progress", "Home").forEach { tab ->
            compose.onNodeWithTag("tab-$tab").performClick()
            compose.onNodeWithTag("tab-$tab").assertIsSelected()
            compose.onNodeWithTag("screen-$tab").assertIsDisplayed()
        }
    }

    @Test
    fun progressWaitsForActiveSelectionWhenReturningBeforeRoomLoads() {
        val repo = app.container.repository
        val lift = "Incline Dumbbell Press"
        runBlocking {
            repo.saveExercisePreferences(seededId("exercise", lift), null, null, null, true)
            val id = repo.startSession(seededId("template", "Push Day A"), repo.createGym("South"))
            repo.logSet(repo.sessionExercises(id).first()[1].id, SetType.WORKING, 20.0, 6, 2, side = SetSide.LEFT)
            repo.clearRest()
        }
        compose.onNodeWithTag("tab-Active").performClick()
        await("exercise-chip-$lift")
        compose.onNodeWithTag("exercise-chip-$lift").performScrollTo().performClick()
        await("set-row-1")
        compose.onNodeWithTag("segmented-Right").assertIsSelected()
        compose.onNodeWithTag("tab-Workouts").performClick()

        // Hold the real Room connection until both tab taps have been delivered.
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val blocker = Thread {
            runBlocking {
                app.container.database.withTransaction {
                    app.container.database.dao().deleteSetById("transaction-blocker")
                    entered.countDown()
                    release.await(20, TimeUnit.SECONDS)
                }
            }
        }.apply { start() }
        try {
            check(entered.await(5, TimeUnit.SECONDS))
            compose.onNodeWithTag("tab-Active").performClick()
            compose.onNodeWithTag("tab-Progress").performClick()
            compose.waitForIdle()
        } finally {
            release.countDown()
            blocker.join(5_000)
        }
        await("progress-exercise-picker")
        compose.onNodeWithTag("progress-exercise-picker").assertTextContains(lift)
        compose.onNodeWithTag("progress-gym-picker").assertTextContains("South")
        compose.onNodeWithTag("segmented-Right").assertIsSelected()
    }

    private fun await(tag: String) = compose.waitUntil(5_000) {
        compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    }

    @Test
    fun directProgressOpensTheActiveRightSideAtAnEmptyGymAndReturnsToIt() {
        val repo = app.container.repository
        val lift = "Incline Dumbbell Press"
        runBlocking {
            app.container.recordBenchWorkout()
            repo.saveExercisePreferences(seededId("exercise", lift), null, null, null, true)
            repo.startSession(seededId("template", "Push Day A"), repo.createGym("South"))
        }
        compose.onNodeWithTag("tab-Progress").performClick()
        await("segmented-1Y")
        compose.onNodeWithTag("segmented-1Y").performClick()
        compose.onNodeWithTag("segmented-History").performClick()
        compose.onNodeWithTag("tab-Active").performClick()
        await("exercise-chip-$lift")
        compose.onNodeWithTag("exercise-chip-$lift").performScrollTo().performClick()
        await("segmented-Right")
        compose.onNodeWithTag("segmented-Right").performScrollTo().performClick()
        compose.onNodeWithTag("tab-Progress").performClick()
        await("progress-exercise-picker")
        compose.onNodeWithTag("progress-exercise-picker").assertTextContains(lift)
        compose.onNodeWithTag("segmented-Exercise").assertIsSelected()
        compose.onNodeWithTag("progress-gym-picker").assertTextContains("South")
        compose.onNodeWithTag("segmented-Right").assertIsSelected()
        compose.onNodeWithTag("segmented-1Y").assertIsSelected()
        compose.onNodeWithTag("progress-trend-empty").assertExists()
        compose.onNodeWithTag("screen-Progress").performScrollToNode(hasTestTag("progress-sessions-value"))
        compose.onNodeWithTag("progress-sessions-value").assertTextEquals("0")

        compose.onNodeWithTag("segmented-Left").performScrollTo().performClick()
        compose.activityRule.scenario.recreate()
        await("segmented-Left")
        compose.onNodeWithTag("segmented-Left").assertIsSelected()
        compose.onNodeWithTag("tab-Active").performClick()
        await("segmented-Right")
        compose.onNodeWithTag("exercise-chip-$lift").assertIsSelected()
        compose.onNodeWithTag("segmented-Right").assertIsSelected()
    }

    @Test
    fun selectedTabSurvivesRecreate() {
        compose.onNodeWithTag("tab-Progress").performClick()
        compose.activityRule.scenario.recreate()
        compose.waitForIdle()
        compose.onNodeWithTag("screen-Progress").assertIsDisplayed()
    }
}

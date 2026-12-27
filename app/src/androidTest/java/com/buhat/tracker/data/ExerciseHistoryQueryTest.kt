package com.buhat.tracker.data

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.buhat.tracker.AppContainer
import com.buhat.tracker.data.local.BuhatDao
import com.buhat.tracker.data.local.Gym
import com.buhat.tracker.data.local.LoggedSet
import com.buhat.tracker.data.local.SessionExercise
import com.buhat.tracker.data.local.WorkoutSession
import com.buhat.tracker.data.local.WorkoutStatus
import com.buhat.tracker.domain.PreviousSetSource
import com.buhat.tracker.domain.SetType
import com.buhat.tracker.domain.consecutiveStalls
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExerciseHistoryQueryTest {

    private lateinit var container: AppContainer
    private lateinit var dao: BuhatDao

    @Before
    fun setUp() {
        // Isolation: in-memory Room; the device's real file database is never touched.
        container = AppContainer(ApplicationProvider.getApplicationContext(), inMemory = true)
        dao = container.database.dao()
    }

    @After
    fun tearDown() = runBlocking { container.close() }

    private suspend fun finishedSession(
        id: String,
        templateId: String,
        finishedAt: Long,
        weightKg: Double,
        status: WorkoutStatus = WorkoutStatus.FINISHED,
        logSet: Boolean = true,
        gymId: String? = null,
        exerciseId: String = EXERCISE_ID,
    ) {
        dao.insertSessions(
            listOf(
                WorkoutSession(
                    id = id,
                    templateIdSnapshot = templateId,
                    templateNameSnapshot = templateId,
                    startedAt = finishedAt - 1_000,
                    finishedAt = if (status == WorkoutStatus.FINISHED) finishedAt else null,
                    status = status,
                    gymId = gymId,
                ),
            ),
        )
        val sessionExerciseId = "se-$id"
        dao.insertSessionExercises(
            listOf(
                SessionExercise(
                    id = sessionExerciseId,
                    sessionId = id,
                    exerciseId = exerciseId,
                    exerciseNameSnapshot = "Bench Press",
                    position = 1,
                    workingSets = 3,
                    repMin = 6,
                    repMax = 8,
                    targetRir = null,
                ),
            ),
        )
        if (!logSet) return
        dao.insertSets(
            listOf(
                LoggedSet(
                    id = "set-$id",
                    sessionExerciseId = sessionExerciseId,
                    setType = SetType.WORKING,
                    workingIndex = 1,
                    weightKg = weightKg,
                    reps = 8,
                    rir = 2,
                    completedAt = finishedAt,
                ),
            ),
        )
    }

    @Test
    fun stallsReachTheFifthFinishedVisitAtThisGymDespiteInterveningWorkouts() = runTest {
        dao.insertGyms(listOf(Gym("a", "North"), Gym("b", "South")))
        for (i in 1..5) {
            finishedSession("bench-$i", TEMPLATE_A, i * 10_000L, 80.0, gymId = "a")
            finishedSession("row-$i", TEMPLATE_A, i * 10_000L + 1_000, 50.0, gymId = "a", exerciseId = "row")
        }
        finishedSession("skipped", TEMPLATE_A, 52_000, 0.0, logSet = false, gymId = "a")
        finishedSession("unassigned", TEMPLATE_A, 53_000, 90.0)
        finishedSession("south", TEMPLATE_A, 54_000, 100.0, gymId = "b")
        finishedSession("active", TEMPLATE_A, 55_000, 110.0, WorkoutStatus.ACTIVE, gymId = "a")

        val history = container.repository.historyForExercise(EXERCISE_ID).first()
        assertEquals(listOf("bench-1", "bench-2", "bench-3", "bench-4", "bench-5", "unassigned", "south"),
            history.map { it.id })
        assertEquals(4, consecutiveStalls(history, EXERCISE_ID, "a", PreviousSetSource.ANY_WORKOUT, TEMPLATE_A))
    }

    @Test
    fun unassignedHistorySkipsNewerNamedGymsBeforeChoosingEitherCandidate() = runTest {
        dao.insertGyms(listOf(Gym("a", "North"), Gym("b", "South")))
        finishedSession("same", TEMPLATE_A, 1_000, 80.0)
        finishedSession("any", "other", 2_000, 75.0)
        finishedSession("north", TEMPLATE_A, 3_000, 100.0, gymId = "a")
        finishedSession("south", "other", 4_000, 120.0, gymId = "b")

        val rows = dao.observeLatestHistoryRowsFor(EXERCISE_ID, TEMPLATE_A, null).first()
        assertEquals(listOf("same", "any"), rows.map { it.sessionId })
    }

    @Test
    fun latestRowsKeepTheNewestSessionAndTheLatestSessionForTheTemplate() = runTest {
        finishedSession("oldest", templateId = TEMPLATE_A, finishedAt = 1_000, weightKg = 80.0)
        finishedSession("middle", templateId = TEMPLATE_A, finishedAt = 2_000, weightKg = 85.0)
        finishedSession("newest", templateId = "template-b", finishedAt = 3_000, weightKg = 90.0)

        val rows = dao.observeLatestHistoryRowsFor(EXERCISE_ID, TEMPLATE_A, null).first()

        assertEquals(listOf("middle", "newest"), rows.map { it.sessionId })
        assertEquals(listOf(85.0, 90.0), rows.map { it.weightKg })
        assertEquals(listOf(EXERCISE_ID, EXERCISE_ID), rows.map { it.exerciseId })
    }

    @Test
    fun latestRowsCollapseToTheNewestSessionWhenItAlsoMatchesTheTemplate() = runTest {
        finishedSession("older", templateId = "template-b", finishedAt = 1_000, weightKg = 80.0)
        finishedSession("newest", templateId = TEMPLATE_A, finishedAt = 2_000, weightKg = 90.0)

        val rows = dao.observeLatestHistoryRowsFor(EXERCISE_ID, TEMPLATE_A, null).first()

        assertEquals(listOf("newest"), rows.map { it.sessionId })
    }

    @Test
    fun latestRowsSkipSessionsThatAreStillActive() = runTest {
        finishedSession("finished", templateId = TEMPLATE_A, finishedAt = 1_000, weightKg = 80.0)
        finishedSession(
            "active",
            templateId = TEMPLATE_A,
            finishedAt = 2_000,
            weightKg = 90.0,
            status = WorkoutStatus.ACTIVE,
        )

        val rows = dao.observeLatestHistoryRowsFor(EXERCISE_ID, TEMPLATE_A, null).first()

        assertEquals(listOf("finished"), rows.map { it.sessionId })
        assertEquals(listOf(1_000L), rows.map { it.finishedAt })
    }

    @Test
    fun latestRowsIgnoreANewerSessionThatLoggedNoSetsForTheExercise() = runTest {
        finishedSession("with-sets", templateId = TEMPLATE_A, finishedAt = 1_000, weightKg = 80.0)
        finishedSession("skipped", templateId = TEMPLATE_A, finishedAt = 2_000, weightKg = 0.0, logSet = false)

        val rows = dao.observeLatestHistoryRowsFor(EXERCISE_ID, TEMPLATE_A, null).first()

        assertEquals(listOf("with-sets"), rows.map { it.sessionId })
        assertEquals(listOf(80.0), rows.map { it.weightKg })
        assertEquals(listOf(TEMPLATE_A), rows.map { it.templateNameSnapshot })
    }

    @Test
    fun latestRowsIgnoreANewerTemplateSessionThatLoggedNoSets() = runTest {
        finishedSession("template-with-sets", templateId = TEMPLATE_A, finishedAt = 1_000, weightKg = 80.0)
        finishedSession("other-template", templateId = "template-b", finishedAt = 2_000, weightKg = 85.0)
        finishedSession(
            "template-without-sets",
            templateId = TEMPLATE_A,
            finishedAt = 3_000,
            weightKg = 0.0,
            logSet = false,
        )

        val rows = dao.observeLatestHistoryRowsFor(EXERCISE_ID, TEMPLATE_A, null).first()

        // The template subquery's EXISTS skips the 3_000 session, so the template match stays at 1_000.
        assertEquals(listOf("template-with-sets", "other-template"), rows.map { it.sessionId })
        assertEquals(listOf(1_000L, 2_000L), rows.map { it.finishedAt })
    }

    @Test
    fun latestRowsBreakFinishedAtTiesBySessionIdDescending() = runTest {
        finishedSession("session-a", templateId = TEMPLATE_A, finishedAt = 1_000, weightKg = 80.0)
        finishedSession("session-b", templateId = TEMPLATE_A, finishedAt = 1_000, weightKg = 85.0)

        val rows = dao.observeLatestHistoryRowsFor(EXERCISE_ID, TEMPLATE_A, null).first()

        assertEquals(listOf("session-b"), rows.map { it.sessionId })
        assertEquals(listOf(85.0), rows.map { it.weightKg })
    }

    private companion object {
        const val EXERCISE_ID = "exercise-bench"
        const val TEMPLATE_A = "template-a"
    }
}

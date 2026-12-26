package com.buhat.tracker.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.buhat.tracker.data.local.BuhatDatabase
import com.buhat.tracker.domain.SetType
import com.buhat.tracker.domain.WarmupStep
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class RestTimerRepositoryTest {

    private lateinit var db: BuhatDatabase
    private lateinit var settings: SettingsStore
    private lateinit var repo: BuhatRepository
    private lateinit var storeScope: CoroutineScope
    private lateinit var file: File
    private lateinit var preferences: DataStore<Preferences>

    @Before
    fun setUp() = runTest {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(), BuhatDatabase::class.java,
        ).build()
        storeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        file = File(
            ApplicationProvider.getApplicationContext<android.content.Context>().cacheDir,
            "buhat-rest-${UUID.randomUUID()}.preferences_pb",
        )
        val dataStore = PreferenceDataStoreFactory.create(scope = storeScope) { file }
        preferences = dataStore
        settings = SettingsStore(dataStore)
        repo = BuhatRepository(db, settings, ProfileStore(dataStore))
        repo.seedIfNeeded()
        // Hand-set defaults so each type is distinguishable in the assertions.
        settings.save(Settings(restWarmupSeconds = 45, restWorkingSeconds = 90, restFailureSeconds = 150))
    }

    @After
    fun tearDown() {
        db.close()
        storeScope.cancel()
        file.delete()
    }

    private suspend fun restEndsAt() = settings.settings.first().restEndsAt

    private suspend fun pendingBench() = run {
        val template = seededId("template", "Push Day A")
        val previous = repo.startSession(template, null)
        val bench = repo.sessionExercises(previous).first().first()
        repo.logSet(bench.id, SetType.WARMUP, 20.0, 10, null)
        repo.logSet(bench.id, SetType.WARMUP, 40.0, 5, 3)
        repo.logSet(bench.id, SetType.WORKING, 80.0, 8, 2)
        repo.finishSession(previous)
        val active = repo.startSession(template, null)
        val current = repo.sessionExercises(active).first().first()
        repo.pendingWarmups(current.id).first().also { assertEquals(2, it.size) }
    }

    @Test
    fun pendingWarmupStartsRestOnlyOnceOnLog() = runTest {
        val queue = pendingBench()
        val id = queue.first().sessionExerciseId
        assertNull(restEndsAt())
        assertTrue(repo.loggedSets(id).first().isEmpty())
        repo.editPendingWarmup(queue.last(), WarmupStep(42.5, 6, 1))
        assertNull(restEndsAt())
        val edited = repo.pendingWarmups(id).first().last()
        assertEquals(queue.last().id, edited.id)
        val before = System.currentTimeMillis()
        repo.logPendingWarmup(edited)
        val end = restEndsAt()!!
        assertTrue(end in (before + 45_000)..(System.currentTimeMillis() + 45_000))
        repo.skipPendingWarmup(queue.first())
        assertTrue(runCatching { repo.logPendingWarmup(edited) }.isFailure)
        assertEquals(end, restEndsAt())
        val logged = repo.loggedSets(id).first().single()
        assertEquals(SetType.WARMUP, logged.setType)
        assertEquals(42.5, logged.weightKg, 0.0)
        assertEquals(6, logged.reps)
        assertEquals(1, logged.rir)
        assertNull(logged.workingIndex)
        assertTrue(repo.pendingWarmups(id).first().isEmpty())
    }

    @Test
    fun pendingWarmupTimerFailureReportsCommittedLog() = runTest {
        val queue = pendingBench()
        val disk = object : DataStore<Preferences> by preferences {
            override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences =
                throw java.io.IOException("disk full")
        }
        val failing = BuhatRepository(db, SettingsStore(disk), repo.profileStore)
        val error = runCatching { failing.logPendingWarmup(queue.first()) }.exceptionOrNull()
        assertTrue(error is SessionValidationException && error.message.orEmpty().contains("Set saved"))
        val id = queue.first().sessionExerciseId
        assertEquals(1, repo.loggedSets(id).first().size)
        assertEquals(listOf(queue.last()), repo.pendingWarmups(id).first())
        assertNull(restEndsAt())
    }

    private suspend fun logFirstExercise(type: SetType) {
        val sessionId = repo.startSession(seededId("template", "Push Day A"), null)
        val exercise = repo.sessionExercises(sessionId).first().first()
        repo.logSet(exercise.id, type, weightKg = 80.0, reps = 8, rir = 2)
    }

    @Test
    fun loggingASetSchedulesRestFromItsTypeDefault() = runTest {
        val sessionId = repo.startSession(seededId("template", "Push Day A"), null)
        val exercise = repo.sessionExercises(sessionId).first().first()

        val before = System.currentTimeMillis()
        repo.logSet(exercise.id, SetType.WARMUP, weightKg = 40.0, reps = 10, rir = 4)
        val afterWarmup = System.currentTimeMillis()
        val warmupEnd = restEndsAt()!!
        assertTrue(warmupEnd in (before + 45_000)..(afterWarmup + 45_000))

        repo.logSet(exercise.id, SetType.WORKING, weightKg = 80.0, reps = 8, rir = 2)
        val afterWorking = System.currentTimeMillis()
        val workingEnd = restEndsAt()!!
        assertTrue(workingEnd in (before + 90_000)..(afterWorking + 90_000))

        repo.logSet(exercise.id, SetType.FAILURE, weightKg = 80.0, reps = 6, rir = 0)
        val afterFailure = System.currentTimeMillis()
        val failureEnd = restEndsAt()!!
        assertTrue(failureEnd in (before + 150_000)..(afterFailure + 150_000))
    }

    @Test
    fun aZeroDefaultSchedulesNoRest() = runTest {
        settings.save(settings.settings.first().copy(restWorkingSeconds = 0))

        logFirstExercise(SetType.WORKING)

        assertNull(restEndsAt())
    }

    @Test
    fun loggingAnotherSetReplacesTheEndTime() = runTest {
        val sessionId = repo.startSession(seededId("template", "Push Day A"), null)
        val exercise = repo.sessionExercises(sessionId).first().first()
        repo.logSet(exercise.id, SetType.WORKING, weightKg = 80.0, reps = 8, rir = 2)
        val first = restEndsAt()!!

        repo.logSet(exercise.id, SetType.FAILURE, weightKg = 80.0, reps = 6, rir = 0)

        assertTrue(restEndsAt()!! > first)
    }

    @Test
    fun skippingClearsTheRunningRest() = runTest {
        logFirstExercise(SetType.WORKING)

        repo.clearRest()

        assertNull(restEndsAt())
    }

    @Test
    fun skippingAfterLoggingStartsClearsTheNewRest() = runTest {
        val sessionId = repo.startSession(seededId("template", "Push Day A"), null)
        val exercise = repo.sessionExercises(sessionId).first().first()
        val logging = launch {
            repo.logSet(exercise.id, SetType.WORKING, weightKg = 80.0, reps = 8, rir = 2)
        }
        yield()

        repo.clearRest()
        logging.join()

        assertNull(restEndsAt())
    }

    @Test
    fun finishingClearsTheRunningRest() = runTest {
        val sessionId = repo.startSession(seededId("template", "Push Day A"), null)
        val exercise = repo.sessionExercises(sessionId).first().first()
        repo.logSet(exercise.id, SetType.WORKING, weightKg = 80.0, reps = 8, rir = 2)

        repo.finishSession(sessionId)

        assertNull(restEndsAt())
    }

    @Test
    fun discardingClearsTheRunningRest() = runTest {
        val sessionId = repo.startSession(seededId("template", "Push Day A"), null)
        val exercise = repo.sessionExercises(sessionId).first().first()
        repo.logSet(exercise.id, SetType.WORKING, weightKg = 80.0, reps = 8, rir = 2)

        repo.discardSession(sessionId)

        assertNull(restEndsAt())
    }

    @Test
    fun theEndTimeSurvivesARepositoryRecreate() = runTest {
        logFirstExercise(SetType.WORKING)
        val saved = restEndsAt()

        val reopened = BuhatRepository(db, settings, repo.profileStore)

        assertEquals(saved, reopened.settingsStore.settings.first().restEndsAt)
    }

    @Test
    fun workingRestOverrideAppliesOnlyToWorkingSets() = runTest {
        val sessionId = repo.startSession(seededId("template", "Push Day A"), null)
        val exercise = repo.sessionExercises(sessionId).first().first()
        repo.saveExercisePreferences(exercise.exerciseId, null, 180, null, false)

        val before = System.currentTimeMillis()
        repo.logSet(exercise.id, SetType.WARMUP, weightKg = 40.0, reps = 10, rir = 4)
        val afterWarmup = System.currentTimeMillis()
        assertTrue(restEndsAt()!! in (before + 45_000)..(afterWarmup + 45_000))

        repo.logSet(exercise.id, SetType.WORKING, weightKg = 80.0, reps = 8, rir = 2)
        val afterWorking = System.currentTimeMillis()
        assertTrue(restEndsAt()!! in (before + 180_000)..(afterWorking + 180_000))

        repo.logSet(exercise.id, SetType.FAILURE, weightKg = 80.0, reps = 6, rir = 0)
        val afterFailure = System.currentTimeMillis()
        assertTrue(restEndsAt()!! in (before + 150_000)..(afterFailure + 150_000))
    }

    @Test
    fun zeroWorkingOverrideStartsNoRest() = runTest {
        val sessionId = repo.startSession(seededId("template", "Push Day A"), null)
        val exercise = repo.sessionExercises(sessionId).first().first()
        repo.saveExercisePreferences(exercise.exerciseId, null, 0, null, false)

        repo.logSet(exercise.id, SetType.WORKING, weightKg = 80.0, reps = 8, rir = 2)

        assertNull(restEndsAt())
    }

    @Test
    fun allExercisesAndObserveExerciseKeepArchivedRows() = runTest {
        val id = repo.saveExercise(null, "Belt Squat", "Quads", "Machine")
        repo.archiveExercise(id)

        assertTrue(repo.allExercises().first().any { it.id == id })
        assertEquals(id, repo.observeExercise(id).first()?.id)
    }

    @Test
    fun aFinishedWorkoutCannotStartAnotherRest() = runTest {
        val sessionId = repo.startSession(seededId("template", "Push Day A"), null)
        val exercise = repo.sessionExercises(sessionId).first().first()
        repo.logSet(exercise.id, SetType.WORKING, weightKg = 80.0, reps = 8, rir = 2)
        repo.finishSession(sessionId)

        val error = try {
            repo.logSet(exercise.id, SetType.WORKING, weightKg = 80.0, reps = 9, rir = 1)
            null
        } catch (e: SessionValidationException) {
            e.message
        }

        assertEquals("Workout is not active.", error)
        assertNull(restEndsAt())
        assertEquals(1, repo.loggedSets(exercise.id).first().size)
    }
}

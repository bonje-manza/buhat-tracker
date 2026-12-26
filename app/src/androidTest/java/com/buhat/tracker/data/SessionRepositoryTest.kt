package com.buhat.tracker.data

import android.database.sqlite.SQLiteFullException
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.buhat.tracker.data.local.BuhatDatabase
import com.buhat.tracker.data.local.WorkoutStatus
import com.buhat.tracker.domain.PreviousSetSource
import com.buhat.tracker.domain.SetSide
import com.buhat.tracker.domain.SetType
import com.buhat.tracker.domain.TemplateExerciseDraft
import com.buhat.tracker.domain.WarmupStep
import com.buhat.tracker.domain.nextTarget
import com.buhat.tracker.domain.prSetIds
import com.buhat.tracker.domain.sourceSessionFor
import com.buhat.tracker.domain.sourceSetForPosition
import com.buhat.tracker.domain.workoutSummaryTotals
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.json.JSONObject
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class SessionRepositoryTest {

    private lateinit var db: BuhatDatabase
    private lateinit var repo: BuhatRepository
    private lateinit var storeScope: CoroutineScope

    @Before
    fun setUp() = runTest {
        // Isolation: in-memory Room; the device's real file database is never touched.
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(), BuhatDatabase::class.java,
        ).build()
        storeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val file = File(
            ApplicationProvider.getApplicationContext<android.content.Context>().cacheDir,
            "buhat-session-${UUID.randomUUID()}.preferences_pb",
        )
        val dataStore = PreferenceDataStoreFactory.create(scope = storeScope) { file }
        repo = BuhatRepository(db, SettingsStore(dataStore), ProfileStore(dataStore))
        repo.seedIfNeeded()
    }

    @After
    fun tearDown() {
        db.close()
        storeScope.cancel()
    }

    private suspend fun premadeTemplateId(name: String) = seededId("template", name)

    private suspend fun firstExerciseOf(sessionId: String) =
        repo.sessionExercises(sessionId).first().first()

    private suspend fun previousBench(
        gym: String? = null,
        template: String = seededId("template", "Push Day A"),
        weight: Double = 20.0,
    ): String {
        val session = repo.startSession(template, gym)
        val bench = firstExerciseOf(session)
        repo.logSet(bench.id, SetType.WARMUP, weight, 10, null)
        repo.logSet(bench.id, SetType.WARMUP, 40.0, 5, 3)
        repo.logSet(bench.id, SetType.WORKING, 80.0, 8, 2)
        repo.finishSession(session)
        return session
    }

    @Test
    fun warmupsUseTheGymAndTemplateOnceEvenAfterPreferenceAndHistoryChanges() = runTest {
        val push = premadeTemplateId("Push Day A")
        val bench = seededId("exercise", "Bench Press")
        val other = repo.saveTemplate(null, "Bench", listOf(TemplateExerciseDraft(bench, "Bench", 3, 6, 10)))
        val a = repo.createGym("A")
        val b = repo.createGym("B")
        val original = previousBench(a)
        previousBench(a, other, 30.0)
        previousBench(b, push, 50.0)
        repo.settingsStore.update { it.copy(previousSetSource = PreviousSetSource.SAME_TEMPLATE) }
        val id = repo.startSession(push, a)
        val row = firstExerciseOf(id)
        val queue = repo.pendingWarmups(row.id).first()
        assertEquals(listOf(20.0, 40.0), queue.map { it.weightKg })
        assertEquals(listOf(10, 5), queue.map { it.reps })
        assertEquals(listOf(null, 3), queue.map { it.rir })
        assertTrue(repo.loggedSets(row.id).first().isEmpty())
        repo.settingsStore.update { it.copy(previousSetSource = PreviousSetSource.ANY_WORKOUT) }
        repo.assignGym(setOf(original), b)
        repo.skipPendingWarmup(queue.first())
        assertFalse(repo.session(id)!!.structureDirty)
        repo.reorderSessionExercises(id, repo.sessionExercises(id).first().map { it.id }.reversed())
        val reopened = BuhatRepository(db, repo.settingsStore, repo.profileStore)
        assertEquals(listOf(queue.last()), reopened.pendingWarmups(row.id).first())
        repo.discardSession(id)
        assertTrue(repo.pendingWarmups(row.id).first().isEmpty())
        val next = firstExerciseOf(repo.startSession(push, a))
        assertEquals(30.0, repo.pendingWarmups(next.id).first().first().weightKg, 0.0)
    }

    @Test
    fun warmupsFollowAddedAndReplacedOccurrencesWithoutReusingPendingIds() = runTest {
        previousBench()
        val bench = seededId("exercise", "Bench Press")
        val cable = seededId("exercise", "Seated Cable Row")
        val template = repo.saveTemplate(null, "Row", listOf(TemplateExerciseDraft(cable, "Row", 3, 6, 10)))
        val id = repo.startSession(template, null)
        val added = repo.addSessionExercise(id, bench, 3, 6, 10, null)
        val old = repo.pendingWarmups(added).first()
        assertEquals(2, old.size)
        repo.removeSessionExercise(firstExerciseOf(id).id)
        assertEquals(added, repo.replaceSessionExercise(added, cable))
        assertTrue(repo.pendingWarmups(added).first().isEmpty())
        assertEquals(added, repo.replaceSessionExercise(added, bench))
        val fresh = repo.pendingWarmups(added).first()
        assertEquals(2, fresh.size)
        assertTrue(runCatching { repo.logPendingWarmup(old.first()) }.exceptionOrNull() is SessionValidationException)
        repo.logSet(added, SetType.WORKING, 70.0, 6, 2)
        val replacement = repo.replaceSessionExercise(added, cable)
        assertTrue(repo.pendingWarmups(added).first().isEmpty())
        assertTrue(repo.pendingWarmups(replacement).first().isEmpty())
        assertEquals(1, repo.loggedSets(added).first().size)
    }

    @Test
    fun warmupConsumptionIsAtomicAndCannotReplayOrChangeWorkingTotals() = runTest {
        previousBench()
        val row = firstExerciseOf(repo.startSession(premadeTemplateId("Push Day A"), null))
        val queue = repo.pendingWarmups(row.id).first()
        assertEquals(2, queue.size)
        val second = queue.last()
        val sql = db.openHelper.writableDatabase
        sql.execSQL("CREATE TRIGGER ignore_set BEFORE INSERT ON LoggedSet BEGIN SELECT RAISE(IGNORE); END")
        assertTrue(runCatching { repo.logPendingWarmup(second) }.exceptionOrNull() is SessionValidationException)
        assertEquals(queue, repo.pendingWarmups(row.id).first())
        assertNull(repo.settingsStore.settings.first().restEndsAt)
        sql.execSQL("DROP TRIGGER ignore_set")
        val logged = repo.logPendingWarmup(second)
        assertEquals(listOf(queue.first()), repo.pendingWarmups(row.id).first())
        assertTrue(runCatching { repo.logPendingWarmup(second) }.exceptionOrNull() is SessionValidationException)
        assertEquals(logged, repo.loggedSets(row.id).first().single().id)
        repo.deleteSet(logged)
        assertEquals(listOf(queue.first()), repo.pendingWarmups(row.id).first())
        val work = repo.logSet(row.id, SetType.WORKING, 90.0, 8, 2)
        assertEquals(1, repo.loggedSets(row.id).first().single().workingIndex)
        repo.finishSession(row.sessionId)
        assertTrue(repo.pendingWarmups(row.id).first().isEmpty())
        val finished = repo.finishedWorkout(row.sessionId).first()!!
        assertEquals(720.0, workoutSummaryTotals(finished.exercises).volumeKg, 0.0)
        assertEquals(setOf(work), prSetIds(listOf(finished)))
    }

    @Test
    fun warmupPreviewRejectsInterveningEditsAndManualLogsAndInvalidValues() = runTest {
        previousBench()
        val row = firstExerciseOf(repo.startSession(premadeTemplateId("Push Day A"), null))
        val before = repo.pendingWarmups(row.id).first()
        assertEquals(2, before.size)
        val ramp = listOf(WarmupStep(30.0, 8))
        repo.editPendingWarmup(before.first(), WarmupStep(25.0, 9))
        val edited = repo.pendingWarmups(row.id).first()
        assertTrue(runCatching { repo.applyWarmups(row, null, before, emptyList(), ramp) }.isFailure)
        assertTrue(runCatching { repo.logPendingWarmup(before.first()) }.isFailure)
        assertTrue(runCatching { repo.editPendingWarmup(edited.last(), WarmupStep(1.0, 101)) }.isFailure)
        assertTrue(runCatching { repo.applyWarmups(row, null, edited, emptyList(), emptyList()) }.isFailure)
        assertTrue(runCatching {
            repo.applyWarmups(row, null, edited, emptyList(), ramp + WarmupStep(Double.NaN, 5))
        }.isFailure)
        repo.logSet(row.id, SetType.WARMUP, 15.0, 9, 1)
        assertTrue(runCatching { repo.applyWarmups(row, null, edited, emptyList(), ramp) }.isFailure)
        assertEquals(edited, repo.pendingWarmups(row.id).first())
        val logged = repo.loggedSets(row.id).first()
        val deadline = repo.settingsStore.settings.first().restEndsAt
        repo.applyWarmups(row, null, edited, logged, ramp)
        assertEquals(30.0, repo.pendingWarmups(row.id).first().single().weightKg, 0.0)
        assertEquals(logged, repo.loggedSets(row.id).first())
        assertEquals(deadline, repo.settingsStore.settings.first().restEndsAt)
        assertFalse(repo.session(row.sessionId)!!.structureDirty)
    }

    @Test
    fun warmupsReplaceOnlyTheChosenSideAndBlockIncompatibleLogs() = runTest {
        val template = premadeTemplateId("Push Day A")
        val bench = seededId("exercise", "Bench Press")
        repo.saveExercisePreferences(bench, null, null, null, true)
        val previous = firstExerciseOf(repo.startSession(template, null))
        repo.logSet(previous.id, SetType.WARMUP, 12.0, 8, 1, SetSide.LEFT)
        repo.logSet(previous.id, SetType.WARMUP, 14.0, 6, 3, SetSide.RIGHT)
        repo.logSet(previous.id, SetType.WORKING, 25.0, 8, 1, SetSide.LEFT)
        repo.finishSession(previous.sessionId)
        val row = firstExerciseOf(repo.startSession(template, null))
        val before = repo.pendingWarmups(row.id).first()
        assertEquals(listOf(SetSide.LEFT, SetSide.RIGHT), before.map { it.side })
        repo.applyWarmups(row, SetSide.LEFT, before, emptyList(), listOf(WarmupStep(10.0, 8)))
        val after = repo.pendingWarmups(row.id).first()
        assertEquals(before.last(), after.single { it.side == SetSide.RIGHT })
        assertEquals(10.0, after.single { it.side == SetSide.LEFT }.weightKg, 0.0)
        repo.saveExercisePreferences(bench, null, null, null, false)
        assertTrue(runCatching { repo.logPendingWarmup(after.first()) }.exceptionOrNull() is SessionValidationException)
        assertTrue(repo.loggedSets(row.id).first().isEmpty())
        repo.skipPendingWarmup(after.first())
        repo.applyWarmups(row, null, listOf(after.last()), emptyList(), listOf(WarmupStep(8.0, 5)))
        assertNull(repo.pendingWarmups(row.id).first().single().side)
    }

    @Test
    fun startCopiesTheTemplateIntoSessionSnapshots() = runTest {
        val pushId = premadeTemplateId("Push Day A")

        val sessionId = repo.startSession(pushId, null)

        val session = repo.session(sessionId)!!
        assertEquals(WorkoutStatus.ACTIVE, session.status)
        assertEquals(pushId, session.templateIdSnapshot)
        assertEquals("Push Day A", session.templateNameSnapshot)

        val exercises = repo.sessionExercises(sessionId).first()
        assertEquals(
            listOf("Bench Press", "Incline Dumbbell Press", "Cable Fly"),
            exercises.map { it.exerciseNameSnapshot },
        )
        assertEquals(listOf(1, 2, 3), exercises.map { it.position })
        assertEquals(listOf(3, 3, 3), exercises.map { it.workingSets })
        assertEquals(listOf(6, 8, 10), exercises.map { it.repMin })
        assertEquals(listOf(8, 10, 12), exercises.map { it.repMax })
    }

    @Test
    fun reorderedSessionKeepsSetsRestAndTemplateAcrossReloadAndFinish() = runTest {
        val fixture = InstrumentationRegistry.getInstrumentation().context.assets
            .open("phase5-bench-session.json").bufferedReader().use { JSONObject(it.readText()) }
        val templateId = fixture.getString("templateIdSnapshot")
        val templateBefore = db.dao().templateExercisesFor(templateId)
        val sessionId = repo.startSession(templateId, null)
        val original = repo.sessionExercises(sessionId).first()
        val capturedSets = fixture.getJSONArray("exercises").getJSONObject(0).getJSONArray("sets")
        for (index in 0 until capturedSets.length()) {
            val set = capturedSets.getJSONObject(index)
            repo.logSet(original[0].id, SetType.valueOf(set.getString("setType")),
                set.getDouble("weightKg"), set.getInt("reps"), set.getInt("rir"))
        }
        val setsBefore = db.dao().allSets()
        val restBefore = repo.settingsStore.settings.first().restEndsAt
        assertNotNull(restBefore)

        repo.reorderSessionExercises(sessionId, listOf(original[2].id, original[0].id, original[1].id))

        val reopened = BuhatRepository(db, repo.settingsStore, repo.profileStore)
        val restored = reopened.sessionExercises(sessionId).first()
        assertEquals(listOf("Cable Fly", "Bench Press", "Incline Dumbbell Press"),
            restored.map { it.exerciseNameSnapshot })
        assertEquals(listOf(1, 2, 3), restored.map { it.position })
        assertEquals(listOf(original[2].copy(position = 1), original[0].copy(position = 2),
            original[1].copy(position = 3)), restored)
        assertEquals(setsBefore, db.dao().allSets())
        assertEquals(restBefore, reopened.settingsStore.settings.first().restEndsAt)
        assertEquals(templateBefore, db.dao().templateExercisesFor(templateId))
        assertTrue(reopened.session(sessionId)!!.structureDirty)

        reopened.finishSession(sessionId)

        assertFalse(reopened.session(sessionId)!!.structureDirty)
        val finished = reopened.history().first().single()
        assertEquals(listOf("Cable Fly", "Bench Press", "Incline Dumbbell Press"),
            finished.exercises.map { it.exerciseNameSnapshot })
        assertEquals(listOf(100.0, 80.0, 80.0, 80.0), finished.exercises[1].sets.map { it.weightKg })
        assertEquals(listOf(20, 10, 9, 8), finished.exercises[1].sets.map { it.reps })
        assertTrue(finished.exercises[0].sets.isEmpty())
        assertTrue(finished.exercises[2].sets.isEmpty())
        assertEquals(templateBefore, db.dao().templateExercisesFor(templateId))
    }

    @Test
    fun reorderRejectsMissingDuplicateForeignAndExtraIdsWithoutWriting() = runTest {
        val previous = repo.startSession(premadeTemplateId("Push Day A"), null)
        val foreign = firstExerciseOf(previous)
        repo.logSet(foreign.id, SetType.WORKING, 80.0, 8, 2)
        repo.finishSession(previous)
        val sessionId = repo.startSession(premadeTemplateId("Push Day A"), null)
        val ids = repo.sessionExercises(sessionId).first().map { it.id }
        val before = db.dao().allSessionExercises()
        val invalidLists = listOf(
            emptyList(), ids.dropLast(1), listOf(ids[0], ids[0], ids[2]),
            listOf(ids[0], ids[1], foreign.id), ids + foreign.id, ids + ids[0],
        )
        for (invalid in invalidLists) {
            val error = runCatching { repo.reorderSessionExercises(sessionId, invalid) }.exceptionOrNull()
            assertTrue("Invalid order must be rejected: $invalid", error is SessionValidationException)
            assertEquals(before, db.dao().allSessionExercises())
        }
    }

    @Test
    fun reorderRejectsFinishedAndMissingSessionsWithoutWriting() = runTest {
        val sessionId = repo.startSession(premadeTemplateId("Push Day A"), null)
        repo.logSet(firstExerciseOf(sessionId).id, SetType.WORKING, 80.0, 8, 2)
        repo.finishSession(sessionId)
        val before = db.dao().allSessionExercises()
        val ids = before.map { it.id }.reversed()
        for (id in listOf(sessionId, "missing-session")) {
            val error = runCatching { repo.reorderSessionExercises(id, ids) }.exceptionOrNull()
            assertTrue("Inactive workout must be rejected", error is SessionValidationException)
            assertEquals(before, db.dao().allSessionExercises())
        }
    }

    @Test
    fun reorderRollsBackEveryPositionWhenAWriteFails() = runTest {
        val sessionId = repo.startSession(premadeTemplateId("Push Day A"), null)
        val before = repo.sessionExercises(sessionId).first()
        db.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER fail_reorder BEFORE UPDATE OF position ON SessionExercise " +
                "WHEN NEW.position = 2 BEGIN SELECT RAISE(ABORT, 'disk write failed'); END",
        )

        val error = runCatching {
            repo.reorderSessionExercises(sessionId, before.map { it.id }.reversed())
        }.exceptionOrNull()

        assertTrue(error is android.database.sqlite.SQLiteException)
        assertEquals(before, repo.sessionExercises(sessionId).first())
    }

    @Test
    fun finishWaitsForAnInFlightReorder() = runTest {
        val sessionId = repo.startSession(premadeTemplateId("Push Day A"), null)
        val original = repo.sessionExercises(sessionId).first()
        repo.logSet(original[0].id, SetType.WORKING, 80.0, 8, 2)
        val reordering = launch {
            repo.reorderSessionExercises(sessionId, listOf(original[2].id, original[0].id, original[1].id))
        }
        yield()

        repo.finishSession(sessionId)
        reordering.join()

        assertEquals(WorkoutStatus.FINISHED, repo.session(sessionId)!!.status)
        assertEquals(listOf("Cable Fly", "Bench Press", "Incline Dumbbell Press"),
            repo.history().first().single().exercises.map { it.exerciseNameSnapshot })
        assertNull(repo.settingsStore.settings.first().restEndsAt)
    }

    @Test
    fun editingTheTemplateAfterStartLeavesTheSessionAlone() = runTest {
        val bench = seededId("exercise", "Bench Press")
        val fly = seededId("exercise", "Cable Fly")
        val templateId = repo.saveTemplate(
            null,
            "Snapshot Test",
            listOf(
                TemplateExerciseDraft(bench, "Bench Press", 3, 6, 8, null),
                TemplateExerciseDraft(fly, "Cable Fly", 3, 10, 12, null),
            ),
        )
        val sessionId = repo.startSession(templateId, null)

        repo.saveTemplate(
            templateId,
            "Snapshot Test",
            listOf(TemplateExerciseDraft(fly, "Cable Fly", 5, 12, 15, 2)),
        )

        val exercises = repo.sessionExercises(sessionId).first()
        assertEquals(listOf("Bench Press", "Cable Fly"), exercises.map { it.exerciseNameSnapshot })
        assertEquals(listOf(3, 3), exercises.map { it.workingSets })
        assertEquals(listOf(6, 10), exercises.map { it.repMin })
    }

    @Test
    fun onlyOneSessionCanBeActiveAtATime() = runTest {
        val first = repo.startSession(premadeTemplateId("Push Day A"), null)

        val error = try {
            repo.startSession(premadeTemplateId("Pull Day A"), null)
            null
        } catch (e: ActiveSessionException) {
            e
        }

        assertEquals(first, error!!.sessionId)
        assertEquals(1, db.dao().activeSessionCount())
    }

    @Test
    fun loggingWarmupWorkingAndFailureKeepsTapOrderAndWorkingPositions() = runTest {
        val sessionId = repo.startSession(premadeTemplateId("Push Day A"), null)
        val bench = firstExerciseOf(sessionId)

        repo.logSet(bench.id, SetType.WARMUP, weightKg = 40.0, reps = 10, rir = 4)
        repo.logSet(bench.id, SetType.WORKING, weightKg = 80.0, reps = 8, rir = 2)
        repo.logSet(bench.id, SetType.FAILURE, weightKg = 80.0, reps = 6, rir = 0)

        val sets = repo.loggedSets(bench.id).first()
        assertEquals(listOf(40.0, 80.0, 80.0), sets.map { it.weightKg })
        assertEquals(listOf(10, 8, 6), sets.map { it.reps })
        // Warmups are not numbered; working and failure share the 1..N sequence.
        assertEquals(listOf(null, 1, 2), sets.map { it.workingIndex })
        assertFalse(repo.session(sessionId)!!.structureDirty)
    }

    @Test
    fun loggedSidesAreStoredInCompletionOrderAndRestStartsAfterEach() = runTest {
        val sessionId = repo.startSession(premadeTemplateId("Push Day A"), null)
        val bench = firstExerciseOf(sessionId)

        repo.logSet(bench.id, SetType.WORKING, weightKg = 40.0, reps = 8, rir = 2, side = SetSide.LEFT)
        val afterLeft = repo.settingsStore.settings.first().restEndsAt
        assertNotNull(afterLeft)
        assertTrue(afterLeft!! > System.currentTimeMillis())

        repo.logSet(bench.id, SetType.WORKING, weightKg = 20.0, reps = 8, rir = 2, side = SetSide.RIGHT)
        val afterRight = repo.settingsStore.settings.first().restEndsAt
        assertNotNull(afterRight)
        assertTrue(afterRight!! > afterLeft)

        val sets = repo.loggedSets(bench.id).first()
        assertEquals(listOf(SetSide.LEFT, SetSide.RIGHT), sets.map { it.side })
        assertEquals(listOf(1, 2), sets.map { it.workingIndex })
        assertEquals(listOf(40.0, 20.0), sets.map { it.weightKg })
    }

    @Test
    fun correctingASideKeepsTheWorkingIndex() = runTest {
        val sessionId = repo.startSession(premadeTemplateId("Push Day A"), null)
        val bench = firstExerciseOf(sessionId)
        repo.logSet(bench.id, SetType.WORKING, weightKg = 40.0, reps = 8, rir = 2, side = SetSide.LEFT)
        repo.logSet(bench.id, SetType.WORKING, weightKg = 20.0, reps = 8, rir = 2, side = SetSide.LEFT)
        val first = repo.loggedSets(bench.id).first().first()

        repo.updateSet(first.id, SetType.WORKING, weightKg = 40.0, reps = 8, rir = 2, side = SetSide.RIGHT)

        val sets = repo.loggedSets(bench.id).first()
        assertEquals(listOf(SetSide.RIGHT, SetSide.LEFT), sets.map { it.side })
        assertEquals(listOf(1, 2), sets.map { it.workingIndex })
    }

    @Test
    fun logSetRejectsOutOfRangeValues() = runTest {
        val sessionId = repo.startSession(premadeTemplateId("Push Day A"), null)
        val bench = firstExerciseOf(sessionId)

        val error = try {
            repo.logSet(bench.id, SetType.WORKING, weightKg = 1000.5, reps = 8, rir = 2)
            null
        } catch (e: SessionValidationException) {
            e.message
        }

        assertEquals("Weight must be 0 to 1000 kg.", error)
        assertTrue(repo.loggedSets(bench.id).first().isEmpty())
    }

    @Test
    fun logSetRejectsANonFiniteWeightBeforeStoringTheSetOrStartingARest() = runTest {
        val sessionId = repo.startSession(premadeTemplateId("Push Day A"), null)
        val bench = firstExerciseOf(sessionId)

        val error = try {
            repo.logSet(bench.id, SetType.WORKING, weightKg = Double.NaN, reps = 8, rir = 2)
            null
        } catch (e: SessionValidationException) {
            e.message
        }

        assertEquals("Weight must be 0 to 1000 kg.", error)
        assertTrue(repo.loggedSets(bench.id).first().isEmpty())
        assertTrue(db.dao().allSets().isEmpty())
        assertNull(repo.settingsStore.settings.first().restEndsAt)
    }

    @Test
    fun finishingWritesAFinishedSessionAndClearsTheActiveOne() = runTest {
        val sessionId = repo.startSession(premadeTemplateId("Push Day A"), null)
        val bench = firstExerciseOf(sessionId)
        repo.logSet(bench.id, SetType.WORKING, weightKg = 80.0, reps = 8, rir = 2)

        repo.finishSession(sessionId)

        assertNull(repo.activeSession().first())
        val finished = repo.session(sessionId)!!
        assertEquals(WorkoutStatus.FINISHED, finished.status)
        assertNotNull(finished.finishedAt)
    }

    @Test
    fun finishingWithOnlyWarmupsIsRefused() = runTest {
        val sessionId = repo.startSession(premadeTemplateId("Push Day A"), null)
        val bench = firstExerciseOf(sessionId)
        repo.logSet(bench.id, SetType.WARMUP, weightKg = 40.0, reps = 10, rir = 4)

        val error = try {
            repo.finishSession(sessionId)
            null
        } catch (e: NoWorkingSetsException) {
            e
        }

        assertNotNull(error)
        assertEquals(WorkoutStatus.ACTIVE, repo.session(sessionId)!!.status)
    }

    @Test
    fun discardingRemovesTheSessionExercisesAndSets() = runTest {
        val sessionId = repo.startSession(premadeTemplateId("Push Day A"), null)
        val bench = firstExerciseOf(sessionId)
        repo.logSet(bench.id, SetType.WORKING, weightKg = 80.0, reps = 8, rir = 2)

        repo.discardSession(sessionId)

        assertNull(repo.session(sessionId))
        assertTrue(repo.sessionExercises(sessionId).first().isEmpty())
        assertTrue(repo.loggedSets(bench.id).first().isEmpty())
    }

    @Test
    fun aFreshRepositoryStillSeesTheActiveSessionAndItsSets() = runTest {
        val sessionId = repo.startSession(premadeTemplateId("Push Day A"), null)
        val bench = firstExerciseOf(sessionId)
        repo.logSet(bench.id, SetType.WORKING, weightKg = 80.0, reps = 8, rir = 2)

        // Same database, new repository: what process death and relaunch observes.
        val reopened = BuhatRepository(db, repo.settingsStore, repo.profileStore)

        assertEquals(sessionId, reopened.activeSession().first()!!.id)
        val sets = reopened.loggedSets(bench.id).first()
        assertEquals(1, sets.size)
        assertEquals(80.0, sets.single().weightKg, 0.0)
        assertEquals(8, sets.single().reps)
        assertEquals(1, sets.single().workingIndex)
    }

    @Test
    fun historyCarriesFinishedSessionsOnlyGroupedWithTheirSets() = runTest {
        val benchExerciseId = seededId("exercise", "Bench Press")
        val finished = repo.startSession(premadeTemplateId("Push Day A"), null)
        val firstBench = firstExerciseOf(finished)
        repo.logSet(firstBench.id, SetType.WARMUP, weightKg = 40.0, reps = 10, rir = 4)
        repo.logSet(firstBench.id, SetType.WORKING, weightKg = 80.0, reps = 10, rir = 2)
        repo.finishSession(finished)

        val active = repo.startSession(premadeTemplateId("Push Day A"), null)
        repo.logSet(firstExerciseOf(active).id, SetType.WORKING, weightKg = 90.0, reps = 5, rir = 1)

        val history = repo.historyForExercise(benchExerciseId).first()

        assertEquals(1, history.size)
        val session = history.single()
        assertEquals(finished, session.id)
        assertEquals(premadeTemplateId("Push Day A"), session.templateIdSnapshot)
        assertEquals("Push Day A", session.templateNameSnapshot)
        assertEquals(listOf(benchExerciseId), session.exercises.map { it.exerciseId })
        // Warmups are stored but never feed progression.
        assertEquals(
            listOf(SetType.WARMUP, SetType.WORKING),
            session.exercises.single().sets.map { it.setType },
        )
    }

    @Test
    fun addingAnExerciseAppendsItAndMarksTheSessionDirty() = runTest {
        val sessionId = repo.startSession(premadeTemplateId("Push Day A"), null)

        val addedId = repo.addSessionExercise(
            sessionId = sessionId,
            exerciseId = seededId("exercise", "Seated Cable Row"),
            workingSets = 4,
            repMin = 6,
            repMax = 8,
            targetRir = 1,
        )

        val rows = repo.sessionExercises(sessionId).first()
        assertEquals(4, rows.size)
        val added = rows.single { it.id == addedId }
        assertEquals("Seated Cable Row", added.exerciseNameSnapshot)
        assertEquals(4, added.position)
        assertEquals(4, added.workingSets)
        assertEquals(6, added.repMin)
        assertEquals(8, added.repMax)
        assertEquals(1, added.targetRir)
        assertTrue(repo.session(sessionId)!!.structureDirty)

        val reopened = BuhatRepository(db, repo.settingsStore, repo.profileStore)
        assertTrue(reopened.session(sessionId)!!.structureDirty)
        assertEquals(added, reopened.sessionExercises(sessionId).first().single { it.id == addedId })
    }

    @Test
    fun editingPrescriptionsKeepsLoggedSetsAndWorkingIndices() = runTest {
        val sessionId = repo.startSession(premadeTemplateId("Push Day A"), null)
        val bench = firstExerciseOf(sessionId)
        repo.logSet(bench.id, SetType.WORKING, 80.0, 8, 2)
        repo.logSet(bench.id, SetType.WORKING, 80.0, 7, 2)
        val setsBefore = repo.loggedSets(bench.id).first()

        repo.editSessionExercise(bench.id, workingSets = 4, repMin = 8, repMax = 10, targetRir = 1)

        val edited = repo.sessionExercises(sessionId).first().first()
        assertEquals(listOf(4, 8, 10, 1), listOf(edited.workingSets, edited.repMin, edited.repMax, edited.targetRir))
        assertEquals(setsBefore, repo.loggedSets(bench.id).first())
        assertTrue(repo.session(sessionId)!!.structureDirty)

        val error = runCatching { repo.editSessionExercise(bench.id, 0, 6, 8, null) }.exceptionOrNull()
        assertEquals("Sets must be 1 to 10.", error?.message)
        assertEquals(edited, repo.sessionExercises(sessionId).first().first())
    }

    @Test
    fun removingAnUnloggedExerciseRenumbersPositionsAndRejectsLoggedRows() = runTest {
        val sessionId = repo.startSession(premadeTemplateId("Push Day A"), null)
        val incline = repo.sessionExercises(sessionId).first().single {
            it.exerciseNameSnapshot == "Incline Dumbbell Press"
        }

        repo.removeSessionExercise(incline.id)

        val remaining = repo.sessionExercises(sessionId).first()
        assertEquals(listOf("Bench Press", "Cable Fly"), remaining.map { it.exerciseNameSnapshot })
        assertEquals(listOf(1, 2), remaining.map { it.position })
        assertTrue(repo.session(sessionId)!!.structureDirty)

        val bench = remaining.first()
        repo.logSet(bench.id, SetType.WARMUP, 40.0, 10, 4)
        val error = runCatching { repo.removeSessionExercise(bench.id) }.exceptionOrNull()
        assertTrue(error is SessionValidationException)
        assertEquals("An exercise with logged sets cannot be removed.", error?.message)
        assertEquals(remaining, repo.sessionExercises(sessionId).first())
    }

    @Test
    fun removingAReplacedOriginalClearsTheDanglingLink() = runTest {
        val sessionId = repo.startSession(premadeTemplateId("Push Day A"), null)
        val bench = firstExerciseOf(sessionId)
        val benchSet = repo.logSet(bench.id, SetType.WORKING, 80.0, 8, 2)
        val replacementId = repo.replaceSessionExercise(bench.id, seededId("exercise", "Seated Cable Row"))
        repo.deleteSet(benchSet)

        repo.removeSessionExercise(bench.id)

        val rows = repo.sessionExercises(sessionId).first()
        assertEquals(
            listOf("Seated Cable Row", "Incline Dumbbell Press", "Cable Fly"),
            rows.map { it.exerciseNameSnapshot },
        )
        assertEquals(listOf(1, 2, 3), rows.map { it.position })
        assertEquals(replacementId, rows.first().id)
        assertNull(rows.first().replacesSessionExerciseId)
    }

    @Test
    fun workoutNoteValidatesBeforeChangingOnlyItsOccurrence() = runTest {
        val session = repo.startSession(premadeTemplateId("Push Day A"), null)
        val (bench, incline) = repo.sessionExercises(session).first()
        repo.saveExercisePreferences(bench.exerciseId, null, null, "Keep elbows tucked", false)
        repo.saveSessionExerciseNote(incline.id, "Lowered the bench")
        val atLimit = "n".repeat(2000)
        repo.saveSessionExerciseNote(bench.id, atLimit)
        assertEquals(atLimit, firstExerciseOf(session).note)
        assertTrue(runCatching { repo.saveSessionExerciseNote(bench.id, atLimit + "n") }
            .exceptionOrNull() is SessionValidationException)
        assertEquals(atLimit, firstExerciseOf(session).note)
        repo.saveSessionExerciseNote(bench.id, " \n\t")
        assertNull(firstExerciseOf(session).note)
        assertEquals("Lowered the bench", db.dao().sessionExerciseById(incline.id)!!.note)
        assertEquals("Keep elbows tucked", repo.exercise(bench.exerciseId)!!.note)
        assertFalse(repo.session(session)!!.structureDirty)
        repo.editSessionExercise(incline.id, 3, 6, 10, 2)
        repo.reorderSessionExercises(session, repo.sessionExercises(session).first().map { it.id }.reversed())
        assertEquals("Lowered the bench", db.dao().sessionExerciseById(incline.id)!!.note)
    }

    @Test
    fun finishSerializesWithNoteSaveAndRejectsLateChanges() = runTest {
        val template = premadeTemplateId("Push Day A")
        val session = repo.startSession(template, null)
        val bench = firstExerciseOf(session)
        repo.logSet(bench.id, SetType.WORKING, 80.0, 8, 2)
        val save = launch { repo.saveSessionExerciseNote(bench.id, "Last rep paused") }
        yield()
        repo.finishSession(session)
        save.join()
        assertTrue(runCatching { repo.saveSessionExerciseNote(bench.id, "Too late") }
            .exceptionOrNull() is SessionValidationException)
        assertEquals("Last rep paused", repo.finishedWorkout(session).first()!!.exercises.first().note)
        assertNull(firstExerciseOf(repo.startSession(template, null)).note)
    }

    @Test
    fun noteSaveRejectsARowWhoseExerciseChanged() = runTest {
        val session = repo.startSession(premadeTemplateId("Push Day A"), null)
        val bench = firstExerciseOf(session)
        repo.replaceSessionExercise(bench.id, seededId("exercise", "Seated Cable Row"))

        val error = runCatching {
            repo.saveSessionExerciseNote(bench.id, "Grip slipped", expectedExerciseId = bench.exerciseId)
        }.exceptionOrNull()
        assertTrue(error is SessionValidationException)
        assertNull(firstExerciseOf(session).note)
    }

    @Test
    fun staleNoteConfirmationCannotApplyToAReplacedRow() = runTest {
        val session = repo.startSession(premadeTemplateId("Push Day A"), null)
        val bench = firstExerciseOf(session)
        repo.saveSessionExerciseNote(bench.id, "Grip slipped")
        val stale = runCatching {
            repo.replaceSessionExercise(bench.id, seededId("exercise", "Seated Cable Row"))
        }.exceptionOrNull() as WorkoutNoteRemovalRequired
        repo.replaceSessionExercise(bench.id, seededId("exercise", "Seated Cable Row"), stale.note)

        val error = runCatching {
            repo.removeSessionExercise(bench.id, stale.note, expectedExerciseId = bench.exerciseId)
        }.exceptionOrNull()
        assertTrue(error is SessionValidationException)
        assertEquals("Seated Cable Row", firstExerciseOf(session).exerciseNameSnapshot)
    }

    @Test
    fun unconfirmedReplacementPreservesTheNotedOccurrence() = runTest {
        val session = repo.startSession(premadeTemplateId("Push Day A"), null)
        val bench = firstExerciseOf(session).copy(note = "Grip slipped today")
        db.dao().updateSessionExercise(bench)

        val rejected = runCatching {
            repo.replaceSessionExercise(bench.id, seededId("exercise", "Seated Cable Row"))
        }
        assertTrue("Replacement must ask before removing a workout note", rejected.isFailure)
        assertEquals(bench, firstExerciseOf(session))
        assertFalse(repo.session(session)!!.structureDirty)
    }

    @Test
    fun replacingAfterSetsInsertsALinkedRowAndKeepsOriginalSets() = runTest {
        val sessionId = repo.startSession(premadeTemplateId("Push Day A"), null)
        val bench = firstExerciseOf(sessionId)
        repo.saveSessionExerciseNote(bench.id, "Grip slipped")
        repo.logSet(bench.id, SetType.WORKING, 80.0, 8, 2)
        repo.logSet(bench.id, SetType.WORKING, 80.0, 7, 2)

        val replacementId = repo.replaceSessionExercise(bench.id, seededId("exercise", "Seated Cable Row"))

        val rows = repo.sessionExercises(sessionId).first()
        assertEquals(
            listOf("Bench Press", "Seated Cable Row", "Incline Dumbbell Press", "Cable Fly"),
            rows.map { it.exerciseNameSnapshot },
        )
        val replacement = rows.single { it.id == replacementId }
        assertEquals("Grip slipped", rows.first().note)
        assertNull(replacement.note)
        assertEquals(bench.id, replacement.replacesSessionExerciseId)
        assertEquals(listOf(1, 2, 3, 4), rows.map { it.position })
        assertEquals(2, repo.loggedSets(bench.id).first().size)
        assertTrue(repo.loggedSets(replacementId).first().isEmpty())
        assertTrue(repo.session(sessionId)!!.structureDirty)

        repo.logSet(replacementId, SetType.WORKING, 85.0, 6, 2)
        repo.logSet(replacementId, SetType.WORKING, 85.0, 5, 2)
        repo.finishSession(sessionId)

        val history = repo.history().first().single()
        assertEquals(
            listOf("Bench Press", "Seated Cable Row", "Incline Dumbbell Press", "Cable Fly"),
            history.exercises.map { it.exerciseNameSnapshot },
        )
        assertEquals(listOf(80.0, 80.0), history.exercises[0].sets.map { it.weightKg })
        assertEquals(listOf(85.0, 85.0), history.exercises[1].sets.map { it.weightKg })
    }

    @Test
    fun replacingBeforeAnySetsUpdatesTheRowInPlace() = runTest {
        val sessionId = repo.startSession(premadeTemplateId("Push Day A"), null)
        val bench = firstExerciseOf(sessionId)

        val replacementId = repo.replaceSessionExercise(bench.id, seededId("exercise", "Seated Cable Row"))

        assertEquals(bench.id, replacementId)
        val rows = repo.sessionExercises(sessionId).first()
        assertEquals(3, rows.size)
        val replaced = rows.first()
        assertEquals(bench.id, replaced.id)
        assertEquals("Seated Cable Row", replaced.exerciseNameSnapshot)
        assertNull(replaced.replacesSessionExerciseId)
        assertTrue(repo.session(sessionId)!!.structureDirty)
    }

    @Test
    fun structureOperationsRejectDuplicatesAndInactiveSessions() = runTest {
        val sessionId = repo.startSession(premadeTemplateId("Push Day A"), null)
        val rows = repo.sessionExercises(sessionId).first()
        val bench = rows.first()
        val incline = rows[1]

        val duplicateAdd = runCatching {
            repo.addSessionExercise(sessionId, seededId("exercise", "Bench Press"), 3, 6, 8, null)
        }.exceptionOrNull()
        assertEquals("That exercise is already in the workout.", duplicateAdd?.message)

        val duplicateReplace = runCatching { repo.replaceSessionExercise(bench.id, incline.exerciseId) }
            .exceptionOrNull()
        assertEquals("That exercise is already in the workout.", duplicateReplace?.message)

        repo.logSet(bench.id, SetType.WORKING, 80.0, 8, 2)
        repo.finishSession(sessionId)
        val before = db.dao().allSessionExercises()

        val operations = listOf<suspend () -> Unit>(
            { repo.addSessionExercise(sessionId, seededId("exercise", "Seated Cable Row"), 3, 8, 12, null) },
            { repo.editSessionExercise(bench.id, 4, 6, 8, null) },
            { repo.replaceSessionExercise(bench.id, seededId("exercise", "Seated Cable Row")) },
            { repo.removeSessionExercise(bench.id) },
        )
        for (operation in operations) {
            val error = runCatching { operation() }.exceptionOrNull()
            assertTrue("Inactive workout must be rejected", error is SessionValidationException)
            assertEquals(before, db.dao().allSessionExercises())
        }
    }

    @Test
    fun finishThisWorkoutOnlyLeavesTemplateAndOrderUnchanged() = runTest {
        val pushId = premadeTemplateId("Push Day A")
        val templateBefore = db.dao().templateExercisesFor(pushId)
        val templatesBefore = db.dao().allTemplates()
        val sessionId = repo.startSession(pushId, null)
        val rows = repo.sessionExercises(sessionId).first()
        repo.reorderSessionExercises(sessionId, listOf(rows[2].id, rows[0].id, rows[1].id))
        repo.editSessionExercise(rows[1].id, workingSets = 4, repMin = 6, repMax = 8, targetRir = 1)
        repo.logSet(rows[0].id, SetType.WORKING, 80.0, 8, 2)

        repo.finishSession(sessionId)

        val session = repo.session(sessionId)!!
        assertEquals(WorkoutStatus.FINISHED, session.status)
        assertFalse(session.structureDirty)
        assertEquals(templateBefore, db.dao().templateExercisesFor(pushId))
        assertEquals(templatesBefore, db.dao().allTemplates())
    }

    @Test
    fun finishUpdateTemplateReplacesTheCustomTemplate() = runTest {
        val bench = seededId("exercise", "Bench Press")
        val templateId = repo.saveTemplate(
            null,
            "My Split",
            listOf(
                TemplateExerciseDraft(bench, "Bench Press", 3, 6, 8, 2),
                TemplateExerciseDraft(seededId("exercise", "Seated Cable Row"), "Seated Cable Row", 4, 8, 12, null),
            ),
        )
        val sessionId = repo.startSession(templateId, null)
        val rows = repo.sessionExercises(sessionId).first()
        repo.removeSessionExercise(rows[1].id)
        repo.addSessionExercise(sessionId, seededId("exercise", "Cable Fly"), 5, 10, 15, 0)
        repo.reorderSessionExercises(sessionId, repo.sessionExercises(sessionId).first().map { it.id }.reversed())
        repo.logSet(rows[0].id, SetType.WORKING, 80.0, 8, 2)

        repo.finishSession(sessionId, updateTemplate = true)

        val template = db.dao().templateById(templateId)!!
        assertEquals("My Split", template.name)
        assertFalse(template.isPremade)
        val updated = db.dao().templateExerciseRowsFor(templateId)
        assertEquals(listOf("Cable Fly", "Bench Press"), updated.map { it.exerciseName })
        assertEquals(listOf(1, 2), updated.map { it.position })
        assertEquals(listOf(5, 3), updated.map { it.workingSets })
        assertEquals(listOf(10, 6), updated.map { it.repMin })
        assertEquals(listOf(15, 8), updated.map { it.repMax })
        assertEquals(listOf(0, 2), updated.map { it.targetRir })
        assertEquals(WorkoutStatus.FINISHED, repo.session(sessionId)!!.status)
    }

    @Test
    fun finishUpdateTemplateCopiesAPremadeWithAUniqueName() = runTest {
        val pushId = premadeTemplateId("Push Day A")
        val premadeBefore = db.dao().templateExercisesFor(pushId)

        val firstSession = repo.startSession(pushId, null)
        val firstBench = firstExerciseOf(firstSession)
        repo.editSessionExercise(firstBench.id, workingSets = 4, repMin = 6, repMax = 8, targetRir = 0)
        repo.logSet(firstBench.id, SetType.WORKING, 80.0, 8, 2)
        repo.finishSession(firstSession, updateTemplate = true)

        val copy = db.dao().allTemplates().single { it.name == "Push Day A (copy)" }
        assertFalse(copy.isPremade)
        assertEquals(premadeBefore, db.dao().templateExercisesFor(pushId))
        val copyRows = db.dao().templateExerciseRowsFor(copy.id)
        assertEquals(
            listOf("Bench Press", "Incline Dumbbell Press", "Cable Fly"),
            copyRows.map { it.exerciseName },
        )
        assertEquals(listOf(4, 3, 3), copyRows.map { it.workingSets })
        assertEquals(0, copyRows.first().targetRir)

        val secondSession = repo.startSession(pushId, null)
        val secondRows = repo.sessionExercises(secondSession).first()
        repo.logSet(secondRows.first().id, SetType.WORKING, 80.0, 8, 2)
        repo.removeSessionExercise(secondRows.last().id)
        repo.finishSession(secondSession, updateTemplate = true)

        val secondCopy = db.dao().allTemplates().single { it.name == "Push Day A (copy 2)" }
        assertEquals(
            listOf("Bench Press", "Incline Dumbbell Press"),
            db.dao().templateExerciseRowsFor(secondCopy.id).map { it.exerciseName },
        )
    }

    @Test
    fun finishUpdateTemplateRecreatesADeletedCustomTemplate() = runTest {
        val bench = seededId("exercise", "Bench Press")
        val templateId = repo.saveTemplate(
            null,
            "Deleted Soon",
            listOf(TemplateExerciseDraft(bench, "Bench Press", 3, 6, 8, null)),
        )
        val sessionId = repo.startSession(templateId, null)
        val row = firstExerciseOf(sessionId)
        repo.deleteTemplate(templateId)
        repo.editSessionExercise(row.id, workingSets = 5, repMin = 8, repMax = 10, targetRir = 1)
        repo.logSet(row.id, SetType.WORKING, 80.0, 8, 2)

        repo.finishSession(sessionId, updateTemplate = true)

        val recreated = db.dao().allTemplates().single { it.name == "Deleted Soon" }
        assertFalse(recreated.isPremade)
        val recreatedRow = db.dao().templateExerciseRowsFor(recreated.id).single()
        assertEquals(listOf(5, 8, 10, 1), listOf(recreatedRow.workingSets, recreatedRow.repMin, recreatedRow.repMax, recreatedRow.targetRir))
    }

    @Test
    fun finishUpdateTemplateUsesAUniqueNameWhenTheOldNameWasReused() = runTest {
        val bench = seededId("exercise", "Bench Press")
        val templateId = repo.saveTemplate(
            null,
            "Deleted Soon",
            listOf(TemplateExerciseDraft(bench, "Bench Press", 3, 6, 8, null)),
        )
        val sessionId = repo.startSession(templateId, null)
        val row = firstExerciseOf(sessionId)
        repo.deleteTemplate(templateId)
        val replacementId = repo.saveTemplate(
            null,
            "Deleted Soon",
            listOf(TemplateExerciseDraft(bench, "Bench Press", 1, 1, 1, null)),
        )
        repo.editSessionExercise(row.id, workingSets = 5, repMin = 8, repMax = 10, targetRir = 1)
        repo.logSet(row.id, SetType.WORKING, 80.0, 8, 2)

        repo.finishSession(sessionId, updateTemplate = true)

        val custom = db.dao().allTemplates().filter { !it.isPremade }
        assertEquals(listOf("Deleted Soon", "Deleted Soon (copy)"), custom.map { it.name })
        assertEquals(
            listOf(1, 1, 1, null),
            db.dao().templateExerciseRowsFor(replacementId)
                .map { listOf(it.workingSets, it.repMin, it.repMax, it.targetRir) }
                .single(),
        )
        val copy = custom.single { it.name == "Deleted Soon (copy)" }
        assertEquals(5, db.dao().templateExerciseRowsFor(copy.id).single().workingSets)
    }

    @Test
    fun finishUpdateTemplateExcludesReplacedRows() = runTest {
        val pushId = premadeTemplateId("Push Day A")
        val sessionId = repo.startSession(pushId, null)
        val bench = firstExerciseOf(sessionId)
        repo.logSet(bench.id, SetType.WORKING, 80.0, 8, 2)
        val replacementId = repo.replaceSessionExercise(bench.id, seededId("exercise", "Seated Cable Row"))
        repo.logSet(replacementId, SetType.WORKING, 85.0, 6, 2)

        repo.finishSession(sessionId, updateTemplate = true)

        val copy = db.dao().allTemplates().single { it.name == "Push Day A (copy)" }
        val rows = db.dao().templateExerciseRowsFor(copy.id)
        assertEquals(
            listOf("Seated Cable Row", "Incline Dumbbell Press", "Cable Fly"),
            rows.map { it.exerciseName },
        )
        assertEquals(listOf(1, 2, 3), rows.map { it.position })
    }

    @Test
    fun failedTemplateSaveBackLeavesTheWorkoutActive() = runTest {
        val pushId = premadeTemplateId("Push Day A")
        val templatesBefore = db.dao().allTemplates()
        val templateRowsBefore = db.dao().allTemplateExercises()
        val sessionId = repo.startSession(pushId, null)
        val bench = firstExerciseOf(sessionId)
        repo.editSessionExercise(bench.id, workingSets = 4, repMin = 6, repMax = 8, targetRir = null)
        repo.logSet(bench.id, SetType.WORKING, 80.0, 8, 2)
        db.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER fail_template_write BEFORE INSERT ON TemplateExercise " +
                "BEGIN SELECT RAISE(ABORT, 'disk write failed'); END",
        )

        val error = runCatching { repo.finishSession(sessionId, updateTemplate = true) }.exceptionOrNull()

        assertNotNull(error)
        val session = repo.session(sessionId)!!
        assertEquals(WorkoutStatus.ACTIVE, session.status)
        assertTrue(session.structureDirty)
        assertEquals(templatesBefore, db.dao().allTemplates())
        assertEquals(templateRowsBefore, db.dao().allTemplateExercises())

        db.openHelper.writableDatabase.execSQL("DROP TRIGGER fail_template_write")
        repo.finishSession(sessionId, updateTemplate = true)

        assertEquals(WorkoutStatus.FINISHED, repo.session(sessionId)!!.status)
        val copy = db.dao().allTemplates().single { it.name == "Push Day A (copy)" }
        assertEquals(4, db.dao().templateExercisesFor(copy.id).first().workingSets)
    }

    @Test
    fun finishingWithoutStructureChangesDoesNotTouchTheTemplate() = runTest {
        val pushId = premadeTemplateId("Push Day A")
        val templatesBefore = db.dao().allTemplates()
        val rowsBefore = db.dao().allTemplateExercises()
        val sessionId = repo.startSession(pushId, null)
        repo.logSet(firstExerciseOf(sessionId).id, SetType.WORKING, 80.0, 8, 2)

        repo.finishSession(sessionId)

        assertEquals(templatesBefore, db.dao().allTemplates())
        assertEquals(rowsBefore, db.dao().allTemplateExercises())
        assertFalse(repo.session(sessionId)!!.structureDirty)
    }

    @Test
    fun finishingTwiceDoesNotCopyTheTemplateAgain() = runTest {
        val sessionId = repo.startSession(premadeTemplateId("Push Day A"), null)
        val bench = firstExerciseOf(sessionId)
        repo.editSessionExercise(bench.id, workingSets = 4, repMin = 6, repMax = 8, targetRir = null)
        repo.logSet(bench.id, SetType.WORKING, 80.0, 8, 2)

        repo.finishSession(sessionId, updateTemplate = true)
        repo.finishSession(sessionId, updateTemplate = true)

        assertEquals(
            listOf("Push Day A (copy)"),
            db.dao().allTemplates().filter { !it.isPremade }.map { it.name },
        )
        assertEquals(WorkoutStatus.FINISHED, repo.session(sessionId)!!.status)
    }

    @Test
    fun savedGymsValidateNamesAndOrderByLastWorkoutStart() = runTest {
        val north = repo.createGym("  North ")
        val south = repo.createGym("South")
        for (name in listOf(" ", " unASSIGNED ", "NORTH", "x".repeat(201))) {
            assertTrue(runCatching { repo.createGym(name) }.exceptionOrNull() is SessionValidationException)
        }
        assertEquals(listOf("North", "South"), repo.observeGyms().first().map { it.name })
        val template = premadeTemplateId("Push Day A")
        val first = repo.startSession(template, north)
        repo.logSet(firstExerciseOf(first).id, SetType.WORKING, 80.0, 10, 2)
        repo.finishSession(first)
        db.dao().updateSession(repo.session(first)!!.copy(startedAt = 1L))
        val second = repo.startSession(template, south)
        assertEquals(south, repo.activeSession().first()!!.gymId)
        assertEquals(listOf(south, north), repo.observeGyms().first().map { it.id })
        repo.discardSession(second)
        assertEquals(listOf(north, south), repo.observeGyms().first().map { it.id })
    }

    @Test
    fun replacementRechecksSessionAndGymAndRollsBackIgnoredExerciseInsert() = runTest {
        val template = premadeTemplateId("Push Day A")
        val north = repo.createGym("North")
        val id = repo.startSession(template, north)
        val bench = firstExerciseOf(id)
        val setId = repo.logSet(bench.id, SetType.WORKING, 80.0, 10, 2)
        val rest = repo.settingsStore.settings.first().restEndsAt
        assertNotNull(rest)
        suspend fun rejected(activeId: String, gymId: String?) {
            val failure = runCatching { repo.startSession(template, gymId, replaceSessionId = activeId) }.exceptionOrNull()
            assertTrue(failure is SessionValidationException)
            assertEquals(id, repo.activeSession().first()!!.id)
            assertEquals(setId, repo.loggedSets(bench.id).first().single().id)
            assertEquals(rest, repo.settingsStore.settings.first().restEndsAt)
        }
        rejected("stale", north)
        rejected(id, "missing")
        db.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER skip_row BEFORE INSERT ON SessionExercise WHEN NEW.position = 2 BEGIN SELECT RAISE(IGNORE); END",
        )
        rejected(id, null)
        db.openHelper.writableDatabase.execSQL("DROP TRIGGER skip_row")
        val newId = repo.startSession(template, null, replaceSessionId = id)
        assertNull(repo.session(id))
        assertEquals(newId, repo.activeSession().first()!!.id)
        assertNull(repo.activeSession().first()!!.gymId)
        assertNull(repo.settingsStore.settings.first().restEndsAt)
        assertTrue(runCatching { repo.startSession(template, north, replaceSessionId = id) }.isFailure)
        assertEquals(newId, repo.activeSession().first()!!.id)
    }

    @Test
    fun failedReplacementCommitKeepsTheRestDeadline() = runTest {
        // Fail only at the SQLite commit boundary, after every replacement insert succeeded.
        var replacing = false
        val builder = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), BuhatDatabase::class.java)
        db.close()
        db = builder.openHelperFactory { config ->
            val helper = FrameworkSQLiteOpenHelperFactory().create(config)
            object : SupportSQLiteOpenHelper by helper {
                override val writableDatabase: SupportSQLiteDatabase
                    get() {
                        val sql = helper.writableDatabase
                        return object : SupportSQLiteDatabase by sql {
                            override fun setTransactionSuccessful() {
                                if (replacing && runBlocking { repo.settingsStore.settings.first().restEndsAt } == null) {
                                    replacing = false
                                    throw SQLiteFullException()
                                }
                                sql.setTransactionSuccessful()
                            }
                        }
                    }
            }
        }.build()
        repo.settingsStore.clearAll()
        repo = BuhatRepository(db, repo.settingsStore, repo.profileStore)
        repo.seedIfNeeded()
        val template = premadeTemplateId("Push Day A")
        val id = repo.startSession(template, null)
        repo.logSet(firstExerciseOf(id).id, SetType.WORKING, 80.0, 10, 2)
        val rest = requireNotNull(repo.settingsStore.settings.first().restEndsAt)
        replacing = true
        val failure = runCatching { repo.startSession(template, null, replaceSessionId = id) }.exceptionOrNull()
        assertTrue(failure is SQLiteFullException)
        assertEquals(rest, repo.settingsStore.settings.first().restEndsAt)
        assertEquals(id, repo.activeSession().first()!!.id)
    }

    @Test
    fun anyWorkoutBreaksTiedCandidateTimesByNewestSessionId() = runTest {
        val bench = seededId("exercise", "Bench Press")
        val push = premadeTemplateId("Push Day A")
        val other = repo.saveTemplate(null, "Bench", listOf(TemplateExerciseDraft(bench, "Bench", 3, 6, 10)))
        val ids = listOf(push, other).map { template ->
            val id = repo.startSession(template, null)
            repo.logSet(firstExerciseOf(id).id, SetType.WORKING, 80.0, 10, 2)
            repo.finishSession(id)
            db.dao().updateSession(repo.session(id)!!.copy(startedAt = 1_000, finishedAt = 2_000))
            id
        }
        val template = repo.session(ids.min())!!.templateIdSnapshot
        val rows = repo.latestHistoryForExercise(bench, template, null).first()
        assertEquals(ids.max(), sourceSessionFor(rows, bench, PreviousSetSource.ANY_WORKOUT, template)!!.id)
    }

    @Test
    fun gymHistoryKeepsBothSourcesAndFallsBackOnlyAtThatGym() = runTest {
        val bench = seededId("exercise", "Bench Press")
        val push = premadeTemplateId("Push Day A")
        val other = repo.saveTemplate(null, "Bench", listOf(TemplateExerciseDraft(bench, "Bench", 3, 6, 10)))
        val north = repo.createGym("North")
        val south = repo.createGym("South")
        suspend fun finish(template: String, gym: String?, weight: Double, time: Long) {
            val id = repo.startSession(template, gym)
            repo.logSet(firstExerciseOf(id).id, SetType.WORKING, weight, 10, 2)
            repo.finishSession(id)
            db.dao().updateSession(repo.session(id)!!.copy(startedAt = time - 1, finishedAt = time))
        }
        finish(push, north, 80.0, 1_000)
        finish(other, north, 70.0, 2_000)
        finish(push, south, 100.0, 3_000)
        finish(push, null, 110.0, 4_000)

        val rows = repo.latestHistoryForExercise(bench, push, north).first()
        val same = sourceSetForPosition(rows, bench, 1, PreviousSetSource.SAME_TEMPLATE, push)
        val target = nextTarget(same, 6, 10)
        // North reached 10 reps: 80 + 2.5 kg, restart at 6.
        assertEquals(82.5, target.weightKg!!, 0.0)
        assertEquals(6, target.reps)
        assertEquals(70.0, sourceSetForPosition(rows, bench, 1, PreviousSetSource.ANY_WORKOUT, push)!!.weightKg, 0.0)
        val fallback = repo.latestHistoryForExercise(bench, "unused", north).first()
        assertEquals(70.0, sourceSetForPosition(fallback, bench, 1, PreviousSetSource.SAME_TEMPLATE, "unused")!!.weightKg, 0.0)
        assertEquals(listOf(north, north), rows.map { it.gymId })
        assertTrue(repo.latestHistoryForExercise(bench, push, repo.createGym("West")).first().isEmpty())
        assertEquals(listOf(north, north, south, null), repo.historyForExercise(bench).first().map { it.gymId })
    }

    @Test
    fun boundedHistoryFeedsBothProgressionSources() = runTest {
        val bench = seededId("exercise", "Bench Press")
        val pushId = premadeTemplateId("Push Day A")
        val benchOnlyId = repo.saveTemplate(
            null,
            "Bench Only",
            listOf(TemplateExerciseDraft(bench, "Bench Press", 3, 6, 8, null)),
        )

        suspend fun finish(templateId: String, weightKg: Double, finishedAt: Long): String {
            val sessionId = repo.startSession(templateId, null)
            val benchRow = firstExerciseOf(sessionId)
            repo.logSet(benchRow.id, SetType.WORKING, weightKg = weightKg, reps = 8, rir = 2)
            repo.finishSession(sessionId)
            // Explicit timestamps keep the ordering independent of the wall clock.
            db.dao().updateSession(
                repo.session(sessionId)!!.copy(startedAt = finishedAt - 1_000, finishedAt = finishedAt),
            )
            return sessionId
        }

        val oldest = finish(pushId, weightKg = 80.0, finishedAt = 1_000)
        val middle = finish(pushId, weightKg = 85.0, finishedAt = 2_000)
        val newest = finish(benchOnlyId, weightKg = 90.0, finishedAt = 3_000)

        val history = repo.latestHistoryForExercise(bench, pushId, null).first()

        assertEquals(listOf(middle, newest), history.map { it.id })
        assertTrue(oldest !in history.map { it.id })
        assertEquals(
            85.0,
            sourceSetForPosition(history, bench, 1, PreviousSetSource.SAME_TEMPLATE, pushId)!!.weightKg,
            0.0,
        )
        assertEquals(
            90.0,
            sourceSetForPosition(history, bench, 1, PreviousSetSource.ANY_WORKOUT, pushId)!!.weightKg,
            0.0,
        )
    }
}

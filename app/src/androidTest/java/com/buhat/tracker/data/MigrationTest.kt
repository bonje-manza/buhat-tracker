package com.buhat.tracker.data

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.buhat.tracker.AppContainer
import com.buhat.tracker.data.local.BuhatDatabase
import java.io.File
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MigrationTest {

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        BuhatDatabase::class.java,
    )

    private val databaseNames = mutableListOf<String>()

    @After
    fun tearDown() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        databaseNames.forEach { context.deleteDatabase(it) }
    }

    private fun newDatabaseName(): String =
        "migration-${UUID.randomUUID()}.db".also { databaseNames += it }

    private fun SupportSQLiteDatabase.count(table: String): Int =
        query("SELECT COUNT(*) FROM $table").use { cursor ->
            cursor.moveToFirst()
            cursor.getInt(0)
        }

    private fun SupportSQLiteDatabase.singleString(sql: String): String? =
        query(sql).use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }

    private fun SupportSQLiteDatabase.indexNames(): Set<String> =
        query("SELECT name FROM sqlite_master WHERE type = 'index'").use { cursor ->
            buildSet {
                while (cursor.moveToNext()) add(cursor.getString(0))
            }
        }

    @Test
    fun migrate1To2KeepsRowsAndAddsTheHistoryIndexes() {
        val name = newDatabaseName()

        helper.createDatabase(name, 1).use { db ->
            db.execSQL(
                "INSERT INTO Exercise (id, name, nameLower, muscleGroup, equipment, isCustom, archivedAt, createdAt) " +
                    "VALUES ('e1', 'Bench Press', 'bench press', 'Chest', 'Barbell', 0, NULL, 1)",
            )
            db.execSQL(
                "INSERT INTO WorkoutSession " +
                    "(id, templateIdSnapshot, templateNameSnapshot, startedAt, finishedAt, status) " +
                    "VALUES ('s1', 't1', 'Push Day A', 1, 2, 'FINISHED')",
            )
        }

        val migrated = helper.runMigrationsAndValidate(name, 2, true, BuhatDatabase.MIGRATION_1_2)

        migrated.use { db ->
            assertEquals(1, db.count("Exercise"))
            assertEquals("Bench Press", db.singleString("SELECT name FROM Exercise WHERE id = 'e1'"))
            assertEquals(1, db.count("WorkoutSession"))
            assertEquals(
                "Push Day A",
                db.singleString("SELECT templateNameSnapshot FROM WorkoutSession WHERE id = 's1'"),
            )
            assertEquals("FINISHED", db.singleString("SELECT status FROM WorkoutSession WHERE id = 's1'"))
            assertEquals(2L, db.singleString("SELECT finishedAt FROM WorkoutSession WHERE id = 's1'")?.toLong())

            val indexes = db.indexNames()
            assertTrue(indexes.contains("index_SessionExercise_exerciseId_sessionId"))
            assertTrue(indexes.contains("index_WorkoutSession_status_finishedAt"))
            // Every index that existed before the migration must survive it.
            assertTrue(indexes.containsAll(V1_INDEX_NAMES))
        }
    }

    @Test
    fun migrate2To3KeepsRowsAndAddsNullOverrides() {
        val name = newDatabaseName()

        helper.createDatabase(name, 2).use { db ->
            db.execSQL(
                "INSERT INTO Exercise (id, name, nameLower, muscleGroup, equipment, isCustom, archivedAt, createdAt) " +
                    "VALUES ('e1', 'Bench Press', 'bench press', 'Chest', 'Barbell', 0, NULL, 1)",
            )
            db.execSQL(
                "INSERT INTO WorkoutSession " +
                    "(id, templateIdSnapshot, templateNameSnapshot, startedAt, finishedAt, status) " +
                    "VALUES ('s1', 't1', 'Push Day A', 1, 2, 'FINISHED')",
            )
        }

        val migrated = helper.runMigrationsAndValidate(name, 3, true, BuhatDatabase.MIGRATION_2_3)

        migrated.use { db ->
            assertEquals(1, db.count("Exercise"))
            assertEquals("Bench Press", db.singleString("SELECT name FROM Exercise WHERE id = 'e1'"))
            assertEquals(1, db.count("WorkoutSession"))
            assertEquals(
                "Push Day A",
                db.singleString("SELECT templateNameSnapshot FROM WorkoutSession WHERE id = 's1'"),
            )
            assertNull(db.singleString("SELECT weightUnitOverride FROM Exercise WHERE id = 'e1'"))
            assertNull(db.singleString("SELECT restWorkingSecondsOverride FROM Exercise WHERE id = 'e1'"))
        }
    }

    @Test
    fun migrate3To4KeepsEveryRowAndAddsTheNewFields() {
        val name = newDatabaseName()

        helper.createDatabase(name, 3).use { db ->
            db.execSQL(
                "INSERT INTO Exercise " +
                    "(id, name, nameLower, muscleGroup, equipment, isCustom, archivedAt, createdAt, " +
                    "weightUnitOverride, restWorkingSecondsOverride) " +
                    "VALUES ('e1', 'Bench Press', 'bench press', 'Chest', 'Barbell', 0, NULL, 1, 'LB', 180)",
            )
            db.execSQL(
                "INSERT INTO Template (id, name, nameLower, isPremade, createdAt, updatedAt, archivedAt) " +
                    "VALUES ('t1', 'Push Day A', 'push day a', 1, 1, 2, NULL)",
            )
            db.execSQL(
                "INSERT INTO TemplateExercise " +
                    "(id, templateId, exerciseId, position, workingSets, repMin, repMax, targetRir) " +
                    "VALUES ('te1', 't1', 'e1', 1, 3, 6, 10, 2)",
            )
            db.execSQL(
                "INSERT INTO WorkoutSession " +
                    "(id, templateIdSnapshot, templateNameSnapshot, startedAt, finishedAt, status) " +
                    "VALUES ('s1', 't1', 'Push Day A', 10, 20, 'FINISHED')",
            )
            db.execSQL(
                "INSERT INTO SessionExercise " +
                    "(id, sessionId, exerciseId, exerciseNameSnapshot, position, workingSets, repMin, repMax, targetRir) " +
                    "VALUES ('se1', 's1', 'e1', 'Bench Press', 1, 3, 6, 10, 2)",
            )
            db.execSQL(
                "INSERT INTO LoggedSet " +
                    "(id, sessionExerciseId, setType, workingIndex, weightKg, reps, rir, completedAt) " +
                    "VALUES ('ls1', 'se1', 'WORKING', 1, 80.0, 8, 2, 15)",
            )
        }

        val migrated = helper.runMigrationsAndValidate(name, 4, true, BuhatDatabase.MIGRATION_3_4)

        migrated.use { db ->
            assertEquals(1, db.count("Exercise"))
            assertEquals(1, db.count("Template"))
            assertEquals(1, db.count("TemplateExercise"))
            assertEquals(1, db.count("WorkoutSession"))
            assertEquals(1, db.count("SessionExercise"))
            assertEquals(1, db.count("LoggedSet"))
            assertEquals("Bench Press", db.singleString("SELECT name FROM Exercise WHERE id = 'e1'"))
            assertEquals("LB", db.singleString("SELECT weightUnitOverride FROM Exercise WHERE id = 'e1'"))
            assertNull(db.singleString("SELECT note FROM Exercise WHERE id = 'e1'"))
            assertEquals("0", db.singleString("SELECT isUnilateral FROM Exercise WHERE id = 'e1'"))
            assertEquals("Push Day A", db.singleString("SELECT templateNameSnapshot FROM WorkoutSession WHERE id = 's1'"))
            assertNull(db.singleString("SELECT note FROM WorkoutSession WHERE id = 's1'"))
            assertNull(db.singleString("SELECT importKey FROM WorkoutSession WHERE id = 's1'"))
            assertEquals("0", db.singleString("SELECT structureDirty FROM WorkoutSession WHERE id = 's1'"))
            assertNull(db.singleString("SELECT note FROM SessionExercise WHERE id = 'se1'"))
            assertNull(db.singleString("SELECT replacesSessionExerciseId FROM SessionExercise WHERE id = 'se1'"))
            assertNull(db.singleString("SELECT side FROM LoggedSet WHERE id = 'ls1'"))
            assertEquals(80.0, db.singleString("SELECT weightKg FROM LoggedSet WHERE id = 'ls1'")!!.toDouble(), 0.0)
            assertTrue(db.indexNames().contains("index_WorkoutSession_importKey"))
            assertTrue(db.indexNames().containsAll(V1_INDEX_NAMES))
        }
    }

    @Test
    fun migrate1To3RunsTheWholeChain() {
        val name = newDatabaseName()

        helper.createDatabase(name, 1).use { db ->
            db.execSQL(
                "INSERT INTO Exercise (id, name, nameLower, muscleGroup, equipment, isCustom, archivedAt, createdAt) " +
                    "VALUES ('e1', 'Bench Press', 'bench press', 'Chest', 'Barbell', 0, NULL, 1)",
            )
        }

        val migrated = helper.runMigrationsAndValidate(
            name, 3, true, BuhatDatabase.MIGRATION_1_2, BuhatDatabase.MIGRATION_2_3,
        )

        migrated.use { db ->
            assertEquals("Bench Press", db.singleString("SELECT name FROM Exercise WHERE id = 'e1'"))
            assertNull(db.singleString("SELECT weightUnitOverride FROM Exercise WHERE id = 'e1'"))
            assertNull(db.singleString("SELECT restWorkingSecondsOverride FROM Exercise WHERE id = 'e1'"))
            val indexes = db.indexNames()
            assertTrue(indexes.contains("index_SessionExercise_exerciseId_sessionId"))
            assertTrue(indexes.contains("index_WorkoutSession_status_finishedAt"))
            assertTrue(indexes.containsAll(V1_INDEX_NAMES))
        }
    }

    @Test
    fun migrate4To5KeepsSessionsAndDefaultsGym() {
        val name = newDatabaseName()
        val before = helper.createDatabase(name, 4).use { db ->
            db.execSQL("INSERT INTO Exercise VALUES ('e', 'Row', 'row', 'Back', 'Cable', 1, NULL, 1, 'LB', 180, 'Brace', 1)")
            db.execSQL("INSERT INTO Template VALUES ('t', 'Pull', 'pull', 0, 2, 3, NULL)")
            db.execSQL("INSERT INTO TemplateExercise VALUES ('te', 't', 'e', 1, 3, 6, 10, 2)")
            db.execSQL(
                """INSERT INTO WorkoutSession VALUES
                    ('active', 't', 'Pull', 50, NULL, 'ACTIVE', NULL, NULL, 1),
                    ('done', 't', 'Pull', 30, 40, 'FINISHED', NULL, NULL, 0),
                    ('strong', 'strong-import', 'Pull', 10, 20, 'FINISHED', 'Heavy', 'strong:pull', 0)""",
            )
            db.execSQL(
                """INSERT INTO SessionExercise
                    SELECT 'se-' || id, id, 'e', 'Row', 1, 3, 6, 10, 2, 'Paused', NULL FROM WorkoutSession""",
            )
            db.execSQL(
                """INSERT INTO LoggedSet
                    SELECT 'set-' || id, 'se-' || id, 'WORKING', 1, 42.5, 8, 2, startedAt + 5,
                        CASE WHEN importKey IS NULL THEN 'LEFT' END FROM WorkoutSession""",
            )
            db.legacyRows() to db.indexNames()
        }

        withUpgradedDatabase(name) { db ->
            assertEquals(before.first, db.legacyRows())
            assertTrue(db.indexNames().containsAll(before.second))
            assertEquals(3, db.count("WorkoutSession WHERE gymId IS NULL"))
            assertEquals(0, db.count("Gym"))
            assertEquals(0, db.count("PendingWarmup"))
        }
    }

    private fun SupportSQLiteDatabase.legacyRows() =
        listOf("Exercise", "Template", "TemplateExercise", "WorkoutSession", "SessionExercise", "LoggedSet")
            .associateWith { table ->
                query("SELECT * FROM $table ORDER BY id").use { cursor ->
                    val columns = cursor.columnNames.indices.filter { cursor.getColumnName(it) != "gymId" }
                    buildList { while (cursor.moveToNext()) add(columns.map { cursor.getString(it) }) }
                }
            }

    @Test
    fun migrate1To5RunsTheWholeChain() {
        val name = newDatabaseName()
        helper.createDatabase(name, 1).use { db ->
            db.execSQL("INSERT INTO WorkoutSession VALUES ('s', 't', 'Pull', 10, 20, 'FINISHED')")
        }
        withUpgradedDatabase(name) { db ->
            assertEquals(1, db.count("WorkoutSession WHERE id = 's' AND finishedAt = 20 AND gymId IS NULL"))
            assertTrue(db.indexNames().containsAll(V1_INDEX_NAMES + "index_WorkoutSession_importKey"))
            assertEquals(0, db.count("Gym"))
            assertEquals(0, db.count("PendingWarmup"))
        }
    }

    // Exercise the migrations registered at startup against only the helper's disposable database.
    private fun withUpgradedDatabase(name: String, check: (SupportSQLiteDatabase) -> Unit) = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = File(context.cacheDir, "$name.preferences_pb")
        val app = AppContainer(context, databaseName = name, dataStoreFileOverride = file)
        try {
            val db = app.database.openHelper.writableDatabase
            assertEquals(5, db.version)
            check(db)
        } finally {
            app.close()
            file.delete()
        }
    }

    private companion object {
        val V1_INDEX_NAMES = setOf(
            "index_Exercise_nameLower",
            "index_Template_nameLower",
            "index_TemplateExercise_templateId",
            "index_TemplateExercise_exerciseId",
            "index_TemplateExercise_templateId_position",
            "index_TemplateExercise_templateId_exerciseId",
            "index_WorkoutSession_status",
            "index_WorkoutSession_finishedAt",
            "index_SessionExercise_sessionId",
            "index_SessionExercise_sessionId_position",
            "index_LoggedSet_sessionExerciseId",
            "index_LoggedSet_sessionExerciseId_workingIndex",
        )
    }
}

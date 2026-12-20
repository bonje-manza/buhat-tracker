package com.buhat.tracker.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        Exercise::class,
        Template::class,
        TemplateExercise::class,
        Gym::class,
        WorkoutSession::class,
        SessionExercise::class,
        PendingWarmup::class,
        LoggedSet::class,
    ],
    version = 5,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class BuhatDatabase : RoomDatabase() {
    abstract fun dao(): BuhatDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_SessionExercise_exerciseId_sessionId " +
                        "ON SessionExercise(exerciseId, sessionId)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_WorkoutSession_status_finishedAt " +
                        "ON WorkoutSession(status, finishedAt)",
                )
            }
        }
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE Exercise ADD COLUMN weightUnitOverride TEXT")
                db.execSQL("ALTER TABLE Exercise ADD COLUMN restWorkingSecondsOverride INTEGER")
            }
        }
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE Exercise ADD COLUMN note TEXT")
                db.execSQL("ALTER TABLE Exercise ADD COLUMN isUnilateral INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE WorkoutSession ADD COLUMN note TEXT")
                db.execSQL("ALTER TABLE WorkoutSession ADD COLUMN importKey TEXT")
                db.execSQL("ALTER TABLE WorkoutSession ADD COLUMN structureDirty INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE SessionExercise ADD COLUMN note TEXT")
                db.execSQL("ALTER TABLE SessionExercise ADD COLUMN replacesSessionExerciseId TEXT")
                db.execSQL("ALTER TABLE LoggedSet ADD COLUMN side TEXT")
                db.execSQL("CREATE UNIQUE INDEX index_WorkoutSession_importKey ON WorkoutSession(importKey)")
            }
        }
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE Gym (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, nameLower TEXT NOT NULL)")
                db.execSQL("CREATE UNIQUE INDEX index_Gym_nameLower ON Gym(nameLower)")
                db.execSQL("ALTER TABLE WorkoutSession ADD COLUMN gymId TEXT REFERENCES Gym(id)")
                db.execSQL("CREATE INDEX index_WorkoutSession_gymId ON WorkoutSession(gymId)")
                db.execSQL(
                    """CREATE TABLE PendingWarmup (
                        id TEXT NOT NULL PRIMARY KEY,
                        sessionExerciseId TEXT NOT NULL REFERENCES SessionExercise(id) ON DELETE CASCADE,
                        position INTEGER NOT NULL, weightKg REAL NOT NULL, reps INTEGER NOT NULL,
                        rir INTEGER, side TEXT)""",
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX index_PendingWarmup_sessionExerciseId_position " +
                        "ON PendingWarmup(sessionExerciseId, position)",
                )
            }
        }
    }
}

package com.myfit.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        Profile::class, BodyEntry::class, ScheduleSlot::class, PlanDay::class,
        PlanExercise::class, WorkoutSession::class, SetLog::class,
        FoodEntry::class, SavedMeal::class,
    ],
    version = 4,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): FitDao

    companion object {
        /** v1 → v2: food log, saved meals, activity level. Keeps all existing data. */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `profile` ADD COLUMN `activity` TEXT NOT NULL DEFAULT 'MODERATE'")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `food_entry` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`epochDay` INTEGER NOT NULL, `meal` TEXT NOT NULL, `title` TEXT NOT NULL, `details` TEXT NOT NULL, " +
                        "`kcal` INTEGER NOT NULL, `proteinG` REAL NOT NULL, `carbsG` REAL NOT NULL, `fatG` REAL NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_food_entry_epochDay` ON `food_entry` (`epochDay`)")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `saved_meal` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`title` TEXT NOT NULL, `details` TEXT NOT NULL, `kcal` INTEGER NOT NULL, `proteinG` REAL NOT NULL, " +
                        "`carbsG` REAL NOT NULL, `fatG` REAL NOT NULL, `createdAt` INTEGER NOT NULL)"
                )
            }
        }

        /** v2 → v3: date of birth instead of a typed age. Starts from the old age (mid-year guess). */
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `profile` ADD COLUMN `birthEpochDay` INTEGER")
                db.execSQL("UPDATE `profile` SET `birthEpochDay` = CAST(strftime('%s', 'now') / 86400 AS INTEGER) - CAST(`age` * 365.25 AS INTEGER) - 182")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                for (c in listOf("avgHr", "maxHr", "kcal")) db.execSQL("ALTER TABLE `workout_session` ADD COLUMN `$c` INTEGER")
                db.execSQL("ALTER TABLE `workout_session` ADD COLUMN `watchId` TEXT")
            }
        }

        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "myfit.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                .build()
    }
}

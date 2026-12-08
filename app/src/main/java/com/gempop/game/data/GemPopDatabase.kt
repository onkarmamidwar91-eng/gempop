package com.gempop.game.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        LevelProgressEntity::class,
        AchievementEntity::class,
        MissionEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class GemPopDatabase : RoomDatabase() {
    abstract fun levelProgressDao(): LevelProgressDao
    abstract fun achievementDao(): AchievementDao
    abstract fun missionDao(): MissionDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE level_progress ADD COLUMN lastPlayedEpochMs INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        @Volatile
        private var instance: GemPopDatabase? = null

        fun getInstance(context: Context): GemPopDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    GemPopDatabase::class.java,
                    "gem_pop.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigrationOnDowngrade()
                    .build()
                    .also { instance = it }
            }
    }
}

package com.gempop.game.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface LevelProgressDao {
    @Query("SELECT * FROM level_progress ORDER BY levelNumber ASC")
    fun observeAll(): Flow<List<LevelProgressEntity>>

    @Query("SELECT * FROM level_progress WHERE levelNumber = :levelNumber")
    suspend fun getByLevel(levelNumber: Int): LevelProgressEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: LevelProgressEntity)

    @Query("SELECT COALESCE(SUM(stars), 0) FROM level_progress")
    fun observeTotalStars(): Flow<Int>

    @Query("SELECT COUNT(*) FROM level_progress WHERE completed = 1")
    fun observeCompletedCount(): Flow<Int>
}

@Dao
interface AchievementDao {
    @Query("SELECT * FROM achievements ORDER BY unlocked DESC, id ASC")
    fun observeAll(): Flow<List<AchievementEntity>>

    @Query("SELECT * FROM achievements")
    suspend fun getAllOnce(): List<AchievementEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMissing(items: List<AchievementEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<AchievementEntity>)

    @Query("UPDATE achievements SET claimed = 1 WHERE id = :id")
    suspend fun markClaimed(id: String)
}

@Dao
interface MissionDao {
    @Query("SELECT * FROM missions WHERE periodKey = :periodKey AND isWeekly = :isWeekly")
    fun observeForPeriod(periodKey: String, isWeekly: Boolean): Flow<List<MissionEntity>>

    @Query("SELECT * FROM missions WHERE periodKey = :periodKey")
    suspend fun getForPeriodOnce(periodKey: String): List<MissionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<MissionEntity>)

    @Query("DELETE FROM missions WHERE isWeekly = :isWeekly AND periodKey != :activeKey")
    suspend fun deleteExpired(isWeekly: Boolean, activeKey: String)
}

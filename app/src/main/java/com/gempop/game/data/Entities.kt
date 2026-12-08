package com.gempop.game.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "level_progress")
data class LevelProgressEntity(
    @PrimaryKey val levelNumber: Int,
    val completed: Boolean = false,
    val stars: Int = 0,
    val bestScore: Int = 0,
    val attempts: Int = 0,
    val lastPlayedEpochMs: Long = 0L
)

@Entity(tableName = "achievements")
data class AchievementEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val targetCount: Int,
    val currentCount: Int = 0,
    val rewardCoins: Int,
    val unlocked: Boolean = false,
    val claimed: Boolean = false
)

@Entity(tableName = "missions")
data class MissionEntity(
    @PrimaryKey val id: String,
    val periodKey: String,
    val isWeekly: Boolean,
    val title: String,
    val metricKey: String,
    val targetCount: Int,
    val currentCount: Int = 0,
    val rewardCoins: Int,
    val claimed: Boolean = false
)

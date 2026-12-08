package com.gempop.game.data

import com.gempop.game.engine.BoosterType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.temporal.WeekFields
import java.util.Locale

class GameRepository(
    private val database: GemPopDatabase,
    private val prefsManager: PreferencesManager
) {
    private val levelDao = database.levelProgressDao()
    private val achievementDao = database.achievementDao()
    private val missionDao = database.missionDao()

    val playerPreferences: Flow<PlayerPreferences> = prefsManager.preferencesFlow
    val levelProgressFlow: Flow<List<LevelProgressEntity>> = levelDao.observeAll()
    val totalStarsFlow: Flow<Int> = levelDao.observeTotalStars()
    val completedLevelsCountFlow: Flow<Int> = levelDao.observeCompletedCount()
    val achievementsFlow: Flow<List<AchievementEntity>> = achievementDao.observeAll()

    fun todayKey(): String = LocalDate.now().toString()

    fun weekKey(): String {
        val now = LocalDate.now()
        val weekFields = WeekFields.of(Locale.getDefault())
        val week = now.get(weekFields.weekOfWeekBasedYear())
        return "${now.year}-W$week"
    }

    fun observeDailyMissions(): Flow<List<MissionEntity>> =
        missionDao.observeForPeriod(todayKey(), isWeekly = false)

    fun observeWeeklyChallenges(): Flow<List<MissionEntity>> =
        missionDao.observeForPeriod(weekKey(), isWeekly = true)

    suspend fun ensureSeededData() {
        val defaultAchievements = listOf(
            AchievementEntity("first_win", "First Sparkle", "Complete your very first level.", 1, 0, 75),
            AchievementEntity("pop_100", "Crystal Collector", "Pop 100 gems across all levels.", 100, 0, 100),
            AchievementEntity("pop_1000", "Master Jeweler", "Pop 1,000 gems across all levels.", 1000, 0, 300),
            AchievementEntity("special_25", "Blast Architect", "Forge 25 special gems.", 25, 0, 150),
            AchievementEntity("stars_30", "Constellation", "Earn 30 total stars.", 30, 0, 200),
            AchievementEntity("stars_90", "Royal Galaxy", "Earn 90 total stars.", 90, 0, 450),
            AchievementEntity("level_25", "Halfway Hero", "Complete Level 25.", 25, 0, 250),
            AchievementEntity("level_50", "Crown Conqueror", "Complete all 50 levels.", 50, 0, 1000)
        )
        achievementDao.insertMissing(defaultAchievements)

        val today = todayKey()
        if (missionDao.getForPeriodOnce(today).isEmpty()) {
            missionDao.deleteExpired(isWeekly = false, activeKey = today)
            missionDao.upsertAll(
                listOf(
                    MissionEntity("d_pop_${today}", today, false, "Pop 80 Gems Today", "GEMS_POPPED", 80, 0, 70),
                    MissionEntity("d_win_${today}", today, false, "Win 2 Levels Today", "LEVELS_WON", 2, 0, 90),
                    MissionEntity("d_spec_${today}", today, false, "Create 4 Special Gems", "SPECIALS", 4, 0, 80)
                )
            )
        }

        val week = weekKey()
        if (missionDao.getForPeriodOnce(week).isEmpty()) {
            missionDao.deleteExpired(isWeekly = true, activeKey = week)
            missionDao.upsertAll(
                listOf(
                    MissionEntity("w_pop_${week}", week, true, "Weekly: Pop 500 Gems", "GEMS_POPPED", 500, 0, 250),
                    MissionEntity("w_win_${week}", week, true, "Weekly: Clear 10 Levels", "LEVELS_WON", 10, 0, 350),
                    MissionEntity("w_stars_${week}", week, true, "Weekly: Earn 20 Stars", "STARS_EARNED", 20, 0, 300)
                )
            )
        }
    }

    suspend fun recordLevelAttempt(levelNumber: Int) {
        if (levelNumber <= 0) return
        val existing = levelDao.getByLevel(levelNumber)
        levelDao.upsert(
            (existing ?: LevelProgressEntity(levelNumber)).copy(
                attempts = (existing?.attempts ?: 0) + 1,
                lastPlayedEpochMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun recordLevelWin(
        levelNumber: Int,
        score: Int,
        stars: Int,
        coinsEarned: Int,
        xpEarned: Int,
        gemsPopped: Int,
        specialsCreated: Int
    ) {
        ensureSeededData()
        val isDailyPuzzle = levelNumber == 0
        var newlyEarnedStars = stars

        if (isDailyPuzzle) {
            prefsManager.markDailyPuzzleCompleted(todayKey())
        } else {
            val existing = levelDao.getByLevel(levelNumber)
            val bestStars = maxOf(existing?.stars ?: 0, stars)
            newlyEarnedStars = (bestStars - (existing?.stars ?: 0)).coerceAtLeast(0)
            val bestScore = maxOf(existing?.bestScore ?: 0, score)
            levelDao.upsert(
                LevelProgressEntity(
                    levelNumber = levelNumber,
                    completed = true,
                    stars = bestStars,
                    bestScore = bestScore,
                    attempts = (existing?.attempts ?: 0) + 1,
                    lastPlayedEpochMs = System.currentTimeMillis()
                )
            )
        }

        prefsManager.addCoins(coinsEarned)
        prefsManager.recordMatchStats(
            gemsPopped = gemsPopped,
            specialsCreated = specialsCreated,
            xpEarned = xpEarned,
            unlockedLevel = if (isDailyPuzzle) null else (levelNumber + 1)
        )

        updateMissionsProgress(
            gemsPopped = gemsPopped,
            levelsWon = 1,
            specials = specialsCreated,
            starsEarned = newlyEarnedStars.coerceAtLeast(1)
        )
        refreshAchievements()
    }

    suspend fun recordMatchProgressOnly(gemsPopped: Int, specialsCreated: Int) {
        if (gemsPopped <= 0 && specialsCreated <= 0) return
        prefsManager.recordMatchStats(gemsPopped, specialsCreated, xpEarned = 0)
        updateMissionsProgress(gemsPopped = gemsPopped, levelsWon = 0, specials = specialsCreated, starsEarned = 0)
        refreshAchievements()
    }

    private suspend fun updateMissionsProgress(
        gemsPopped: Int,
        levelsWon: Int,
        specials: Int,
        starsEarned: Int
    ) {
        val activeMissions = missionDao.getForPeriodOnce(todayKey()) + missionDao.getForPeriodOnce(weekKey())
        val updated = activeMissions.map { m ->
            val delta = when (m.metricKey) {
                "GEMS_POPPED" -> gemsPopped
                "LEVELS_WON" -> levelsWon
                "SPECIALS" -> specials
                "STARS_EARNED" -> starsEarned
                else -> 0
            }
            m.copy(currentCount = (m.currentCount + delta).coerceAtMost(m.targetCount))
        }
        if (updated.isNotEmpty()) missionDao.upsertAll(updated)
    }

    suspend fun refreshAchievements() {
        val prefs = prefsManager.preferencesFlow.first()
        val totalStars = levelDao.observeTotalStars().first()
        val completedCount = levelDao.observeCompletedCount().first()
        val highestCompleted = levelDao.observeAll().first().filter { it.completed }.maxOfOrNull { it.levelNumber } ?: 0

        val current = achievementDao.getAllOnce()
        val updated = current.map { a ->
            val count = when (a.id) {
                "first_win" -> completedCount.coerceAtMost(a.targetCount)
                "pop_100", "pop_1000" -> prefs.totalGemsPopped.coerceAtMost(a.targetCount)
                "special_25" -> prefs.totalSpecialsCreated.coerceAtMost(a.targetCount)
                "stars_30", "stars_90" -> totalStars.coerceAtMost(a.targetCount)
                "level_25", "level_50" -> highestCompleted.coerceAtMost(a.targetCount)
                else -> a.currentCount
            }
            a.copy(
                currentCount = count,
                unlocked = a.unlocked || count >= a.targetCount
            )
        }
        achievementDao.upsertAll(updated)
    }

    suspend fun claimAchievement(id: String): Int {
        val item = achievementDao.getAllOnce().firstOrNull { it.id == id } ?: return 0
        if (!item.unlocked || item.claimed) return 0
        achievementDao.markClaimed(id)
        prefsManager.addCoins(item.rewardCoins)
        return item.rewardCoins
    }

    suspend fun claimMission(mission: MissionEntity): Int {
        if (mission.claimed || mission.currentCount < mission.targetCount) return 0
        missionDao.upsertAll(listOf(mission.copy(claimed = true)))
        prefsManager.addCoins(mission.rewardCoins)
        return mission.rewardCoins
    }

    suspend fun claimDailyLoginReward(bonusMultiplier: Int = 1): Pair<Int, Int>? {
        val prefs = prefsManager.preferencesFlow.first()
        val today = todayKey()
        if (prefs.lastLoginDay == today) return null

        val yesterday = LocalDate.now().minusDays(1).toString()
        val newStreak = if (prefs.lastLoginDay == yesterday) {
            (prefs.streakDays % 7) + 1
        } else {
            1
        }
        val baseCoins = listOf(60, 80, 100, 130, 160, 200, 320)[(newStreak - 1).coerceIn(0, 6)]
        val finalCoins = baseCoins * bonusMultiplier
        prefsManager.claimDailyReward(today, newStreak, finalCoins)
        return newStreak to finalCoins
    }

    suspend fun claimDailyFreeBooster(boosterType: BoosterType): Boolean {
        val prefs = prefsManager.preferencesFlow.first()
        val today = todayKey()
        if (prefs.lastDailyBoosterDay == today) return false
        prefsManager.claimDailyBooster(today, boosterType)
        return true
    }

    suspend fun buyBoosterWithCoins(type: BoosterType): Boolean {
        val paid = prefsManager.spendCoins(type.coinCost)
        if (paid) prefsManager.addBooster(type, 1)
        return paid
    }

    suspend fun consumeBooster(type: BoosterType): Boolean = prefsManager.consumeBooster(type)

    suspend fun grantAdBonusCoins(amount: Int) = prefsManager.addCoins(amount)

    suspend fun grantPurchasedCoins(amount: Int) = prefsManager.addCoins(amount)

    suspend fun grantPurchasedBoosterPack() {
        BoosterType.entries.forEach { prefsManager.addBooster(it, 2) }
    }

    suspend fun markAdsRemoved() = prefsManager.setAdsRemoved(true)

    suspend fun updateProfile(name: String, avatarIndex: Int) = prefsManager.updateProfile(name, avatarIndex)
    suspend fun setSoundEnabled(enabled: Boolean) = prefsManager.setSoundEnabled(enabled)
    suspend fun setMusicEnabled(enabled: Boolean) = prefsManager.setMusicEnabled(enabled)
    suspend fun setNotificationsEnabled(enabled: Boolean) = prefsManager.setNotificationsEnabled(enabled)
    suspend fun setTutorialCompleted(completed: Boolean) = prefsManager.setTutorialCompleted(completed)
}

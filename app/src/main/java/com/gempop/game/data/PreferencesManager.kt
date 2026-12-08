package com.gempop.game.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.gempop.game.engine.BoosterType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "gem_pop_prefs")

data class PlayerPreferences(
    val playerName: String = "Gem Explorer",
    val avatarIndex: Int = 0,
    val coins: Int = 250,
    val xp: Int = 0,
    val soundEnabled: Boolean = true,
    val musicEnabled: Boolean = true,
    val notificationsEnabled: Boolean = false,
    val tutorialCompleted: Boolean = false,
    val adsRemoved: Boolean = false,
    val streakDays: Int = 0,
    val lastLoginDay: String = "",
    val lastDailyBoosterDay: String = "",
    val lastDailyPuzzleDay: String = "",
    val highestUnlockedLevel: Int = 1,
    val totalGemsPopped: Int = 0,
    val totalSpecialsCreated: Int = 0,
    val boosterCounts: Map<BoosterType, Int> = defaultBoosters()
) {
    val playerLevel: Int get() = 1 + (xp / 350)
    val xpIntoCurrentLevel: Int get() = xp % 350
    val xpPerLevel: Int get() = 350

    companion object {
        fun defaultBoosters(): Map<BoosterType, Int> = mapOf(
            BoosterType.HAMMER to 2,
            BoosterType.SHUFFLE to 2,
            BoosterType.EXTRA_MOVES to 1,
            BoosterType.COLOR_CLEAR to 1,
            BoosterType.ROW_CLEAR to 1,
            BoosterType.COLUMN_CLEAR to 1,
            BoosterType.FREE_SWAP to 2
        )
    }
}

class PreferencesManager(private val context: Context) {

    private object Keys {
        val PLAYER_NAME = stringPreferencesKey("player_name")
        val AVATAR_INDEX = intPreferencesKey("avatar_index")
        val COINS = intPreferencesKey("coins")
        val XP = intPreferencesKey("xp")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val MUSIC_ENABLED = booleanPreferencesKey("music_enabled")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val TUTORIAL_COMPLETED = booleanPreferencesKey("tutorial_completed")
        val ADS_REMOVED = booleanPreferencesKey("ads_removed")
        val STREAK_DAYS = intPreferencesKey("streak_days")
        val LAST_LOGIN_DAY = stringPreferencesKey("last_login_day")
        val LAST_DAILY_BOOSTER_DAY = stringPreferencesKey("last_daily_booster_day")
        val LAST_DAILY_PUZZLE_DAY = stringPreferencesKey("last_daily_puzzle_day")
        val HIGHEST_UNLOCKED_LEVEL = intPreferencesKey("highest_unlocked_level")
        val TOTAL_GEMS_POPPED = intPreferencesKey("total_gems_popped")
        val TOTAL_SPECIALS_CREATED = intPreferencesKey("total_specials_created")

        fun boosterKey(type: BoosterType) = intPreferencesKey("booster_${type.name.lowercase()}")
    }

    val preferencesFlow: Flow<PlayerPreferences> = context.dataStore.data.map { prefs ->
        val defaults = PlayerPreferences.defaultBoosters()
        val boosters = BoosterType.entries.associateWith { type ->
            prefs[Keys.boosterKey(type)] ?: defaults[type] ?: 0
        }
        PlayerPreferences(
            playerName = prefs[Keys.PLAYER_NAME] ?: "Gem Explorer",
            avatarIndex = prefs[Keys.AVATAR_INDEX] ?: 0,
            coins = prefs[Keys.COINS] ?: 250,
            xp = prefs[Keys.XP] ?: 0,
            soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
            musicEnabled = prefs[Keys.MUSIC_ENABLED] ?: true,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: false,
            tutorialCompleted = prefs[Keys.TUTORIAL_COMPLETED] ?: false,
            adsRemoved = prefs[Keys.ADS_REMOVED] ?: false,
            streakDays = prefs[Keys.STREAK_DAYS] ?: 0,
            lastLoginDay = prefs[Keys.LAST_LOGIN_DAY] ?: "",
            lastDailyBoosterDay = prefs[Keys.LAST_DAILY_BOOSTER_DAY] ?: "",
            lastDailyPuzzleDay = prefs[Keys.LAST_DAILY_PUZZLE_DAY] ?: "",
            highestUnlockedLevel = prefs[Keys.HIGHEST_UNLOCKED_LEVEL] ?: 1,
            totalGemsPopped = prefs[Keys.TOTAL_GEMS_POPPED] ?: 0,
            totalSpecialsCreated = prefs[Keys.TOTAL_SPECIALS_CREATED] ?: 0,
            boosterCounts = boosters
        )
    }

    suspend fun updateProfile(name: String, avatarIndex: Int) {
        context.dataStore.edit {
            it[Keys.PLAYER_NAME] = name.trim().ifEmpty { "Gem Explorer" }.take(20)
            it[Keys.AVATAR_INDEX] = avatarIndex
        }
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SOUND_ENABLED] = enabled }
    }

    suspend fun setMusicEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.MUSIC_ENABLED] = enabled }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun setTutorialCompleted(completed: Boolean) {
        context.dataStore.edit { it[Keys.TUTORIAL_COMPLETED] = completed }
    }

    suspend fun setAdsRemoved(removed: Boolean) {
        context.dataStore.edit { it[Keys.ADS_REMOVED] = removed }
    }

    suspend fun addCoins(delta: Int) {
        context.dataStore.edit {
            val current = it[Keys.COINS] ?: 250
            it[Keys.COINS] = (current + delta).coerceAtLeast(0)
        }
    }

    suspend fun spendCoins(cost: Int): Boolean {
        var success = false
        context.dataStore.edit {
            val current = it[Keys.COINS] ?: 250
            if (current >= cost) {
                it[Keys.COINS] = current - cost
                success = true
            }
        }
        return success
    }

    suspend fun addBooster(type: BoosterType, amount: Int = 1) {
        context.dataStore.edit {
            val key = Keys.boosterKey(type)
            val current = it[key] ?: (PlayerPreferences.defaultBoosters()[type] ?: 0)
            it[key] = (current + amount).coerceAtLeast(0)
        }
    }

    suspend fun consumeBooster(type: BoosterType): Boolean {
        var success = false
        context.dataStore.edit {
            val key = Keys.boosterKey(type)
            val current = it[key] ?: (PlayerPreferences.defaultBoosters()[type] ?: 0)
            if (current > 0) {
                it[key] = current - 1
                success = true
            }
        }
        return success
    }

    suspend fun recordMatchStats(
        gemsPopped: Int,
        specialsCreated: Int,
        xpEarned: Int,
        unlockedLevel: Int? = null
    ) {
        context.dataStore.edit {
            it[Keys.TOTAL_GEMS_POPPED] = (it[Keys.TOTAL_GEMS_POPPED] ?: 0) + gemsPopped
            it[Keys.TOTAL_SPECIALS_CREATED] = (it[Keys.TOTAL_SPECIALS_CREATED] ?: 0) + specialsCreated
            it[Keys.XP] = (it[Keys.XP] ?: 0) + xpEarned
            if (unlockedLevel != null) {
                val curMax = it[Keys.HIGHEST_UNLOCKED_LEVEL] ?: 1
                if (unlockedLevel > curMax) {
                    it[Keys.HIGHEST_UNLOCKED_LEVEL] = unlockedLevel.coerceAtMost(50)
                }
            }
        }
    }

    suspend fun claimDailyReward(todayKey: String, newStreak: Int, coinReward: Int) {
        context.dataStore.edit {
            it[Keys.LAST_LOGIN_DAY] = todayKey
            it[Keys.STREAK_DAYS] = newStreak
            it[Keys.COINS] = (it[Keys.COINS] ?: 250) + coinReward
        }
    }

    suspend fun claimDailyBooster(todayKey: String, boosterType: BoosterType) {
        context.dataStore.edit {
            it[Keys.LAST_DAILY_BOOSTER_DAY] = todayKey
            val key = Keys.boosterKey(boosterType)
            val current = it[key] ?: (PlayerPreferences.defaultBoosters()[boosterType] ?: 0)
            it[key] = current + 1
        }
    }

    suspend fun markDailyPuzzleCompleted(todayKey: String) {
        context.dataStore.edit {
            it[Keys.LAST_DAILY_PUZZLE_DAY] = todayKey
        }
    }
}

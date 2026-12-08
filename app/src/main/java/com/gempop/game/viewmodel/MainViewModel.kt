package com.gempop.game.viewmodel

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.gempop.game.audio.SoundEngine
import com.gempop.game.data.AchievementEntity
import com.gempop.game.data.GameRepository
import com.gempop.game.data.LevelProgressEntity
import com.gempop.game.data.MissionEntity
import com.gempop.game.data.PlayerPreferences
import com.gempop.game.engine.BoosterType
import com.gempop.game.monetization.AdManager
import com.gempop.game.monetization.BillingManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(
    private val repository: GameRepository,
    val soundEngine: SoundEngine,
    val adManager: AdManager,
    val billingManager: BillingManager
) : ViewModel() {

    val preferences: StateFlow<PlayerPreferences> = repository.playerPreferences
        .stateIn(viewModelScope, SharingStarted.Eagerly, PlayerPreferences())

    val levelProgress: StateFlow<List<LevelProgressEntity>> = repository.levelProgressFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val totalStars: StateFlow<Int> = repository.totalStarsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    val completedLevelsCount: StateFlow<Int> = repository.completedLevelsCountFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    val achievements: StateFlow<List<AchievementEntity>> = repository.achievementsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val dailyMissions: StateFlow<List<MissionEntity>> = repository.observeDailyMissions()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val weeklyChallenges: StateFlow<List<MissionEntity>> = repository.observeWeeklyChallenges()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    init {
        viewModelScope.launch {
            preferences.collect { prefs ->
                soundEngine.soundEnabled = prefs.soundEnabled
                soundEngine.musicEnabled = prefs.musicEnabled
            }
        }
    }

    fun todayKey(): String = repository.todayKey()

    fun updateProfile(name: String, avatarIndex: Int) {
        viewModelScope.launch {
            repository.updateProfile(name, avatarIndex)
            _toastMessage.value = "Profile saved!"
        }
    }

    fun setSoundEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setSoundEnabled(enabled) }
    }

    fun setMusicEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setMusicEnabled(enabled) }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setNotificationsEnabled(enabled) }
    }

    fun markTutorialCompleted(completed: Boolean) {
        viewModelScope.launch { repository.setTutorialCompleted(completed) }
    }

    fun buyBooster(type: BoosterType) {
        viewModelScope.launch {
            val ok = repository.buyBoosterWithCoins(type)
            if (ok) {
                soundEngine.playCoin()
                _toastMessage.value = "Purchased ${type.title}!"
            } else {
                soundEngine.playInvalidSwap()
                _toastMessage.value = "Not enough coins for ${type.title}."
            }
        }
    }

    fun claimDailyLogin(bonusMultiplier: Int = 1) {
        viewModelScope.launch {
            val claimed = repository.claimDailyLoginReward(bonusMultiplier)
            if (claimed != null) {
                soundEngine.playCoin()
                _toastMessage.value = "Day ${claimed.first} reward claimed: +${claimed.second} Coins!"
            } else {
                _toastMessage.value = "Today's login reward has already been claimed."
            }
        }
    }

    fun claimDailyBooster(type: BoosterType) {
        viewModelScope.launch {
            val ok = repository.claimDailyFreeBooster(type)
            if (ok) {
                soundEngine.playSpecialCreate()
                _toastMessage.value = "Claimed free daily ${type.title}!"
            } else {
                _toastMessage.value = "Daily free booster already claimed today."
            }
        }
    }

    fun claimAchievement(id: String) {
        viewModelScope.launch {
            val reward = repository.claimAchievement(id)
            if (reward > 0) {
                soundEngine.playCoin()
                _toastMessage.value = "Achievement reward: +$reward Coins!"
            }
        }
    }

    fun claimMission(mission: MissionEntity) {
        viewModelScope.launch {
            val reward = repository.claimMission(mission)
            if (reward > 0) {
                soundEngine.playCoin()
                _toastMessage.value = "Mission reward: +$reward Coins!"
            }
        }
    }

    fun watchAdForBonusCoins(activity: Activity?, amount: Int = 100) {
        adManager.showRewardedAd(
            activity = activity,
            onRewardEarned = {
                viewModelScope.launch {
                    repository.grantAdBonusCoins(amount)
                    soundEngine.playCoin()
                    _toastMessage.value = "Earned +$amount Bonus Coins!"
                }
            },
            onUnavailable = {
                _toastMessage.value = "Rewarded ad isn't loaded yet (requires internet connection)."
            }
        )
    }

    fun watchAdForDoubleDailyReward(activity: Activity?) {
        adManager.showRewardedAd(
            activity = activity,
            onRewardEarned = {
                claimDailyLogin(bonusMultiplier = 2)
            },
            onUnavailable = {
                _toastMessage.value = "Rewarded ad unavailable offline. Claiming standard daily reward instead!"
                claimDailyLogin(bonusMultiplier = 1)
            }
        )
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    class Factory(
        private val repository: GameRepository,
        private val soundEngine: SoundEngine,
        private val adManager: AdManager,
        private val billingManager: BillingManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            MainViewModel(repository, soundEngine, adManager, billingManager) as T
    }
}

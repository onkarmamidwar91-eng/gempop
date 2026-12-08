package com.gempop.game.ui.navigation

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.gempop.game.GemPopApplication
import com.gempop.game.engine.LevelRepository
import com.gempop.game.ui.screens.AchievementsScreen
import com.gempop.game.ui.screens.BoosterShopScreen
import com.gempop.game.ui.screens.DailyRewardsScreen
import com.gempop.game.ui.screens.GameplayScreen
import com.gempop.game.ui.screens.LevelMapScreen
import com.gempop.game.ui.screens.LevelObjectiveScreen
import com.gempop.game.ui.screens.MainMenuScreen
import com.gempop.game.ui.screens.PrivacyPolicyScreen
import com.gempop.game.ui.screens.ProfileScreen
import com.gempop.game.ui.screens.SettingsScreen
import com.gempop.game.ui.screens.SplashScreen
import com.gempop.game.ui.screens.TutorialScreen
import com.gempop.game.ui.screens.WelcomeScreen
import com.gempop.game.viewmodel.GameViewModel
import com.gempop.game.viewmodel.MainViewModel

object Routes {
    const val SPLASH = "splash"
    const val WELCOME = "welcome"
    const val MAIN_MENU = "main_menu"
    const val LEVEL_MAP = "level_map"
    const val OBJECTIVE = "objective/{levelNumber}/{isDaily}"
    const val GAMEPLAY = "gameplay/{levelNumber}/{isDaily}"
    const val SHOP = "shop"
    const val DAILY_REWARDS = "daily_rewards"
    const val PROFILE = "profile"
    const val ACHIEVEMENTS = "achievements"
    const val SETTINGS = "settings"
    const val TUTORIAL = "tutorial"
    const val PRIVACY = "privacy"

    fun objective(levelNumber: Int, isDaily: Boolean = false) = "objective/$levelNumber/$isDaily"
    fun gameplay(levelNumber: Int, isDaily: Boolean = false) = "gameplay/$levelNumber/$isDaily"
}

@Composable
fun GemPopNavGraph(
    app: GemPopApplication,
    onShowMessage: (String) -> Unit
) {
    val navController = rememberNavController()

    val mainViewModel: MainViewModel = viewModel(
        factory = MainViewModel.Factory(app.repository, app.soundEngine, app.adManager, app.billingManager)
    )
    val gameViewModel: GameViewModel = viewModel(
        factory = GameViewModel.Factory(app.repository, app.soundEngine, app.adManager)
    )

    val preferences by mainViewModel.preferences.collectAsStateWithLifecycle()
    val progressList by mainViewModel.levelProgress.collectAsStateWithLifecycle()
    val totalStars by mainViewModel.totalStars.collectAsStateWithLifecycle()
    val completedCount by mainViewModel.completedLevelsCount.collectAsStateWithLifecycle()
    val achievements by mainViewModel.achievements.collectAsStateWithLifecycle()
    val dailyMissions by mainViewModel.dailyMissions.collectAsStateWithLifecycle()
    val weeklyChallenges by mainViewModel.weeklyChallenges.collectAsStateWithLifecycle()
    val toastMessage by mainViewModel.toastMessage.collectAsStateWithLifecycle()
    val billingMessage by app.billingManager.statusMessage.collectAsStateWithLifecycle()

    LaunchedEffect(toastMessage) {
        toastMessage?.let {
            onShowMessage(it)
            mainViewModel.clearToast()
        }
    }

    NavHost(
        navController = navController,
        startDestination = Routes.SPLASH,
        enterTransition = { fadeIn() },
        exitTransition = { fadeOut() }
    ) {
        composable(Routes.SPLASH) {
            SplashScreen(
                onFinished = {
                    val dest = if (preferences.tutorialCompleted || preferences.highestUnlockedLevel > 1) {
                        Routes.MAIN_MENU
                    } else {
                        Routes.WELCOME
                    }
                    navController.navigate(dest) {
                        popUpTo(Routes.SPLASH) { inclusive = true }
                    }
                }
            )
        }

        composable(Routes.WELCOME) {
            WelcomeScreen(
                onStartPlaying = {
                    mainViewModel.markTutorialCompleted(true)
                    navController.navigate(Routes.MAIN_MENU) {
                        popUpTo(Routes.WELCOME) { inclusive = true }
                    }
                },
                onOpenTutorial = { navController.navigate(Routes.TUTORIAL) }
            )
        }

        composable(Routes.MAIN_MENU) {
            MainMenuScreen(
                preferences = preferences,
                totalStars = totalStars,
                todayKey = mainViewModel.todayKey(),
                onContinueLevel = { lvl -> navController.navigate(Routes.objective(lvl, false)) },
                onOpenLevelMap = { navController.navigate(Routes.LEVEL_MAP) },
                onOpenDailyRewards = { navController.navigate(Routes.DAILY_REWARDS) },
                onOpenShop = { navController.navigate(Routes.SHOP) },
                onOpenProfile = { navController.navigate(Routes.PROFILE) },
                onOpenAchievements = { navController.navigate(Routes.ACHIEVEMENTS) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                onOpenTutorial = { navController.navigate(Routes.TUTORIAL) }
            )
        }

        composable(Routes.LEVEL_MAP) {
            LevelMapScreen(
                preferences = preferences,
                progressList = progressList,
                todayKey = mainViewModel.todayKey(),
                onBack = { navController.popBackStack() },
                onSelectLevel = { lvl -> navController.navigate(Routes.objective(lvl, false)) },
                onPlayDailyPuzzle = { navController.navigate(Routes.objective(0, true)) }
            )
        }

        composable(
            route = Routes.OBJECTIVE,
            arguments = listOf(
                navArgument("levelNumber") { type = NavType.IntType },
                navArgument("isDaily") { type = NavType.BoolType }
            )
        ) { entry ->
            val levelNumber = entry.arguments?.getInt("levelNumber") ?: 1
            val isDaily = entry.arguments?.getBoolean("isDaily") ?: false
            val level = if (isDaily) {
                LevelRepository.getDailyPuzzle(System.currentTimeMillis() / 86_400_000L)
            } else {
                LevelRepository.getLevel(levelNumber)
            }
            val prog = progressList.firstOrNull { it.levelNumber == levelNumber }

            LevelObjectiveScreen(
                level = level,
                bestScore = prog?.bestScore ?: 0,
                bestStars = prog?.stars ?: 0,
                onBack = { navController.popBackStack() },
                onStartLevel = {
                    navController.navigate(Routes.gameplay(levelNumber, isDaily)) {
                        popUpTo(Routes.objective(levelNumber, isDaily)) { inclusive = true }
                    }
                }
            )
        }

        composable(
            route = Routes.GAMEPLAY,
            arguments = listOf(
                navArgument("levelNumber") { type = NavType.IntType },
                navArgument("isDaily") { type = NavType.BoolType }
            )
        ) { entry ->
            val levelNumber = entry.arguments?.getInt("levelNumber") ?: 1
            val isDaily = entry.arguments?.getBoolean("isDaily") ?: false

            LaunchedEffect(levelNumber, isDaily) {
                gameViewModel.startLevel(levelNumber, isDaily)
            }

            val uiState by gameViewModel.uiState.collectAsStateWithLifecycle()

            GameplayScreen(
                uiState = uiState,
                preferences = preferences,
                onCellTap = gameViewModel::onCellTapped,
                onSwipeSwap = gameViewModel::onSwipeSwap,
                onBoosterClick = gameViewModel::onBoosterClicked,
                onPause = gameViewModel::pauseGame,
                onResume = gameViewModel::resumeGame,
                onHint = gameViewModel::showMoveHint,
                onRestart = { gameViewModel.startLevel(levelNumber, isDaily) },
                onNextLevel = { nextLvl ->
                    navController.navigate(Routes.objective(nextLvl, false)) {
                        popUpTo(Routes.gameplay(levelNumber, isDaily)) { inclusive = true }
                    }
                },
                onReturnToMap = {
                    navController.popBackStack()
                },
                onOpenShop = { navController.navigate(Routes.SHOP) },
                onOpenTutorial = { navController.navigate(Routes.TUTORIAL) },
                onToggleSound = mainViewModel::setSoundEnabled,
                onToggleMusic = mainViewModel::setMusicEnabled,
                onWatchAdExtraMoves = { act, onUnavail ->
                    gameViewModel.continueWithRewardedAd(act, onUnavail)
                },
                onBuyExtraMovesWithCoins = { gameViewModel.continueWithCoins(150) }
            )
        }

        composable(Routes.SHOP) {
            BoosterShopScreen(
                preferences = preferences,
                billingMessages = billingMessage,
                onBack = { navController.popBackStack() },
                onBuyBooster = mainViewModel::buyBooster,
                onWatchAdCoins = { act -> mainViewModel.watchAdForBonusCoins(act, 100) },
                onLaunchPlayPurchase = { act, sku -> app.billingManager.launchPurchase(act, sku) }
            )
        }

        composable(Routes.DAILY_REWARDS) {
            DailyRewardsScreen(
                preferences = preferences,
                todayKey = mainViewModel.todayKey(),
                dailyMissions = dailyMissions,
                weeklyChallenges = weeklyChallenges,
                onBack = { navController.popBackStack() },
                onClaimDailyLogin = { mainViewModel.claimDailyLogin(1) },
                onDoubleDailyRewardWithAd = mainViewModel::watchAdForDoubleDailyReward,
                onClaimDailyBooster = mainViewModel::claimDailyBooster,
                onPlayDailyPuzzle = { navController.navigate(Routes.objective(0, true)) },
                onClaimMission = mainViewModel::claimMission
            )
        }

        composable(Routes.PROFILE) {
            ProfileScreen(
                preferences = preferences,
                totalStars = totalStars,
                completedLevelsCount = completedCount,
                onBack = { navController.popBackStack() },
                onSaveProfile = mainViewModel::updateProfile
            )
        }

        composable(Routes.ACHIEVEMENTS) {
            AchievementsScreen(
                achievements = achievements,
                coins = preferences.coins,
                onBack = { navController.popBackStack() },
                onClaimAchievement = mainViewModel::claimAchievement
            )
        }

        composable(Routes.SETTINGS) {
            SettingsScreen(
                preferences = preferences,
                onBack = { navController.popBackStack() },
                onToggleSound = mainViewModel::setSoundEnabled,
                onToggleMusic = mainViewModel::setMusicEnabled,
                onToggleNotifications = mainViewModel::setNotificationsEnabled,
                onOpenTutorial = { navController.navigate(Routes.TUTORIAL) },
                onOpenPrivacyPolicy = { navController.navigate(Routes.PRIVACY) }
            )
        }

        composable(Routes.TUTORIAL) {
            TutorialScreen(
                onBack = { navController.popBackStack() },
                onCompleteTutorial = { mainViewModel.markTutorialCompleted(true) }
            )
        }

        composable(Routes.PRIVACY) {
            PrivacyPolicyScreen(onBack = { navController.popBackStack() })
        }
    }
}

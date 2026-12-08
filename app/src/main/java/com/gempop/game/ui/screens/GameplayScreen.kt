package com.gempop.game.ui.screens

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.ViewColumn
import androidx.compose.material.icons.rounded.ViewStream
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gempop.game.data.PlayerPreferences
import com.gempop.game.engine.BoosterType
import com.gempop.game.engine.GameState
import com.gempop.game.engine.Position
import com.gempop.game.ui.components.AnimatedScoreCounter
import com.gempop.game.ui.components.BoardView
import com.gempop.game.ui.components.GemPopBackground
import com.gempop.game.ui.components.GlossyPrimaryButton
import com.gempop.game.ui.components.StarRow
import com.gempop.game.ui.components.formatLabel
import com.gempop.game.ui.theme.CoralAlert
import com.gempop.game.ui.theme.GoldCoin
import com.gempop.game.ui.theme.MidnightCard
import com.gempop.game.ui.theme.MintGlow
import com.gempop.game.ui.theme.NightIndigo
import com.gempop.game.ui.theme.SkyCrystal
import com.gempop.game.ui.theme.SoftLavender
import com.gempop.game.viewmodel.GameplayUiState

@Composable
fun GameplayScreen(
    uiState: GameplayUiState,
    preferences: PlayerPreferences,
    onCellTap: (Position) -> Unit,
    onSwipeSwap: (Position, Position) -> Unit,
    onBoosterClick: (BoosterType) -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onHint: () -> Unit,
    onRestart: () -> Unit,
    onNextLevel: (Int) -> Unit,
    onReturnToMap: () -> Unit,
    onOpenShop: () -> Unit,
    onOpenTutorial: () -> Unit,
    onToggleSound: (Boolean) -> Unit,
    onToggleMusic: (Boolean) -> Unit,
    onWatchAdExtraMoves: (Activity?, () -> Unit) -> Unit,
    onBuyExtraMovesWithCoins: () -> Boolean
) {
    val context = LocalContext.current
    val activity = context as? Activity
    var adWarning by remember { mutableStateOf<String?>(null) }

    BackHandler {
        when (uiState.gameState) {
            GameState.PAUSED -> onResume()
            GameState.WON, GameState.LOST -> onReturnToMap()
            else -> onPause()
        }
    }

    GemPopBackground {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // 1. Top HUD: Level, Score, Moves/Timer, Pause, Hint
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            IconButton(
                                onClick = onPause,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(MidnightCard)
                            ) {
                                Icon(Icons.Rounded.Pause, contentDescription = "Pause", tint = Color.White)
                            }
                            Column {
                                Text(
                                    text = if (uiState.level.levelNumber == 0) "Daily Puzzle" else "Level ${uiState.level.levelNumber}",
                                    color = GoldCoin,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 16.sp
                                )
                                Text(
                                    text = "Target: ${uiState.level.targetScore}",
                                    color = SoftLavender,
                                    fontSize = 11.sp
                                )
                            }
                        }

                        AnimatedScoreCounter(score = uiState.score, label = "SCORE")

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (uiState.timeRemainingSeconds != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (uiState.timeRemainingSeconds <= 15) CoralAlert else MidnightCard)
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Rounded.Timer, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("${uiState.timeRemainingSeconds}s", color = Color.White, fontWeight = FontWeight.ExtraBold)
                                }
                            }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (uiState.movesRemaining <= 5) CoralAlert else MidnightCard)
                                    .padding(horizontal = 12.dp, vertical = 4.dp)
                            ) {
                                Text("MOVES", color = SoftLavender, fontSize = 10.sp)
                                Text(
                                    text = "${uiState.movesRemaining}",
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 18.sp
                                )
                            }
                            IconButton(
                                onClick = onHint,
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(MidnightCard)
                            ) {
                                Icon(Icons.Rounded.Lightbulb, contentDescription = "Hint", tint = GoldCoin, modifier = Modifier.size(20.dp))
                            }
                        }
                    }

                    // Star threshold progress bar
                    val maxStarScore = uiState.level.starThresholds.third.coerceAtLeast(1)
                    LinearProgressIndicator(
                        progress = { (uiState.score.toFloat() / maxStarScore).coerceIn(0f, 1f) },
                        color = GoldCoin,
                        trackColor = MidnightCard,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(50))
                    )

                    // Objectives strip
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        uiState.objectiveProgress.forEach { prog ->
                            val bg = if (prog.isComplete) MintGlow.copy(alpha = 0.22f) else MidnightCard
                            val border = if (prog.isComplete) MintGlow else SkyCrystal.copy(alpha = 0.35f)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(bg)
                                    .border(1.dp, border, RoundedCornerShape(12.dp))
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                if (prog.isComplete) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MintGlow, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(5.dp))
                                }
                                Text(
                                    text = "${prog.objective.formatLabel()} (${prog.currentAmount}/${prog.objective.targetAmount})",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    // Active guidance / targeting / combo banner
                    val bannerText = when {
                        uiState.activeBooster != null -> "Tap a cell to use ${uiState.activeBooster.title} (tap booster again to cancel)"
                        uiState.freeSwapActive -> "Free Swap active: swap any 2 adjacent gems without spending a move!"
                        uiState.comboCount >= 2 -> "Combo x${uiState.comboCount}! Keep the cascade going!"
                        uiState.level.tutorialHint != null -> uiState.level.tutorialHint
                        else -> null
                    }
                    if (bannerText != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(SkyCrystal.copy(alpha = 0.16f))
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = bannerText,
                                color = SkyCrystal,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                // 2. Main 8x8 Board
                BoardView(
                    board = uiState.board,
                    selectedPosition = uiState.selectedPosition,
                    swappingPair = uiState.swappingPair,
                    revertingPair = uiState.revertingPair,
                    hintPair = uiState.hintPair,
                    activeEffects = uiState.activeEffects,
                    onCellTap = onCellTap,
                    onSwipeSwap = onSwipeSwap,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )

                // 3. 7-Booster Inventory Dock
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val boardBusy = uiState.gameState != GameState.READY && uiState.gameState != GameState.BOOSTER_TARGETING
                    BoosterType.entries.forEach { booster ->
                        val count = preferences.boosterCounts[booster] ?: 0
                        val active = uiState.activeBooster == booster ||
                            (booster == BoosterType.FREE_SWAP && uiState.freeSwapActive)

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(76.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (active) GoldCoin else MidnightCard)
                                .border(
                                    1.5.dp,
                                    if (active) Color.White else SkyCrystal.copy(alpha = 0.35f),
                                    RoundedCornerShape(14.dp)
                                )
                                .clickable(enabled = !boardBusy) {
                                    if (count > 0) onBoosterClick(booster) else onOpenShop()
                                }
                                .padding(vertical = 8.dp, horizontal = 4.dp)
                        ) {
                            Icon(
                                imageVector = booster.icon(),
                                contentDescription = booster.title,
                                tint = if (active) NightIndigo else if (count > 0) GoldCoin else SoftLavender.copy(alpha = 0.45f),
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = booster.shortLabel(),
                                color = if (active) NightIndigo else Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                            Text(
                                text = if (count > 0) "x$count" else "Shop",
                                color = if (active) NightIndigo else if (count > 0) MintGlow else GoldCoin,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }

            // Screen 17: No-Moves Shuffle Overlay
            AnimatedVisibility(
                visible = uiState.showShuffleBanner,
                enter = fadeIn() + scaleIn(),
                exit = fadeOut()
            ) {
                NoMovesShuffleOverlay()
            }

            // Screen 6: Pause Screen Overlay
            if (uiState.gameState == GameState.PAUSED) {
                PauseOverlay(
                    soundEnabled = preferences.soundEnabled,
                    musicEnabled = preferences.musicEnabled,
                    onToggleSound = onToggleSound,
                    onToggleMusic = onToggleMusic,
                    onResume = onResume,
                    onRestart = onRestart,
                    onTutorial = onOpenTutorial,
                    onReturnToMap = onReturnToMap
                )
            }

            // Screen 8: Level Completed Overlay
            if (uiState.gameState == GameState.WON) {
                LevelCompletedOverlay(
                    levelNumber = uiState.level.levelNumber,
                    score = uiState.score,
                    moveBonus = uiState.moveBonusScore,
                    stars = uiState.starsEarned,
                    coinsEarned = uiState.coinsEarned,
                    hasNextLevel = uiState.level.levelNumber in 1..49,
                    onNextLevel = { onNextLevel(uiState.level.levelNumber + 1) },
                    onReplay = onRestart,
                    onMap = onReturnToMap
                )
            }

            // Screen 9: Level Failed Overlay
            if (uiState.gameState == GameState.LOST) {
                LevelFailedOverlay(
                    reason = uiState.failureReason,
                    coins = preferences.coins,
                    showExtraMovesOffer = !uiState.usedExtraMovesOffer,
                    adWarning = adWarning,
                    onWatchAdExtraMoves = {
                        onWatchAdExtraMoves(activity) {
                            adWarning = "Rewarded ad unavailable offline. Try +5 Moves with 150 Coins or Retry."
                        }
                    },
                    onBuyExtraMovesCoins = {
                        if (!onBuyExtraMovesWithCoins()) {
                            adWarning = "Not enough coins (need 150 Coins)."
                        }
                    },
                    onRetry = onRestart,
                    onMap = onReturnToMap
                )
            }
        }
    }
}

@Composable
fun NoMovesShuffleOverlay() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xBB0D0722)),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MidnightCard,
            modifier = Modifier
                .padding(32.dp)
                .border(2.dp, SkyCrystal, RoundedCornerShape(24.dp))
        ) {
            Column(
                modifier = Modifier.padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Rounded.Shuffle, contentDescription = null, tint = GoldCoin, modifier = Modifier.size(48.dp))
                Spacer(Modifier.height(12.dp))
                Text("No Legal Moves Left!", style = MaterialTheme.typography.titleLarge, color = GoldCoin)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Shuffling gems into a fresh playable arrangement...",
                    color = SoftLavender,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun PauseOverlay(
    soundEnabled: Boolean,
    musicEnabled: Boolean,
    onToggleSound: (Boolean) -> Unit,
    onToggleMusic: (Boolean) -> Unit,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onTutorial: () -> Unit,
    onReturnToMap: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xCC0C071E)),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MidnightCard,
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
                .border(2.dp, SkyCrystal.copy(alpha = 0.5f), RoundedCornerShape(28.dp))
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Game Paused", style = MaterialTheme.typography.headlineMedium, color = GoldCoin)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Sound Effects", color = Color.White, fontWeight = FontWeight.Medium)
                    Switch(checked = soundEnabled, onCheckedChange = onToggleSound)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Background Music", color = Color.White, fontWeight = FontWeight.Medium)
                    Switch(checked = musicEnabled, onCheckedChange = onToggleMusic)
                }

                GlossyPrimaryButton(
                    text = "Resume",
                    icon = Icons.Rounded.PlayArrow,
                    onClick = onResume,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = onRestart,
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SkyCrystal, contentColor = NightIndigo),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Restart Level", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onTutorial,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("View Tutorial", color = SoftLavender)
                }
                OutlinedButton(
                    onClick = onReturnToMap,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Return to Map", color = CoralAlert, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun LevelCompletedOverlay(
    levelNumber: Int,
    score: Int,
    moveBonus: Int,
    stars: Int,
    coinsEarned: Int,
    hasNextLevel: Boolean,
    onNextLevel: () -> Unit,
    onReplay: () -> Unit,
    onMap: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xD00D0824)),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MidnightCard,
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
                .border(2.dp, GoldCoin, RoundedCornerShape(28.dp))
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (levelNumber == 0) "Daily Puzzle Cleared!" else "Level $levelNumber Complete!",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MintGlow,
                    textAlign = TextAlign.Center
                )
                StarRow(stars = stars, starSizeDp = 44)
                Text("Final Score: $score", style = MaterialTheme.typography.titleLarge, color = Color.White)
                if (moveBonus > 0) {
                    Text("Remaining Moves Bonus: +$moveBonus", color = SkyCrystal, fontSize = 13.sp)
                }
                Text("Coins Earned: +$coinsEarned", color = GoldCoin, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)

                if (hasNextLevel) {
                    GlossyPrimaryButton(
                        text = "Next Level",
                        icon = Icons.Rounded.PlayArrow,
                        onClick = onNextLevel,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Button(
                    onClick = onReplay,
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SkyCrystal, contentColor = NightIndigo),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Replay Level", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onMap,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Return to Map", color = Color.White)
                }
            }
        }
    }
}

@Composable
fun LevelFailedOverlay(
    reason: String,
    coins: Int,
    showExtraMovesOffer: Boolean,
    adWarning: String?,
    onWatchAdExtraMoves: () -> Unit,
    onBuyExtraMovesCoins: () -> Unit,
    onRetry: () -> Unit,
    onMap: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xD0140822)),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MidnightCard,
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
                .border(2.dp, CoralAlert, RoundedCornerShape(28.dp))
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Level Failed", style = MaterialTheme.typography.headlineMedium, color = CoralAlert)
                Text(reason, color = SoftLavender, textAlign = TextAlign.Center)

                if (showExtraMovesOffer) {
                    Button(
                        onClick = onBuyExtraMovesCoins,
                        enabled = coins >= 150,
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = GoldCoin, contentColor = NightIndigo),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("+5 Extra Moves (150 Coins)", fontWeight = FontWeight.ExtraBold)
                    }
                    OutlinedButton(
                        onClick = onWatchAdExtraMoves,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Watch Optional Ad for +5 Moves", color = MintGlow, fontWeight = FontWeight.Bold)
                    }
                }

                if (adWarning != null) {
                    Text(adWarning, color = GoldCoin, fontSize = 12.sp, textAlign = TextAlign.Center)
                }

                GlossyPrimaryButton(
                    text = "Retry Level",
                    icon = Icons.Rounded.Refresh,
                    onClick = onRetry,
                    containerColor = SkyCrystal,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = onMap,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Return to Map", color = Color.White)
                }
            }
        }
    }
}

private fun BoosterType.icon(): ImageVector = when (this) {
    BoosterType.HAMMER -> Icons.Rounded.Build
    BoosterType.SHUFFLE -> Icons.Rounded.Shuffle
    BoosterType.EXTRA_MOVES -> Icons.Rounded.Bolt
    BoosterType.COLOR_CLEAR -> Icons.Rounded.AutoAwesome
    BoosterType.ROW_CLEAR -> Icons.Rounded.ViewStream
    BoosterType.COLUMN_CLEAR -> Icons.Rounded.ViewColumn
    BoosterType.FREE_SWAP -> Icons.Rounded.SwapHoriz
}

private fun BoosterType.shortLabel(): String = when (this) {
    BoosterType.HAMMER -> "Hammer"
    BoosterType.SHUFFLE -> "Shuffle"
    BoosterType.EXTRA_MOVES -> "+5 Moves"
    BoosterType.COLOR_CLEAR -> "Color"
    BoosterType.ROW_CLEAR -> "Row"
    BoosterType.COLUMN_CLEAR -> "Column"
    BoosterType.FREE_SWAP -> "Free Swap"
}

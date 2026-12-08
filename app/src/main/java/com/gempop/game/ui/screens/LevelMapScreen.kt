package com.gempop.game.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gempop.game.data.LevelProgressEntity
import com.gempop.game.data.PlayerPreferences
import com.gempop.game.engine.LevelConfig
import com.gempop.game.engine.LevelRepository
import com.gempop.game.ui.components.GemPopBackground
import com.gempop.game.ui.components.GlossyPrimaryButton
import com.gempop.game.ui.components.ScreenTopBar
import com.gempop.game.ui.components.StarRow
import com.gempop.game.ui.components.formatLabel
import com.gempop.game.ui.theme.GoldCoin
import com.gempop.game.ui.theme.MidnightCard
import com.gempop.game.ui.theme.MintGlow
import com.gempop.game.ui.theme.NightIndigo
import com.gempop.game.ui.theme.SkyCrystal
import com.gempop.game.ui.theme.SoftLavender

@Composable
fun LevelMapScreen(
    preferences: PlayerPreferences,
    progressList: List<LevelProgressEntity>,
    todayKey: String,
    onBack: () -> Unit,
    onSelectLevel: (Int) -> Unit,
    onPlayDailyPuzzle: () -> Unit
) {
    val progressMap = progressList.associateBy { it.levelNumber }
    val chapters = listOf(
        1..5 to "Chapter 1 • Crystal Awakening",
        6..10 to "Chapter 2 • Striped Lasers",
        11..20 to "Chapter 3 • Frost & Bombs",
        21..30 to "Chapter 4 • Locked Timber",
        31..40 to "Chapter 5 • Stone Bastions",
        41..50 to "Chapter 6 • Royal Vault"
    )
    val dailyDone = preferences.lastDailyPuzzleDay == todayKey

    GemPopBackground {
        Column(modifier = Modifier.fillMaxSize()) {
            ScreenTopBar(
                title = "Level Map",
                onBack = onBack,
                coins = preferences.coins
            )

            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                // Daily Puzzle Banner
                item(span = { GridItemSpan(4) }) {
                    Surface(
                        onClick = onPlayDailyPuzzle,
                        shape = RoundedCornerShape(20.dp),
                        color = MidnightCard,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.5.dp, if (dailyDone) MintGlow else GoldCoin, RoundedCornerShape(20.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (dailyDone) Icons.Rounded.CheckCircle else Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = if (dailyDone) MintGlow else GoldCoin,
                                    modifier = Modifier.size(30.dp)
                                )
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "Daily Gem Puzzle",
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp
                                    )
                                    Text(
                                        text = if (dailyDone) "Completed today! Replay anytime" else "Earn +150 Bonus Coins",
                                        color = SoftLavender,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                            Text(
                                text = "PLAY",
                                color = GoldCoin,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }

                chapters.forEach { (range, title) ->
                    item(span = { GridItemSpan(4) }) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            color = SkyCrystal,
                            modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                        )
                    }

                    val chapterLevels = LevelRepository.levels.filter { it.levelNumber in range }
                    items(chapterLevels, key = { it.levelNumber }) { lvl ->
                        val prog = progressMap[lvl.levelNumber]
                        val unlocked = lvl.levelNumber <= preferences.highestUnlockedLevel
                        val isCurrent = lvl.levelNumber == preferences.highestUnlockedLevel

                        val bg = when {
                            isCurrent -> GoldCoin
                            unlocked -> MidnightCard
                            else -> Color(0xFF1A1436)
                        }
                        val border = when {
                            isCurrent -> Color.White
                            prog?.completed == true -> MintGlow
                            unlocked -> SkyCrystal.copy(alpha = 0.5f)
                            else -> Color.White.copy(alpha = 0.1f)
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(bg)
                                .border(1.5.dp, border, RoundedCornerShape(16.dp))
                                .clickable(enabled = unlocked) { onSelectLevel(lvl.levelNumber) }
                                .padding(vertical = 10.dp, horizontal = 4.dp)
                        ) {
                            if (unlocked) {
                                Text(
                                    text = "${lvl.levelNumber}",
                                    color = if (isCurrent) NightIndigo else Color.White,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 18.sp
                                )
                                Spacer(Modifier.height(4.dp))
                                StarRow(stars = prog?.stars ?: 0, starSizeDp = 14)
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = "Locked",
                                    tint = SoftLavender.copy(alpha = 0.45f),
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "${lvl.levelNumber}",
                                    color = SoftLavender.copy(alpha = 0.45f),
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LevelObjectiveScreen(
    level: LevelConfig,
    bestScore: Int,
    bestStars: Int,
    onBack: () -> Unit,
    onStartLevel: () -> Unit
) {
    GemPopBackground {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            ScreenTopBar(
                title = if (level.levelNumber == 0) "Daily Puzzle" else "Level ${level.levelNumber}",
                onBack = onBack
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Card(
                    shape = RoundedCornerShape(26.dp),
                    colors = CardDefaults.cardColors(containerColor = MidnightCard),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(2.dp, SkyCrystal.copy(alpha = 0.45f), RoundedCornerShape(26.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = level.difficulty.label.uppercase(),
                            color = SkyCrystal,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.sp
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = level.title,
                            style = MaterialTheme.typography.headlineMedium,
                            color = GoldCoin,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = level.subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = SoftLavender,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(14.dp))
                        StarRow(stars = bestStars, starSizeDp = 32)
                        if (bestScore > 0) {
                            Text(
                                text = "Best Score: $bestScore",
                                color = MintGlow,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }

                        Spacer(Modifier.height(18.dp))

                        // Move / Timer limits
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(NightIndigo)
                                    .padding(12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${level.moveLimit} Moves",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (level.timeLimitSeconds != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(NightIndigo)
                                        .padding(12.dp)
                                ) {
                                    Icon(Icons.Rounded.Timer, contentDescription = null, tint = GoldCoin, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("${level.timeLimitSeconds}s", color = GoldCoin, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        Spacer(Modifier.height(18.dp))
                        Text(
                            text = "OBJECTIVES",
                            color = SoftLavender,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                        Spacer(Modifier.height(8.dp))

                        level.objectives.forEach { obj ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(NightIndigo.copy(alpha = 0.7f))
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(GoldCoin)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = obj.formatLabel(),
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp
                                )
                            }
                        }

                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            StarThresholdChip(1, level.starThresholds.first)
                            StarThresholdChip(2, level.starThresholds.second)
                            StarThresholdChip(3, level.starThresholds.third)
                        }
                    }
                }

                GlossyPrimaryButton(
                    text = "Start Level",
                    icon = Icons.Rounded.PlayArrow,
                    onClick = onStartLevel,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun StarThresholdChip(stars: Int, score: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row {
            repeat(stars) {
                Icon(Icons.Rounded.Star, contentDescription = null, tint = GoldCoin, modifier = Modifier.size(14.dp))
            }
        }
        Text("$score", color = SoftLavender, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

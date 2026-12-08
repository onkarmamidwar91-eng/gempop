package com.gempop.game.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gempop.game.data.AchievementEntity
import com.gempop.game.data.PlayerPreferences
import com.gempop.game.engine.BoardCell
import com.gempop.game.engine.Gem
import com.gempop.game.engine.GemType
import com.gempop.game.engine.Position
import com.gempop.game.engine.SpecialGemType
import com.gempop.game.notifications.DailyReminderScheduler
import com.gempop.game.ui.components.GemCellCanvas
import com.gempop.game.ui.components.GemPopBackground
import com.gempop.game.ui.components.GlossyPrimaryButton
import com.gempop.game.ui.components.ScreenTopBar
import com.gempop.game.ui.theme.GoldCoin
import com.gempop.game.ui.theme.MidnightCard
import com.gempop.game.ui.theme.MintGlow
import com.gempop.game.ui.theme.NightIndigo
import com.gempop.game.ui.theme.SkyCrystal
import com.gempop.game.ui.theme.SoftLavender

@Composable
fun ProfileScreen(
    preferences: PlayerPreferences,
    totalStars: Int,
    completedLevelsCount: Int,
    onBack: () -> Unit,
    onSaveProfile: (String, Int) -> Unit
) {
    var nameInput by remember(preferences.playerName) { mutableStateOf(preferences.playerName) }
    var selectedAvatar by remember(preferences.avatarIndex) { mutableIntStateOf(preferences.avatarIndex) }
    val avatarGems = listOf(
        GemType.RUBY, GemType.SAPPHIRE, GemType.EMERALD, GemType.TOPAZ, GemType.AMETHYST, GemType.DIAMOND
    )

    GemPopBackground {
        Column(modifier = Modifier.fillMaxSize()) {
            ScreenTopBar(title = "Player Profile", onBack = onBack, coins = preferences.coins)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MidnightCard),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Choose Gem Avatar", color = SkyCrystal, fontWeight = FontWeight.Bold)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            avatarGems.forEachIndexed { idx, type ->
                                val picked = idx == selectedAvatar
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(if (picked) GoldCoin.copy(alpha = 0.25f) else NightIndigo)
                                        .border(2.dp, if (picked) GoldCoin else Color.Transparent, CircleShape)
                                        .clickable { selectedAvatar = idx }
                                        .padding(6.dp)
                                ) {
                                    GemCellCanvas(
                                        cell = BoardCell(Position(0, idx), Gem(idx.toLong(), type)),
                                        isSelected = false,
                                        isHinted = false
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = nameInput,
                            onValueChange = { nameInput = it },
                            label = { Text("Explorer Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        GlossyPrimaryButton(
                            text = "Save Profile",
                            onClick = { onSaveProfile(nameInput, selectedAvatar) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MidnightCard),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Player Level ${preferences.playerLevel}", color = GoldCoin, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                            Text("${preferences.xpIntoCurrentLevel} / ${preferences.xpPerLevel} XP", color = SoftLavender)
                        }
                        LinearProgressIndicator(
                            progress = { preferences.xpIntoCurrentLevel.toFloat() / preferences.xpPerLevel },
                            color = MintGlow,
                            trackColor = NightIndigo,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(50))
                        )
                        Spacer(Modifier.height(6.dp))
                        StatRow("Completed Levels", "$completedLevelsCount / 50")
                        StatRow("Total Stars Collected", "$totalStars / 150")
                        StatRow("Total Gems Popped", "${preferences.totalGemsPopped}")
                        StatRow("Special Gems Forged", "${preferences.totalSpecialsCreated}")
                        StatRow("Daily Login Streak", "${preferences.streakDays} Days")
                    }
                }
            }
        }
    }
}

@Composable
private fun StatRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = SoftLavender)
        Text(value, color = Color.White, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun AchievementsScreen(
    achievements: List<AchievementEntity>,
    coins: Int,
    onBack: () -> Unit,
    onClaimAchievement: (String) -> Unit
) {
    GemPopBackground {
        Column(modifier = Modifier.fillMaxSize()) {
            ScreenTopBar(title = "Achievements", onBack = onBack, coins = coins)

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(achievements, key = { it.id }) { item ->
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MidnightCard),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                if (item.unlocked) GoldCoin.copy(alpha = 0.6f) else Color.Transparent,
                                RoundedCornerShape(18.dp)
                            )
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EmojiEvents,
                                contentDescription = null,
                                tint = if (item.unlocked) GoldCoin else SoftLavender.copy(alpha = 0.35f),
                                modifier = Modifier.size(32.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.title, color = Color.White, fontWeight = FontWeight.Bold)
                                Text(item.description, color = SoftLavender, fontSize = 12.sp)
                                Spacer(Modifier.height(4.dp))
                                LinearProgressIndicator(
                                    progress = { (item.currentCount.toFloat() / item.targetCount.coerceAtLeast(1)).coerceIn(0f, 1f) },
                                    color = MintGlow,
                                    trackColor = NightIndigo,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(50))
                                )
                                Text("${item.currentCount}/${item.targetCount}", color = SkyCrystal, fontSize = 11.sp)
                            }
                            Spacer(Modifier.width(10.dp))
                            Button(
                                onClick = { onClaimAchievement(item.id) },
                                enabled = item.unlocked && !item.claimed,
                                colors = ButtonDefaults.buttonColors(containerColor = GoldCoin, contentColor = NightIndigo)
                            ) {
                                Text(
                                    text = if (item.claimed) "Claimed" else "+${item.rewardCoins}",
                                    color = if (item.claimed) MintGlow else NightIndigo,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    preferences: PlayerPreferences,
    onBack: () -> Unit,
    onToggleSound: (Boolean) -> Unit,
    onToggleMusic: (Boolean) -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onOpenTutorial: () -> Unit,
    onOpenPrivacyPolicy: () -> Unit
) {
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        onToggleNotifications(granted)
        DailyReminderScheduler.setRemindersEnabled(context, granted)
    }

    GemPopBackground {
        Column(modifier = Modifier.fillMaxSize()) {
            ScreenTopBar(title = "Settings", onBack = onBack)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MidnightCard),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        SettingSwitchRow("Sound Effects", "Crystal pops, lasers, and chimes", preferences.soundEnabled, onToggleSound)
                        SettingSwitchRow("Background Music", "Relaxing ambient puzzle melody", preferences.musicEnabled, onToggleMusic)
                        SettingSwitchRow(
                            "Daily Reward Reminders",
                            "Optional local notification for daily coins",
                            preferences.notificationsEnabled
                        ) { desired ->
                            if (desired && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                !DailyReminderScheduler.hasNotificationPermission(context)
                            ) {
                                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                onToggleNotifications(desired)
                                DailyReminderScheduler.setRemindersEnabled(context, desired)
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = onOpenTutorial,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth().height(52.dp)
                ) {
                    Icon(Icons.Rounded.School, contentDescription = null, tint = SkyCrystal)
                    Spacer(Modifier.width(8.dp))
                    Text("Game Tutorial & Combo Guide", color = SkyCrystal, fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = onOpenPrivacyPolicy,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth().height(52.dp)
                ) {
                    Icon(Icons.Rounded.PrivacyTip, contentDescription = null, tint = SoftLavender)
                    Spacer(Modifier.width(8.dp))
                    Text("Privacy Policy", color = SoftLavender, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color.White, fontWeight = FontWeight.Bold)
            Text(subtitle, color = SoftLavender, fontSize = 12.sp)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun TutorialScreen(
    onBack: () -> Unit,
    onCompleteTutorial: () -> Unit
) {
    val pages = listOf(
        Triple(
            "1. Match & Swap",
            "Tap or drag adjacent gems to line up 3 or more matching crystals horizontally or vertically. Every gem has a unique silhouette and inner symbol!",
            SpecialGemType.NONE
        ),
        Triple(
            "2. Striped & Bomb Gems",
            "Match 4 in a row to forge a Striped Gem (clears a full row or column). Form a T-shape or L-shape match to create a 3x3 Bomb Gem!",
            SpecialGemType.STRIPED_HORIZONTAL
        ),
        Triple(
            "3. Color Blast & Rainbow",
            "Match 5 in a line for a Color Blast Gem! Swap Color Blast or Rainbow Gems with any color to clear every gem of that color—or combine two specials together for mega combos!",
            SpecialGemType.RAINBOW
        ),
        Triple(
            "4. Obstacles & Boosters",
            "Break Ice & Locked gems by matching them. Smash Wooden Crates & Stone Blockers by matching next to them or blasting them. Guide Diamond Relics to the bottom row, and use your 7 Boosters anytime!",
            SpecialGemType.BOMB
        )
    )

    var pageIndex by remember { mutableIntStateOf(0) }
    val current = pages[pageIndex]

    GemPopBackground {
        Column(modifier = Modifier.fillMaxSize()) {
            ScreenTopBar(title = "How to Play", onBack = onBack)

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
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Box(modifier = Modifier.size(96.dp)) {
                            GemCellCanvas(
                                cell = BoardCell(
                                    Position(0, 0),
                                    Gem(1L, if (current.third == SpecialGemType.RAINBOW) GemType.DIAMOND else GemType.SAPPHIRE, current.third)
                                ),
                                isSelected = false,
                                isHinted = false
                            )
                        }
                        Text(current.first, style = MaterialTheme.typography.headlineMedium, color = GoldCoin)
                        Text(current.second, style = MaterialTheme.typography.bodyLarge, color = SoftLavender)
                        Text("Step ${pageIndex + 1} of ${pages.size}", color = SkyCrystal, fontWeight = FontWeight.Bold)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (pageIndex > 0) {
                        OutlinedButton(
                            onClick = { pageIndex-- },
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.weight(1f).height(52.dp)
                        ) {
                            Text("Previous", color = Color.White)
                        }
                    }
                    GlossyPrimaryButton(
                        text = if (pageIndex < pages.lastIndex) "Next" else "Got It!",
                        onClick = {
                            if (pageIndex < pages.lastIndex) {
                                pageIndex++
                            } else {
                                onCompleteTutorial()
                                onBack()
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
fun PrivacyPolicyScreen(onBack: () -> Unit) {
    GemPopBackground {
        Column(modifier = Modifier.fillMaxSize()) {
            ScreenTopBar(title = "Privacy Policy", onBack = onBack)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                PolicyBlock(
                    title = "1. Offline-First Local Storage",
                    body = "Gem Pop stores your level progress, high scores, stars, coin balance, booster inventory, achievements, and audio preferences strictly on your device using Android Room and Jetpack DataStore."
                )
                PolicyBlock(
                    title = "2. Optional Rewarded Ads & Google Play Billing",
                    body = "Gem Pop never forces ads during gameplay. Only if you choose to tap an optional rewarded ad button or make an optional Google Play Store purchase will Google Mobile Ads or Google Play Billing connect to Google services."
                )
                PolicyBlock(
                    title = "3. Optional Local Notifications",
                    body = "Daily reward reminders are scheduled locally on your device only if you explicitly enable them in Settings and grant notification permission."
                )
                PolicyBlock(
                    title = "4. Data Control",
                    body = "You can clear all locally saved game data anytime from your Android device's App Info settings."
                )
            }
        }
    }
}

@Composable
private fun PolicyBlock(title: String, body: String) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MidnightCard),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, color = GoldCoin, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text(body, color = SoftLavender, fontSize = 13.sp, lineHeight = 19.sp)
        }
    }
}

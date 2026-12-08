package com.gempop.game.ui.screens

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gempop.game.data.MissionEntity
import com.gempop.game.data.PlayerPreferences
import com.gempop.game.engine.BoosterType
import com.gempop.game.monetization.BillingManager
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
fun BoosterShopScreen(
    preferences: PlayerPreferences,
    billingMessages: String?,
    onBack: () -> Unit,
    onBuyBooster: (BoosterType) -> Unit,
    onWatchAdCoins: (Activity?) -> Unit,
    onLaunchPlayPurchase: (Activity?, String) -> Unit
) {
    val activity = LocalContext.current as? Activity

    GemPopBackground {
        Column(modifier = Modifier.fillMaxSize()) {
            ScreenTopBar(
                title = "Booster Shop",
                onBack = onBack,
                coins = preferences.coins
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (!preferences.adsRemoved) {
                    item {
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MidnightCard),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.5.dp, MintGlow, RoundedCornerShape(20.dp))
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Free Bonus Coins", color = MintGlow, fontWeight = FontWeight.ExtraBold)
                                    Text("Watch an optional rewarded video for +100 Coins.", color = SoftLavender, fontSize = 12.sp)
                                }
                                Spacer(Modifier.width(10.dp))
                                Button(
                                    onClick = { onWatchAdCoins(activity) },
                                    colors = ButtonDefaults.buttonColors(containerColor = MintGlow, contentColor = NightIndigo)
                                ) {
                                    Text("+100", fontWeight = FontWeight.ExtraBold)
                                }
                            }
                        }
                    }
                }

                item {
                    Text("Unlock Boosters with Coins", style = MaterialTheme.typography.titleMedium, color = GoldCoin)
                }

                items(BoosterType.entries) { booster ->
                    val owned = preferences.boosterCounts[booster] ?: 0
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MidnightCard),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(booster.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Owned: $owned", color = SkyCrystal, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                                Text(booster.description, color = SoftLavender, fontSize = 12.sp)
                            }
                            Spacer(Modifier.width(10.dp))
                            Button(
                                onClick = { onBuyBooster(booster) },
                                enabled = preferences.coins >= booster.coinCost,
                                colors = ButtonDefaults.buttonColors(containerColor = GoldCoin, contentColor = NightIndigo),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Rounded.MonetizationOn, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text("${booster.coinCost}", fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                }

                item {
                    Spacer(Modifier.height(6.dp))
                    Text("Optional Google Play Store Packs", style = MaterialTheme.typography.titleMedium, color = SkyCrystal)
                    if (billingMessages != null) {
                        Text(billingMessages, color = GoldCoin, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                    }
                }

                items(BillingManager.catalog) { offer ->
                    val alreadyNoAds = offer.productId == BillingManager.SKU_REMOVE_ADS && preferences.adsRemoved
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MidnightCard),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(offer.title, color = Color.White, fontWeight = FontWeight.Bold)
                                Text(offer.description, color = SoftLavender, fontSize = 12.sp)
                            }
                            Spacer(Modifier.width(10.dp))
                            OutlinedButton(
                                onClick = { onLaunchPlayPurchase(activity, offer.productId) },
                                enabled = !alreadyNoAds,
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text(
                                    text = if (alreadyNoAds) "Owned" else offer.fallbackPrice,
                                    color = if (alreadyNoAds) MintGlow else GoldCoin,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(20.dp)) }
            }
        }
    }
}

@Composable
fun DailyRewardsScreen(
    preferences: PlayerPreferences,
    todayKey: String,
    dailyMissions: List<MissionEntity>,
    weeklyChallenges: List<MissionEntity>,
    onBack: () -> Unit,
    onClaimDailyLogin: () -> Unit,
    onDoubleDailyRewardWithAd: (Activity?) -> Unit,
    onClaimDailyBooster: (BoosterType) -> Unit,
    onPlayDailyPuzzle: () -> Unit,
    onClaimMission: (MissionEntity) -> Unit
) {
    val activity = LocalContext.current as? Activity
    val loginClaimedToday = preferences.lastLoginDay == todayKey
    val boosterClaimedToday = preferences.lastDailyBoosterDay == todayKey
    val dailyPuzzleDone = preferences.lastDailyPuzzleDay == todayKey
    val dayRewards = listOf(60, 80, 100, 130, 160, 200, 320)

    GemPopBackground {
        Column(modifier = Modifier.fillMaxSize()) {
            ScreenTopBar(
                title = "Daily Rewards",
                onBack = onBack,
                coins = preferences.coins
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 7-day Streak Calendar
                item {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MidnightCard),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.5.dp, GoldCoin.copy(alpha = 0.6f), RoundedCornerShape(22.dp))
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("7-Day Login Streak", style = MaterialTheme.typography.titleLarge, color = GoldCoin)
                                Text("Streak: ${preferences.streakDays}d", color = MintGlow, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                dayRewards.forEachIndexed { idx, reward ->
                                    val dayNum = idx + 1
                                    val reached = dayNum <= preferences.streakDays
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (reached) MintGlow.copy(alpha = 0.25f) else NightIndigo)
                                            .border(
                                                1.dp,
                                                if (reached) MintGlow else SoftLavender.copy(alpha = 0.25f),
                                                RoundedCornerShape(10.dp)
                                            )
                                            .padding(vertical = 8.dp)
                                    ) {
                                        Text("D$dayNum", color = SoftLavender, fontSize = 10.sp)
                                        Text("$reward", color = GoldCoin, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                                    }
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                            GlossyPrimaryButton(
                                text = if (loginClaimedToday) "Today's Coins Claimed" else "Claim Daily Coins",
                                icon = Icons.Rounded.CardGiftcard,
                                enabled = !loginClaimedToday,
                                onClick = onClaimDailyLogin,
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (!loginClaimedToday && !preferences.adsRemoved) {
                                Spacer(Modifier.height(8.dp))
                                OutlinedButton(
                                    onClick = { onDoubleDailyRewardWithAd(activity) },
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Watch Optional Ad for 2x Daily Coins!", color = MintGlow, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                // Free Daily Booster
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MidnightCard),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Free Daily Booster", style = MaterialTheme.typography.titleMedium, color = SkyCrystal)
                            Text("Pick one free booster every day!", color = SoftLavender, fontSize = 12.sp)
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(BoosterType.HAMMER, BoosterType.SHUFFLE, BoosterType.FREE_SWAP).forEach { b ->
                                    Button(
                                        onClick = { onClaimDailyBooster(b) },
                                        enabled = !boosterClaimedToday,
                                        colors = ButtonDefaults.buttonColors(containerColor = SkyCrystal, contentColor = NightIndigo),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            text = if (boosterClaimedToday) "Claimed" else b.title.split(" ").last(),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Daily Puzzle Launcher
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MidnightCard),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = GoldCoin)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Daily Puzzle Board", color = Color.White, fontWeight = FontWeight.Bold)
                                }
                                Text(
                                    text = if (dailyPuzzleDone) "Completed today!" else "Beat today's rotating layout for +150 Coins!",
                                    color = SoftLavender,
                                    fontSize = 12.sp
                                )
                            }
                            Button(
                                onClick = onPlayDailyPuzzle,
                                colors = ButtonDefaults.buttonColors(containerColor = GoldCoin, contentColor = NightIndigo)
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                Text("Play", fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                }

                // Daily Missions
                item {
                    Text("Daily Missions", style = MaterialTheme.typography.titleMedium, color = MintGlow)
                }
                items(dailyMissions, key = { it.id }) { mission ->
                    MissionRow(mission = mission, onClaim = { onClaimMission(mission) })
                }

                // Weekly Challenges
                item {
                    Text("Weekly Challenges", style = MaterialTheme.typography.titleMedium, color = GoldCoin)
                }
                items(weeklyChallenges, key = { it.id }) { mission ->
                    MissionRow(mission = mission, onClaim = { onClaimMission(mission) })
                }

                item { Spacer(Modifier.height(20.dp)) }
            }
        }
    }
}

@Composable
private fun MissionRow(
    mission: MissionEntity,
    onClaim: () -> Unit
) {
    val complete = mission.currentCount >= mission.targetCount
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MidnightCard),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(mission.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Spacer(Modifier.height(4.dp))
                LinearProgressIndicator(
                    progress = { (mission.currentCount.toFloat() / mission.targetCount.coerceAtLeast(1)).coerceIn(0f, 1f) },
                    color = if (complete) MintGlow else SkyCrystal,
                    trackColor = NightIndigo,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(50))
                )
                Text(
                    "${mission.currentCount} / ${mission.targetCount}",
                    color = SoftLavender,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Button(
                onClick = onClaim,
                enabled = complete && !mission.claimed,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (mission.claimed) NightIndigo else GoldCoin,
                    contentColor = NightIndigo
                )
            ) {
                Text(
                    text = if (mission.claimed) "Claimed" else "+${mission.rewardCoins}",
                    color = if (mission.claimed) MintGlow else NightIndigo,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}

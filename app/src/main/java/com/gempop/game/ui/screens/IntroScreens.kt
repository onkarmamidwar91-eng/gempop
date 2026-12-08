package com.gempop.game.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gempop.game.data.PlayerPreferences
import com.gempop.game.engine.BoardCell
import com.gempop.game.engine.Gem
import com.gempop.game.engine.GemType
import com.gempop.game.engine.Position
import com.gempop.game.engine.SpecialGemType
import com.gempop.game.ui.components.CoinBadge
import com.gempop.game.ui.components.GemCellCanvas
import com.gempop.game.ui.components.GemPopBackground
import com.gempop.game.ui.components.GlossyPrimaryButton
import com.gempop.game.ui.theme.AmethystMain
import com.gempop.game.ui.theme.EmeraldMain
import com.gempop.game.ui.theme.GoldCoin
import com.gempop.game.ui.theme.MidnightCard
import com.gempop.game.ui.theme.MintGlow
import com.gempop.game.ui.theme.NightIndigo
import com.gempop.game.ui.theme.RubyMain
import com.gempop.game.ui.theme.SapphireMain
import com.gempop.game.ui.theme.SkyCrystal
import com.gempop.game.ui.theme.SoftLavender
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(
    onFinished: () -> Unit
) {
    val transition = rememberInfiniteTransition(label = "splash")
    val pulse by transition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(700, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulse"
    )

    LaunchedEffect(Unit) {
        delay(1400L)
        onFinished()
    }

    GemPopBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(120.dp)
                    .scale(pulse)
            ) {
                GemCellCanvas(
                    cell = BoardCell(
                        Position(0, 0),
                        gem = Gem(1L, GemType.RUBY, SpecialGemType.RAINBOW)
                    ),
                    isSelected = false,
                    isHinted = false
                )
            }
            Spacer(Modifier.height(24.dp))
            Text(
                text = "GEM POP",
                style = MaterialTheme.typography.displaySmall,
                color = GoldCoin,
                letterSpacing = 2.sp
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Match • Sparkle • Conquer",
                style = MaterialTheme.typography.titleMedium,
                color = SoftLavender
            )
        }
    }
}

@Composable
fun WelcomeScreen(
    onStartPlaying: () -> Unit,
    onOpenTutorial: () -> Unit
) {
    GemPopBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(Modifier.height(24.dp))

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    listOf(GemType.RUBY, GemType.SAPPHIRE, GemType.EMERALD, GemType.TOPAZ, GemType.AMETHYST).forEachIndexed { idx, type ->
                        Box(modifier = Modifier.size(52.dp)) {
                            GemCellCanvas(
                                cell = BoardCell(Position(0, idx), Gem(idx.toLong(), type)),
                                isSelected = false,
                                isHinted = false
                            )
                        }
                    }
                }
                Spacer(Modifier.height(28.dp))
                Text(
                    text = "Welcome to\nGEM POP",
                    style = MaterialTheme.typography.displaySmall,
                    color = GoldCoin,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "Explore 50 handcrafted puzzle boards, forge dazzling special gems, shatter icy vaults, and play completely offline!",
                    style = MaterialTheme.typography.bodyLarge,
                    color = SoftLavender,
                    textAlign = TextAlign.Center
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GlossyPrimaryButton(
                    text = "Let's Play!",
                    icon = Icons.Rounded.PlayArrow,
                    onClick = onStartPlaying,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = onOpenTutorial,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.HelpOutline, contentDescription = null, tint = SkyCrystal)
                    Spacer(Modifier.width(8.dp))
                    Text("How to Play", color = SkyCrystal, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun MainMenuScreen(
    preferences: PlayerPreferences,
    totalStars: Int,
    todayKey: String,
    onContinueLevel: (Int) -> Unit,
    onOpenLevelMap: () -> Unit,
    onOpenDailyRewards: () -> Unit,
    onOpenShop: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenAchievements: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenTutorial: () -> Unit
) {
    val hasDailyRewardAvailable = preferences.lastLoginDay != todayKey || preferences.lastDailyBoosterDay != todayKey

    GemPopBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top wallet & stars bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(MidnightCard)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Rounded.Star, contentDescription = null, tint = GoldCoin, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("$totalStars / 150", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
                CoinBadge(coins = preferences.coins)
            }

            Spacer(Modifier.height(24.dp))

            // Hero Crest
            Box(
                modifier = Modifier
                    .size(110.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(listOf(AmethystMain.copy(alpha = 0.55f), MidnightCard))
                    )
                    .border(2.5.dp, GoldCoin, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Box(modifier = Modifier.size(76.dp)) {
                    GemCellCanvas(
                        cell = BoardCell(Position(0, 0), Gem(99L, GemType.DIAMOND, SpecialGemType.COLOR_BLAST)),
                        isSelected = false,
                        isHinted = false
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            Text(
                text = "GEM POP",
                style = MaterialTheme.typography.displaySmall,
                color = GoldCoin,
                letterSpacing = 2.sp
            )
            Text(
                text = "Lv.${preferences.playerLevel} ${preferences.playerName}",
                style = MaterialTheme.typography.bodyLarge,
                color = SoftLavender
            )

            Spacer(Modifier.height(26.dp))

            // Continue / Play Hero Buttons
            GlossyPrimaryButton(
                text = "Continue • Level ${preferences.highestUnlockedLevel}",
                icon = Icons.Rounded.PlayArrow,
                onClick = { onContinueLevel(preferences.highestUnlockedLevel) },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(12.dp))

            Button(
                onClick = onOpenLevelMap,
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(containerColor = SkyCrystal, contentColor = NightIndigo),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            ) {
                Icon(Icons.Rounded.Map, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Play • Level Map (50 Levels)", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
            }

            Spacer(Modifier.height(20.dp))

            // Menu Feature Grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MenuTile(
                    title = "Daily Rewards",
                    subtitle = if (hasDailyRewardAvailable) "Ready!" else "${preferences.streakDays}d streak",
                    icon = Icons.Rounded.CardGiftcard,
                    accent = if (hasDailyRewardAvailable) MintGlow else GoldCoin,
                    onClick = onOpenDailyRewards,
                    modifier = Modifier.weight(1f)
                )
                MenuTile(
                    title = "Booster Shop",
                    subtitle = "Coins & Bundles",
                    icon = Icons.Rounded.ShoppingBag,
                    accent = RubyMain,
                    onClick = onOpenShop,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MenuTile(
                    title = "Profile",
                    subtitle = "XP & Stats",
                    icon = Icons.Rounded.Person,
                    accent = SapphireMain,
                    onClick = onOpenProfile,
                    modifier = Modifier.weight(1f)
                )
                MenuTile(
                    title = "Achievements",
                    subtitle = "Trophies & Coins",
                    icon = Icons.Rounded.EmojiEvents,
                    accent = EmeraldMain,
                    onClick = onOpenAchievements,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MenuTile(
                    title = "Tutorial",
                    subtitle = "Combos & Rules",
                    icon = Icons.Rounded.AutoAwesome,
                    accent = AmethystMain,
                    onClick = onOpenTutorial,
                    modifier = Modifier.weight(1f)
                )
                MenuTile(
                    title = "Settings",
                    subtitle = "Audio & Alerts",
                    icon = Icons.Rounded.Settings,
                    accent = SoftLavender,
                    onClick = onOpenSettings,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun MenuTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = MidnightCard,
        modifier = modifier.border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(28.dp))
            Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text(subtitle, color = accent, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }
    }
}

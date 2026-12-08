package com.gempop.game.ui.components

import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gempop.game.engine.LevelObjective
import com.gempop.game.engine.ObjectiveType
import com.gempop.game.ui.theme.DeepRoyalPurple
import com.gempop.game.ui.theme.GoldCoin
import com.gempop.game.ui.theme.GoldDeep
import com.gempop.game.ui.theme.MidnightCard
import com.gempop.game.ui.theme.NightIndigo
import com.gempop.game.ui.theme.SoftLavender

@Composable
fun GemPopBackground(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(NightIndigo, DeepRoyalPurple, Color(0xFF170D38))
                )
            )
    ) {
        content()
    }
}

@Composable
fun GlossyPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    containerColor: Color = GoldCoin,
    contentColor: Color = NightIndigo
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(20.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 14.dp),
        modifier = modifier
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text = text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
fun CoinBadge(coins: Int, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(MidnightCard)
            .border(1.5.dp, GoldDeep, RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.MonetizationOn,
            contentDescription = "Coins",
            tint = GoldCoin,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = "$coins",
            color = GoldCoin,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 14.sp
        )
    }
}

@Composable
fun ScreenTopBar(
    title: String,
    onBack: () -> Unit,
    coins: Int? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(MidnightCard)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = Color.White
            )
        }
        if (coins != null) {
            CoinBadge(coins = coins)
        }
    }
}

@Composable
fun StarRow(
    stars: Int,
    maxStars: Int = 3,
    starSizeDp: Int = 28
) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        for (i in 1..maxStars) {
            val earned = i <= stars
            Icon(
                imageVector = if (earned) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                contentDescription = if (earned) "Earned star" else "Empty star",
                tint = if (earned) GoldCoin else SoftLavender.copy(alpha = 0.35f),
                modifier = Modifier.size(starSizeDp.dp)
            )
        }
    }
}

@Composable
fun AnimatedScoreCounter(
    score: Int,
    label: String = "Score"
) {
    val animated by animateIntAsState(
        targetValue = score,
        animationSpec = tween(durationMillis = 320),
        label = "score_anim"
    )
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, color = SoftLavender, fontSize = 11.sp)
        Text(
            text = "$animated",
            color = Color.White,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 18.sp
        )
    }
}

fun LevelObjective.formatLabel(): String = when (type) {
    ObjectiveType.REACH_SCORE -> "Reach $targetAmount Score"
    ObjectiveType.COLLECT_GEMS -> "Collect $targetAmount ${targetGem?.displayName ?: "Gems"}"
    ObjectiveType.CLEAR_ICE -> "Break $targetAmount Ice Tiles"
    ObjectiveType.CLEAR_WOOD -> "Smash $targetAmount Wood Crates"
    ObjectiveType.CLEAR_STONE -> "Shatter $targetAmount Stone Blockers"
    ObjectiveType.CLEAR_FROZEN -> "Thaw $targetAmount Frozen Cells"
    ObjectiveType.CLEAR_LOCKED -> "Unlock $targetAmount Chained Gems"
    ObjectiveType.COLLECT_DIAMONDS -> "Drop $targetAmount Diamond Relics"
}

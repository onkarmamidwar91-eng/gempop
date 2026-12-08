package com.gempop.game.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val GemPopColorScheme = darkColorScheme(
    primary = GoldCoin,
    onPrimary = NightIndigo,
    secondary = SkyCrystal,
    onSecondary = NightIndigo,
    tertiary = MintGlow,
    background = NightIndigo,
    onBackground = Color.White,
    surface = DeepRoyalPurple,
    onSurface = Color.White,
    surfaceVariant = MidnightCard,
    onSurfaceVariant = SoftLavender,
    error = CoralAlert,
    onError = Color.White
)

private val GemPopShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun GemPopTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = GemPopColorScheme,
        typography = GemPopTypography,
        shapes = GemPopShapes,
        content = content
    )
}

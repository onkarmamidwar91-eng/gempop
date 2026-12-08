package com.gempop.game.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import com.gempop.game.engine.BoardCell
import com.gempop.game.engine.Gem
import com.gempop.game.engine.GemType
import com.gempop.game.engine.ObstacleType
import com.gempop.game.engine.SpecialGemType
import com.gempop.game.ui.theme.AmethystMain
import com.gempop.game.ui.theme.EmeraldMain
import com.gempop.game.ui.theme.RubyMain
import com.gempop.game.ui.theme.SapphireMain
import com.gempop.game.ui.theme.TopazMain
import com.gempop.game.ui.theme.highlightColor
import com.gempop.game.ui.theme.primaryColor
import com.gempop.game.ui.theme.shadowColor
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun GemCellCanvas(
    cell: BoardCell,
    isSelected: Boolean,
    isHinted: Boolean,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "gem_pulse")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(650, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )
    val spin by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(3200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "spin"
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        if (cell.isRestricted) return@Canvas

        val pad = size.minDimension * 0.08f
        val innerSize = size.minDimension - pad * 2

        // Frozen floor tile underneath
        if (cell.frozenLayers > 0) {
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0x997CE8FF), Color(0xAA29A8DF))
                ),
                topLeft = Offset(2f, 2f),
                size = Size(size.width - 4f, size.height - 4f),
                cornerRadius = CornerRadius(12f, 12f)
            )
            if (cell.frozenLayers >= 2) {
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.7f),
                    topLeft = Offset(4f, 4f),
                    size = Size(size.width - 8f, size.height - 8f),
                    cornerRadius = CornerRadius(10f, 10f),
                    style = Stroke(width = 3f)
                )
            }
        }

        // Solid blockers (Wooden Crate / Stone Blocker)
        if (cell.obstacle == ObstacleType.WOOD_CRATE) {
            drawWoodCrate(cell.obstacleLayers)
            return@Canvas
        }
        if (cell.obstacle == ObstacleType.STONE_BLOCKER) {
            drawStoneBlocker(cell.obstacleLayers)
            return@Canvas
        }

        // Selection or Hint highlight ring
        if (isSelected || isHinted) {
            val ringColor = if (isSelected) Color(0xFFFFD84D) else Color(0xFF4CF5C5)
            drawRoundRect(
                color = ringColor.copy(alpha = 0.32f),
                topLeft = Offset(2f, 2f),
                size = Size(size.width - 4f, size.height - 4f),
                cornerRadius = CornerRadius(14f, 14f)
            )
            drawRoundRect(
                color = ringColor,
                topLeft = Offset(3f, 3f),
                size = Size(size.width - 6f, size.height - 6f),
                cornerRadius = CornerRadius(14f, 14f),
                style = Stroke(width = if (isSelected) 4f else 3f)
            )
        }

        val gem = cell.gem
        if (gem != null) {
            val scale = when {
                isSelected -> pulse
                gem.special != SpecialGemType.NONE -> 1f + (pulse - 1f) * 0.45f
                else -> 1f
            }
            val cx = size.width / 2f
            val cy = size.height / 2f
            val radius = (innerSize / 2f) * scale

            drawGemShape(gem, Offset(cx, cy), radius, spin)
        }

        // Ice shell overlay
        if (cell.obstacle == ObstacleType.ICE && cell.obstacleLayers > 0) {
            drawIceOverlay(cell.obstacleLayers)
        }

        // Locked chains overlay
        if (cell.obstacle == ObstacleType.LOCKED && cell.obstacleLayers > 0) {
            drawLockedChains()
        }
    }
}

private fun DrawScope.drawGemShape(
    gem: Gem,
    center: Offset,
    radius: Float,
    spinDegrees: Float
) {
    val main = gem.type.primaryColor()
    val hi = gem.type.highlightColor()
    val dark = gem.type.shadowColor()
    val brush = Brush.linearGradient(
        colors = listOf(hi, main, dark),
        start = Offset(center.x - radius, center.y - radius),
        end = Offset(center.x + radius, center.y + radius)
    )

    // Special outer aura
    if (gem.special == SpecialGemType.COLOR_BLAST || gem.special == SpecialGemType.RAINBOW) {
        rotate(spinDegrees, pivot = center) {
            val auraBrush = Brush.sweepGradient(
                colors = listOf(RubyMain, TopazMain, EmeraldMain, SapphireMain, AmethystMain, RubyMain),
                center = center
            )
            drawCircle(brush = auraBrush, radius = radius * 1.04f, center = center, alpha = 0.85f)
        }
    } else if (gem.special == SpecialGemType.BOMB) {
        drawCircle(
            color = Color(0xFFFF9800).copy(alpha = 0.35f),
            radius = radius * 1.08f,
            center = center
        )
    }

    val path = when (gem.type) {
        GemType.RUBY -> buildPolygonPath(center, radius, sides = 8, rotationOffset = PI / 8)
        GemType.SAPPHIRE -> buildKiteDiamondPath(center, radius)
        GemType.EMERALD -> buildBevelRectPath(center, radius)
        GemType.TOPAZ -> buildPolygonPath(center, radius, sides = 6, rotationOffset = 0.0)
        GemType.AMETHYST -> buildCrestPath(center, radius)
        GemType.DIAMOND -> buildCrownDiamondPath(center, radius)
    }

    drawPath(path = path, brush = brush)
    drawPath(path = path, color = Color.White.copy(alpha = 0.55f), style = Stroke(width = 2.2f))

    // Distinct inner symbol per gem type (colorblind-friendly)
    drawInnerSymbol(gem.type, center, radius * 0.42f)

    // Glossy specular top highlight
    drawOval(
        color = Color.White.copy(alpha = 0.45f),
        topLeft = Offset(center.x - radius * 0.45f, center.y - radius * 0.68f),
        size = Size(radius * 0.65f, radius * 0.28f)
    )

    // Special gem markings
    when (gem.special) {
        SpecialGemType.STRIPED_HORIZONTAL -> {
            for (dy in listOf(-radius * 0.32f, 0f, radius * 0.32f)) {
                drawLine(
                    color = Color.White.copy(alpha = 0.92f),
                    start = Offset(center.x - radius * 0.72f, center.y + dy),
                    end = Offset(center.x + radius * 0.72f, center.y + dy),
                    strokeWidth = 4.2f,
                    cap = StrokeCap.Round
                )
            }
        }

        SpecialGemType.STRIPED_VERTICAL -> {
            for (dx in listOf(-radius * 0.32f, 0f, radius * 0.32f)) {
                drawLine(
                    color = Color.White.copy(alpha = 0.92f),
                    start = Offset(center.x + dx, center.y - radius * 0.72f),
                    end = Offset(center.x + dx, center.y + radius * 0.72f),
                    strokeWidth = 4.2f,
                    cap = StrokeCap.Round
                )
            }
        }

        SpecialGemType.BOMB -> {
            drawCircle(
                color = Color(0xFFFFEA70),
                radius = radius * 0.36f,
                center = center,
                style = Stroke(width = 3.5f)
            )
            drawCircle(
                color = Color(0xFFFF5722),
                radius = radius * 0.18f,
                center = center
            )
        }

        SpecialGemType.COLOR_BLAST -> {
            drawStarSymbol(center, radius * 0.65f, points = 6, color = Color.White)
        }

        SpecialGemType.RAINBOW -> {
            drawCircle(
                color = Color.White,
                radius = radius * 0.46f,
                center = center,
                style = Stroke(width = 4f)
            )
            drawStarSymbol(center, radius * 0.42f, points = 4, color = Color(0xFFFFF49C))
        }

        SpecialGemType.NONE -> Unit
    }
}

private fun DrawScope.drawInnerSymbol(type: GemType, center: Offset, r: Float) {
    val symColor = Color.White.copy(alpha = 0.48f)
    when (type) {
        GemType.RUBY -> {
            // Inner triangle-heart facet
            val p = Path().apply {
                moveTo(center.x, center.y + r * 0.75f)
                lineTo(center.x - r * 0.75f, center.y - r * 0.25f)
                lineTo(center.x, center.y - r * 0.6f)
                lineTo(center.x + r * 0.75f, center.y - r * 0.25f)
                close()
            }
            drawPath(p, color = symColor, style = Stroke(width = 2.4f))
        }

        GemType.SAPPHIRE -> drawStarSymbol(center, r, points = 4, color = symColor)

        GemType.EMERALD -> {
            drawRect(
                color = symColor,
                topLeft = Offset(center.x - r * 0.55f, center.y - r * 0.55f),
                size = Size(r * 1.1f, r * 1.1f),
                style = Stroke(width = 2.4f)
            )
        }

        GemType.TOPAZ -> {
            drawCircle(color = symColor, radius = r * 0.55f, center = center, style = Stroke(width = 2.6f))
            drawCircle(color = symColor, radius = r * 0.2f, center = center)
        }

        GemType.AMETHYST -> {
            val p = Path().apply {
                moveTo(center.x, center.y - r * 0.75f)
                lineTo(center.x + r * 0.65f, center.y + r * 0.55f)
                lineTo(center.x - r * 0.65f, center.y + r * 0.55f)
                close()
            }
            drawPath(p, color = symColor, style = Stroke(width = 2.4f))
        }

        GemType.DIAMOND -> {
            drawStarSymbol(center, r * 0.9f, points = 4, color = Color(0xFF42B5FF))
        }
    }
}

private fun DrawScope.drawStarSymbol(center: Offset, radius: Float, points: Int, color: Color) {
    val path = Path()
    val total = points * 2
    for (i in 0 until total) {
        val angle = (i * PI / points) - PI / 2
        val r = if (i % 2 == 0) radius else radius * 0.42f
        val x = center.x + (r * cos(angle)).toFloat()
        val y = center.y + (r * sin(angle)).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, color = color)
}

private fun buildPolygonPath(center: Offset, radius: Float, sides: Int, rotationOffset: Double): Path {
    val path = Path()
    for (i in 0 until sides) {
        val angle = rotationOffset + (2.0 * PI * i / sides)
        val x = center.x + (radius * cos(angle)).toFloat()
        val y = center.y + (radius * sin(angle)).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}

private fun buildKiteDiamondPath(center: Offset, radius: Float): Path = Path().apply {
    moveTo(center.x, center.y - radius)
    lineTo(center.x + radius * 0.86f, center.y - radius * 0.08f)
    lineTo(center.x, center.y + radius)
    lineTo(center.x - radius * 0.86f, center.y - radius * 0.08f)
    close()
}

private fun buildBevelRectPath(center: Offset, radius: Float): Path {
    val w = radius * 0.86f
    val b = radius * 0.34f
    return Path().apply {
        moveTo(center.x - w + b, center.y - w)
        lineTo(center.x + w - b, center.y - w)
        lineTo(center.x + w, center.y - w + b)
        lineTo(center.x + w, center.y + w - b)
        lineTo(center.x + w - b, center.y + w)
        lineTo(center.x - w + b, center.y + w)
        lineTo(center.x - w, center.y + w - b)
        lineTo(center.x - w, center.y - w + b)
        close()
    }
}

private fun buildCrestPath(center: Offset, radius: Float): Path = Path().apply {
    moveTo(center.x, center.y - radius)
    lineTo(center.x + radius * 0.88f, center.y - radius * 0.25f)
    lineTo(center.x + radius * 0.62f, center.y + radius * 0.88f)
    lineTo(center.x - radius * 0.62f, center.y + radius * 0.88f)
    lineTo(center.x - radius * 0.88f, center.y - radius * 0.25f)
    close()
}

private fun buildCrownDiamondPath(center: Offset, radius: Float): Path = Path().apply {
    moveTo(center.x - radius * 0.58f, center.y - radius * 0.72f)
    lineTo(center.x + radius * 0.58f, center.y - radius * 0.72f)
    lineTo(center.x + radius * 0.96f, center.y - radius * 0.16f)
    lineTo(center.x, center.y + radius * 0.94f)
    lineTo(center.x - radius * 0.96f, center.y - radius * 0.16f)
    close()
}

private fun DrawScope.drawIceOverlay(layers: Int) {
    val alpha = if (layers >= 2) 0.58f else 0.36f
    drawRoundRect(
        color = Color(0xFFB8F0FF).copy(alpha = alpha),
        topLeft = Offset(3f, 3f),
        size = Size(size.width - 6f, size.height - 6f),
        cornerRadius = CornerRadius(10f, 10f)
    )
    drawRoundRect(
        color = Color.White.copy(alpha = 0.85f),
        topLeft = Offset(4f, 4f),
        size = Size(size.width - 8f, size.height - 8f),
        cornerRadius = CornerRadius(10f, 10f),
        style = Stroke(width = if (layers >= 2) 4f else 2.5f)
    )
    if (layers == 1) {
        drawLine(
            color = Color.White.copy(alpha = 0.75f),
            start = Offset(size.width * 0.2f, size.height * 0.2f),
            end = Offset(size.width * 0.65f, size.height * 0.7f),
            strokeWidth = 2f
        )
    }
}

private fun DrawScope.drawWoodCrate(layers: Int) {
    val p = size.minDimension * 0.08f
    val boxSize = Size(size.width - p * 2, size.height - p * 2)
    drawRoundRect(
        brush = Brush.linearGradient(listOf(Color(0xFFB67438), Color(0xFF7D491D))),
        topLeft = Offset(p, p),
        size = boxSize,
        cornerRadius = CornerRadius(10f, 10f)
    )
    drawRoundRect(
        color = Color(0xFFE0A465),
        topLeft = Offset(p, p),
        size = boxSize,
        cornerRadius = CornerRadius(10f, 10f),
        style = Stroke(width = 3f)
    )
    // Cross plank
    drawLine(
        color = Color(0xFF5A310F),
        start = Offset(p + 6f, p + 6f),
        end = Offset(size.width - p - 6f, size.height - p - 6f),
        strokeWidth = 4f
    )
    if (layers >= 2) {
        drawLine(
            color = Color(0xFF5A310F),
            start = Offset(size.width - p - 6f, p + 6f),
            end = Offset(p + 6f, size.height - p - 6f),
            strokeWidth = 4f
        )
    }
}

private fun DrawScope.drawStoneBlocker(layers: Int) {
    val p = size.minDimension * 0.07f
    val boxSize = Size(size.width - p * 2, size.height - p * 2)
    drawRoundRect(
        brush = Brush.linearGradient(listOf(Color(0xFF8C98A8), Color(0xFF47515E))),
        topLeft = Offset(p, p),
        size = boxSize,
        cornerRadius = CornerRadius(12f, 12f)
    )
    drawRoundRect(
        color = Color(0xFFC2CBD6),
        topLeft = Offset(p, p),
        size = boxSize,
        cornerRadius = CornerRadius(12f, 12f),
        style = Stroke(width = 3f)
    )
    if (layers <= 2) {
        drawLine(
            color = Color(0xFF282E38),
            start = Offset(size.width * 0.25f, size.height * 0.25f),
            end = Offset(size.width * 0.65f, size.height * 0.6f),
            strokeWidth = 3f
        )
    }
    if (layers == 1) {
        drawLine(
            color = Color(0xFF282E38),
            start = Offset(size.width * 0.72f, size.height * 0.3f),
            end = Offset(size.width * 0.32f, size.height * 0.78f),
            strokeWidth = 3f
        )
    }
}

private fun DrawScope.drawLockedChains() {
    val chainColor = Color(0xFFDCE4F2)
    drawLine(
        color = chainColor,
        start = Offset(4f, 4f),
        end = Offset(size.width - 4f, size.height - 4f),
        strokeWidth = 4.5f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = chainColor,
        start = Offset(size.width - 4f, 4f),
        end = Offset(4f, size.height - 4f),
        strokeWidth = 4.5f,
        cap = StrokeCap.Round
    )
    drawCircle(
        color = Color(0xFFFFC93C),
        radius = size.minDimension * 0.14f,
        center = Offset(size.width / 2f, size.height / 2f)
    )
}

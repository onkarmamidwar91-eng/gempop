package com.gempop.game.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import com.gempop.game.engine.BOARD_SIZE
import com.gempop.game.engine.BoardCell
import com.gempop.game.engine.Position
import com.gempop.game.engine.VisualEffectEvent
import com.gempop.game.ui.theme.BoardCellDark
import com.gempop.game.ui.theme.BoardCellLight
import com.gempop.game.ui.theme.GoldCoin
import com.gempop.game.ui.theme.primaryColor
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun BoardView(
    board: List<List<BoardCell>>,
    selectedPosition: Position?,
    swappingPair: Pair<Position, Position>?,
    revertingPair: Pair<Position, Position>?,
    hintPair: Pair<Position, Position>?,
    activeEffects: List<VisualEffectEvent>,
    onCellTap: (Position) -> Unit,
    onSwipeSwap: (Position, Position) -> Unit,
    modifier: Modifier = Modifier
) {
    if (board.isEmpty()) return

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0xFF140D33))
            .border(2.5.dp, Color(0xFF4B3799), RoundedCornerShape(22.dp))
            .padding(6.dp)
    ) {
        val boardWidthPx = with(LocalDensity.current) { maxWidth.toPx() }
        val cellPx = boardWidthPx / BOARD_SIZE
        val cellDp = maxWidth / BOARD_SIZE

        var dragStartPos by remember { mutableStateOf<Position?>(null) }
        var dragHandled by remember { mutableStateOf(false) }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(board) {
                    detectTapGestures { offset ->
                        val c = (offset.x / cellPx).toInt().coerceIn(0, BOARD_SIZE - 1)
                        val r = (offset.y / cellPx).toInt().coerceIn(0, BOARD_SIZE - 1)
                        onCellTap(Position(r, c))
                    }
                }
                .pointerInput(board) {
                    var totalDx = 0f
                    var totalDy = 0f
                    detectDragGestures(
                        onDragStart = { startOffset ->
                            val c = (startOffset.x / cellPx).toInt().coerceIn(0, BOARD_SIZE - 1)
                            val r = (startOffset.y / cellPx).toInt().coerceIn(0, BOARD_SIZE - 1)
                            dragStartPos = Position(r, c)
                            dragHandled = false
                            totalDx = 0f
                            totalDy = 0f
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            if (dragHandled) return@detectDragGestures
                            totalDx += dragAmount.x
                            totalDy += dragAmount.y
                            val threshold = cellPx * 0.34f
                            val origin = dragStartPos ?: return@detectDragGestures
                            if (abs(totalDx) > threshold || abs(totalDy) > threshold) {
                                dragHandled = true
                                val target = if (abs(totalDx) > abs(totalDy)) {
                                    Position(origin.row, origin.col + if (totalDx > 0) 1 else -1)
                                } else {
                                    Position(origin.row + if (totalDy > 0) 1 else -1, origin.col)
                                }
                                if (target.inBounds()) {
                                    onSwipeSwap(origin, target)
                                }
                            }
                        },
                        onDragEnd = {
                            dragStartPos = null
                            dragHandled = false
                        },
                        onDragCancel = {
                            dragStartPos = null
                            dragHandled = false
                        }
                    )
                }
        ) {
            // 1. Checkerboard cell backgrounds
            for (r in 0 until BOARD_SIZE) {
                for (c in 0 until BOARD_SIZE) {
                    val cell = board[r][c]
                    if (!cell.isRestricted) {
                        val bgColor = if ((r + c) % 2 == 0) BoardCellDark else BoardCellLight
                        Box(
                            modifier = Modifier
                                .offset { IntOffset((c * cellPx).roundToInt(), (r * cellPx).roundToInt()) }
                                .size(cellDp)
                                .padding(1.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(bgColor)
                        )
                    }
                }
            }

            // 2. Animated gems & obstacles
            for (r in 0 until BOARD_SIZE) {
                for (c in 0 until BOARD_SIZE) {
                    val cell = board[r][c]
                    if (cell.isRestricted) continue

                    val pos = Position(r, c)
                    val swapShift = computeSwapShift(pos, swappingPair, revertingPair, cellPx)
                    val animatedShiftX by animateFloatAsState(
                        targetValue = swapShift.x,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "shiftX_${r}_$c"
                    )
                    val animatedShiftY by animateFloatAsState(
                        targetValue = swapShift.y,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "shiftY_${r}_$c"
                    )

                    val isSelected = selectedPosition == pos
                    val isHinted = hintPair?.first == pos || hintPair?.second == pos
                    val a11yDesc = buildString {
                        append("Row ${r + 1} Column ${c + 1} ")
                        cell.gem?.let { append(it.type.displayName) }
                        if (cell.obstacle != com.gempop.game.engine.ObstacleType.NONE) {
                            append(" ${cell.obstacle.name}")
                        }
                    }

                    key(cell.gem?.id ?: (r * 100L + c)) {
                        Box(
                            modifier = Modifier
                                .offset {
                                    IntOffset(
                                        (c * cellPx + animatedShiftX).roundToInt(),
                                        (r * cellPx + animatedShiftY).roundToInt()
                                    )
                                }
                                .size(cellDp)
                                .graphicsLayer {
                                    if (isSelected) {
                                        scaleX = 1.08f
                                        scaleY = 1.08f
                                    }
                                }
                                .semantics { contentDescription = a11yDesc }
                        ) {
                            GemCellCanvas(
                                cell = cell,
                                isSelected = isSelected,
                                isHinted = isHinted
                            )
                        }
                    }
                }
            }

            // 3. Laser beams, explosions & color zap effects overlay
            if (activeEffects.isNotEmpty()) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    for (effect in activeEffects) {
                        when (effect) {
                            is VisualEffectEvent.LaserBeam -> {
                                val cx = (effect.origin.col + 0.5f) * cellPx
                                val cy = (effect.origin.row + 0.5f) * cellPx
                                val beamColor = effect.gemType.primaryColor()
                                val stroke = cellPx * 0.45f * effect.spanWidth
                                if (effect.horizontal) {
                                    drawLine(
                                        color = beamColor.copy(alpha = 0.55f),
                                        start = Offset(0f, cy),
                                        end = Offset(size.width, cy),
                                        strokeWidth = stroke,
                                        cap = StrokeCap.Round
                                    )
                                    drawLine(
                                        color = Color.White,
                                        start = Offset(0f, cy),
                                        end = Offset(size.width, cy),
                                        strokeWidth = stroke * 0.28f
                                    )
                                }
                                if (effect.vertical) {
                                    drawLine(
                                        color = beamColor.copy(alpha = 0.55f),
                                        start = Offset(cx, 0f),
                                        end = Offset(cx, size.height),
                                        strokeWidth = stroke,
                                        cap = StrokeCap.Round
                                    )
                                    drawLine(
                                        color = Color.White,
                                        start = Offset(cx, 0f),
                                        end = Offset(cx, size.height),
                                        strokeWidth = stroke * 0.28f
                                    )
                                }
                            }

                            is VisualEffectEvent.GemBurst -> {
                                val cx = (effect.position.col + 0.5f) * cellPx
                                val cy = (effect.position.row + 0.5f) * cellPx
                                val r = if (effect.isExplosion) cellPx * 1.45f else cellPx * 0.55f
                                drawCircle(
                                    color = effect.gemType.primaryColor().copy(alpha = 0.42f),
                                    radius = r,
                                    center = Offset(cx, cy)
                                )
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.7f),
                                    radius = r * 0.45f,
                                    center = Offset(cx, cy)
                                )
                            }

                            is VisualEffectEvent.ColorZap -> {
                                val ox = (effect.origin.col + 0.5f) * cellPx
                                val oy = (effect.origin.row + 0.5f) * cellPx
                                val c = effect.targetColor.primaryColor()
                                effect.targets.forEach { t ->
                                    val tx = (t.col + 0.5f) * cellPx
                                    val ty = (t.row + 0.5f) * cellPx
                                    drawLine(
                                        color = c.copy(alpha = 0.75f),
                                        start = Offset(ox, oy),
                                        end = Offset(tx, ty),
                                        strokeWidth = 6f,
                                        cap = StrokeCap.Round
                                    )
                                }
                            }

                            is VisualEffectEvent.ScorePopup -> Unit
                        }
                    }
                }
            }

            // 4. Floating score popups
            activeEffects.filterIsInstance<VisualEffectEvent.ScorePopup>().forEach { popup ->
                AnimatedVisibility(
                    visible = true,
                    enter = fadeIn() + scaleIn(),
                    exit = fadeOut() + scaleOut(),
                    modifier = Modifier.offset {
                        IntOffset(
                            (popup.position.col * cellPx).roundToInt().coerceIn(0, (boardWidthPx - cellPx * 2).roundToInt().coerceAtLeast(0)),
                            (popup.position.row * cellPx).roundToInt()
                        )
                    }
                ) {
                    Box(
                        modifier = Modifier
                            .background(Color(0xCC120B2E), RoundedCornerShape(10.dp))
                            .border(1.dp, GoldCoin, RoundedCornerShape(10.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val comboSuffix = if (popup.comboMultiplier > 1) " x${popup.comboMultiplier}!" else ""
                        Text(
                            text = "+${popup.points}$comboSuffix",
                            color = GoldCoin,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }
}

private fun computeSwapShift(
    pos: Position,
    swappingPair: Pair<Position, Position>?,
    revertingPair: Pair<Position, Position>?,
    cellPx: Float
): Offset {
    val active = swappingPair ?: revertingPair ?: return Offset.Zero
    val (a, b) = active
    val sign = if (swappingPair != null) 1f else 0.45f
    return when (pos) {
        a -> Offset((b.col - a.col) * cellPx * sign, (b.row - a.row) * cellPx * sign)
        b -> Offset((a.col - b.col) * cellPx * sign, (a.row - b.row) * cellPx * sign)
        else -> Offset.Zero
    }
}

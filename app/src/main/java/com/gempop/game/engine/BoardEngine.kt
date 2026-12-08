package com.gempop.game.engine

import java.util.concurrent.atomic.AtomicLong
import kotlin.random.Random

/**
 * Core deterministic & testable Match-3 Board Engine for Gem Pop.
 * Handles 8x8 board generation, swap validation, special gem creation & 7+ combinations,
 * chain reactions, obstacles, collectibles, gravity, cascades, deadlock detection, shuffle, and boosters.
 */
class BoardEngine(
    private val random: Random = Random.Default
) {
    private val idGenerator = AtomicLong(1L)

    fun nextGemId(): Long = idGenerator.getAndIncrement()

    fun createBoard(level: LevelConfig): Array<Array<BoardCell>> {
        val setupMap = level.cellSetups.associateBy { it.position }
        val colors = level.availableColors

        repeat(200) {
            val board = Array(BOARD_SIZE) { r ->
                Array(BOARD_SIZE) { c ->
                    val pos = Position(r, c)
                    val setup = setupMap[pos]
                    when {
                        setup?.obstacle == ObstacleType.RESTRICTED ->
                            BoardCell(pos, obstacle = ObstacleType.RESTRICTED)

                        setup?.obstacle == ObstacleType.WOOD_CRATE ->
                            BoardCell(pos, obstacle = ObstacleType.WOOD_CRATE, obstacleLayers = setup.layers.coerceAtLeast(1))

                        setup?.obstacle == ObstacleType.STONE_BLOCKER ->
                            BoardCell(pos, obstacle = ObstacleType.STONE_BLOCKER, obstacleLayers = setup.layers.coerceAtLeast(1))

                        setup?.hasCollectible == true ->
                            BoardCell(
                                position = pos,
                                gem = Gem(nextGemId(), GemType.DIAMOND, SpecialGemType.NONE, isCollectible = true),
                                obstacle = if (setup.obstacle == ObstacleType.FROZEN_CELL) ObstacleType.NONE else setup.obstacle,
                                obstacleLayers = if (setup.obstacle != ObstacleType.NONE && setup.obstacle != ObstacleType.FROZEN_CELL) setup.layers else 0,
                                frozenLayers = setup.frozenLayers
                            )

                        else -> {
                            val chosenColor = pickNonMatchingColor(boardPlaceholder = null, r = r, c = c, colors = colors)
                            val obstacle = if (setup?.obstacle == ObstacleType.FROZEN_CELL) ObstacleType.NONE else (setup?.obstacle ?: ObstacleType.NONE)
                            val obsLayers = if (obstacle != ObstacleType.NONE) (setup?.layers ?: 1) else 0
                            val frozen = setup?.frozenLayers ?: if (setup?.obstacle == ObstacleType.FROZEN_CELL) setup.layers.coerceAtLeast(1) else 0
                            BoardCell(
                                position = pos,
                                gem = Gem(
                                    id = nextGemId(),
                                    type = chosenColor,
                                    special = setup?.presetSpecial ?: SpecialGemType.NONE
                                ),
                                obstacle = obstacle,
                                obstacleLayers = obsLayers,
                                frozenLayers = frozen
                            )
                        }
                    }
                }
            }

            // Re-pick colors sequentially using the populated board so no initial matches exist
            for (r in 0 until BOARD_SIZE) {
                for (c in 0 until BOARD_SIZE) {
                    val cell = board[r][c]
                    if (cell.canContainGem && cell.gem != null && !cell.gem.isCollectible && cell.gem.special == SpecialGemType.NONE) {
                        val safeColor = pickNonMatchingColor(board, r, c, colors)
                        board[r][c] = cell.copy(gem = cell.gem.copy(type = safeColor))
                    }
                }
            }

            if (MatchDetector.findMatches(board).isEmpty() && findPossibleMoves(board).isNotEmpty()) {
                return board
            }
        }

        // Deterministic fallback if random attempts fail on very constrained boards
        val fallback = Array(BOARD_SIZE) { r ->
            Array(BOARD_SIZE) { c ->
                val pos = Position(r, c)
                val setup = setupMap[pos]
                if (setup?.obstacle == ObstacleType.RESTRICTED) {
                    BoardCell(pos, obstacle = ObstacleType.RESTRICTED)
                } else {
                    BoardCell(pos, gem = Gem(nextGemId(), colors[(r * 2 + c) % colors.size]))
                }
            }
        }
        return shuffleBoard(fallback, colors)
    }

    private fun pickNonMatchingColor(
        boardPlaceholder: Array<Array<BoardCell>>?,
        r: Int,
        c: Int,
        colors: List<GemType>
    ): GemType {
        if (boardPlaceholder == null) return colors[random.nextInt(colors.size)]
        val forbidden = mutableSetOf<GemType>()

        // Horizontal 2 to the left
        if (c >= 2 &&
            boardPlaceholder[r][c - 1].canMatchColor &&
            boardPlaceholder[r][c - 2].canMatchColor &&
            boardPlaceholder[r][c - 1].gem!!.type == boardPlaceholder[r][c - 2].gem!!.type
        ) {
            forbidden.add(boardPlaceholder[r][c - 1].gem!!.type)
        }
        // Vertical 2 above
        if (r >= 2 &&
            boardPlaceholder[r - 1][c].canMatchColor &&
            boardPlaceholder[r - 2][c].canMatchColor &&
            boardPlaceholder[r - 1][c].gem!!.type == boardPlaceholder[r - 2][c].gem!!.type
        ) {
            forbidden.add(boardPlaceholder[r - 1][c].gem!!.type)
        }

        val candidates = colors.filter { it !in forbidden }
        return if (candidates.isNotEmpty()) {
            candidates[random.nextInt(candidates.size)]
        } else {
            colors[random.nextInt(colors.size)]
        }
    }

    fun copyBoard(board: Array<Array<BoardCell>>): Array<Array<BoardCell>> =
        Array(board.size) { r -> board[r].copyOf() }

    fun isValidSwap(
        board: Array<Array<BoardCell>>,
        from: Position,
        to: Position,
        freeSwap: Boolean = false
    ): Boolean {
        if (!from.inBounds() || !to.inBounds() || !from.isAdjacentTo(to)) return false
        val c1 = board[from.row][from.col]
        val c2 = board[to.row][to.col]
        if (!c1.canSwap || !c2.canSwap) return false

        val g1 = c1.gem!!
        val g2 = c2.gem!!

        if (freeSwap) return true
        if (g1.special != SpecialGemType.NONE && g2.special != SpecialGemType.NONE) return true
        if (g1.special.isColorUniversal() || g2.special.isColorUniversal()) return true

        val testBoard = copyBoard(board)
        testBoard[from.row][from.col] = c1.copy(gem = g2)
        testBoard[to.row][to.col] = c2.copy(gem = g1)
        return MatchDetector.findMatches(testBoard).isNotEmpty()
    }

    fun findPossibleMoves(board: Array<Array<BoardCell>>): List<Move> {
        val moves = mutableListOf<Move>()
        for (r in 0 until BOARD_SIZE) {
            for (c in 0 until BOARD_SIZE) {
                val p = Position(r, c)
                if (c + 1 < BOARD_SIZE) {
                    val right = Position(r, c + 1)
                    if (isValidSwap(board, p, right)) moves.add(Move(p, right))
                }
                if (r + 1 < BOARD_SIZE) {
                    val down = Position(r + 1, c)
                    if (isValidSwap(board, p, down)) moves.add(Move(p, down))
                }
            }
        }
        return moves
    }

    fun isDeadlocked(board: Array<Array<BoardCell>>): Boolean = findPossibleMoves(board).isEmpty()

    fun shuffleBoard(
        board: Array<Array<BoardCell>>,
        availableColors: List<GemType> = GemType.standardColors
    ): Array<Array<BoardCell>> {
        val movablePositions = mutableListOf<Position>()
        val movableGems = mutableListOf<Gem>()

        for (r in 0 until BOARD_SIZE) {
            for (c in 0 until BOARD_SIZE) {
                val cell = board[r][c]
                if (cell.canSwap && cell.gem != null) {
                    movablePositions.add(Position(r, c))
                    movableGems.add(cell.gem)
                }
            }
        }

        if (movablePositions.size < 3) return copyBoard(board)

        repeat(80) {
            val shuffled = movableGems.shuffled(random)
            val candidate = copyBoard(board)
            for (i in movablePositions.indices) {
                val pos = movablePositions[i]
                candidate[pos.row][pos.col] = candidate[pos.row][pos.col].copy(gem = shuffled[i])
            }
            if (MatchDetector.findMatches(candidate).isEmpty() && findPossibleMoves(candidate).isNotEmpty()) {
                return candidate
            }
        }

        // Force a clean solvable layout if random shuffles had collisions
        val forced = copyBoard(board)
        for (r in 0 until BOARD_SIZE) {
            for (c in 0 until BOARD_SIZE) {
                val cell = forced[r][c]
                if (cell.canSwap && cell.gem != null) {
                    val color = pickNonMatchingColor(forced, r, c, availableColors)
                    forced[r][c] = cell.copy(gem = cell.gem.copy(type = color))
                }
            }
        }

        // If still deadlocked, inject a guaranteed 1-swap pattern on first 4 consecutive playable cells
        if (findPossibleMoves(forced).isEmpty()) {
            val targetColor = availableColors.first()
            val rowCandidates = (0 until BOARD_SIZE).firstNotNullOfOrNull { r ->
                val playableCols = (0 until BOARD_SIZE - 3).firstOrNull { c ->
                    forced[r][c].canSwap && forced[r][c + 1].canSwap &&
                        forced[r][c + 2].canSwap && forced[r][c + 3].canSwap
                }
                if (playableCols != null) r to playableCols else null
            }
            if (rowCandidates != null) {
                val (r, c) = rowCandidates
                val otherColor = availableColors.last()
                forced[r][c] = forced[r][c].copy(gem = forced[r][c].gem!!.copy(type = targetColor))
                forced[r][c + 1] = forced[r][c + 1].copy(gem = forced[r][c + 1].gem!!.copy(type = targetColor))
                forced[r][c + 2] = forced[r][c + 2].copy(gem = forced[r][c + 2].gem!!.copy(type = otherColor))
                forced[r][c + 3] = forced[r][c + 3].copy(gem = forced[r][c + 3].gem!!.copy(type = targetColor))
            }
        }

        return forced
    }

    /**
     * Executes a validated swap and resolves the immediate match or special combination.
     */
    fun executeSwap(
        board: Array<Array<BoardCell>>,
        from: Position,
        to: Position,
        freeSwap: Boolean = false
    ): ResolutionStepResult? {
        if (!isValidSwap(board, from, to, freeSwap)) return null

        val working = copyBoard(board)
        val g1 = working[from.row][from.col].gem!!
        val g2 = working[to.row][to.col].gem!!

        working[from.row][from.col] = working[from.row][from.col].copy(gem = g2)
        working[to.row][to.col] = working[to.row][to.col].copy(gem = g1)

        // 1. Check Special + Special combinations
        if (g1.special != SpecialGemType.NONE && g2.special != SpecialGemType.NONE) {
            return resolveSpecialCombo(working, from, to, g1, g2)
        }

        // 2. Check ColorBlast / Rainbow + Normal gem
        if (g1.special.isColorUniversal() || g2.special.isColorUniversal()) {
            val universalPos = if (g1.special.isColorUniversal()) to else from
            val partnerGem = if (g1.special.isColorUniversal()) g2 else g1
            return resolveUniversalColorClear(
                board = working,
                origin = universalPos,
                targetColor = partnerGem.type,
                comboCount = 1,
                cascadeDepth = 0
            )
        }

        // 3. Normal match resolution
        val matches = MatchDetector.findMatches(working, setOf(from, to))
        if (matches.isEmpty()) {
            // Valid only under freeSwap without creating an immediate match
            return ResolutionStepResult(
                board = working,
                clearedPositions = emptySet(),
                newlySpawnedSpecials = emptyList(),
                scoreGained = 0,
                comboCount = 0,
                cascadeDepth = 0,
                gemsCollected = emptyMap(),
                iceCleared = 0,
                woodCleared = 0,
                stoneCleared = 0,
                frozenCleared = 0,
                lockedCleared = 0,
                diamondsCollected = 0,
                effects = emptyList(),
                specialsTriggered = 0
            )
        }

        return resolveMatches(
            board = working,
            matches = matches,
            comboCount = 1,
            cascadeDepth = 0
        )
    }

    /**
     * Resolves any cascading matches after gravity & refill.
     */
    fun resolveCascade(
        board: Array<Array<BoardCell>>,
        cascadeDepth: Int,
        currentCombo: Int
    ): ResolutionStepResult? {
        val matches = MatchDetector.findMatches(board)
        if (matches.isEmpty()) return null
        return resolveMatches(
            board = copyBoard(board),
            matches = matches,
            comboCount = currentCombo + 1,
            cascadeDepth = cascadeDepth
        )
    }

    private fun resolveSpecialCombo(
        board: Array<Array<BoardCell>>,
        posA: Position,
        posB: Position,
        gemA: Gem,
        gemB: Gem
    ): ResolutionStepResult {
        val sA = gemA.special
        val sB = gemB.special
        val center = posB
        val targets = linkedSetOf(posA, posB)
        val effects = mutableListOf<VisualEffectEvent>()
        var bonusScore = 400

        when {
            // Rainbow + Rainbow OR ColorBlast + ColorBlast OR Rainbow + ColorBlast -> Clear ENTIRE board!
            sA.isColorUniversal() && sB.isColorUniversal() -> {
                for (r in 0 until BOARD_SIZE) {
                    for (c in 0 until BOARD_SIZE) {
                        if (board[r][c].isPlayable) targets.add(Position(r, c))
                    }
                }
                effects.add(VisualEffectEvent.ColorZap(nextGemId(), center, targets.toList(), GemType.DIAMOND))
                bonusScore = 1500
            }

            // ColorBlast/Rainbow + Striped -> Convert all gems of striped gem's color to Striped & fire!
            (sA.isColorUniversal() && sB.isStriped()) || (sB.isColorUniversal() && sA.isStriped()) -> {
                val targetColor = if (sA.isStriped()) gemA.type else gemB.type
                val converted = mutableListOf<Position>()
                for (r in 0 until BOARD_SIZE) {
                    for (c in 0 until BOARD_SIZE) {
                        val cell = board[r][c]
                        if (cell.canMatchColor && cell.gem?.type == targetColor) {
                            val p = Position(r, c)
                            converted.add(p)
                            val horizontal = (r + c) % 2 == 0
                            if (horizontal) {
                                for (cc in 0 until BOARD_SIZE) targets.add(Position(r, cc))
                            } else {
                                for (rr in 0 until BOARD_SIZE) targets.add(Position(rr, c))
                            }
                            effects.add(
                                VisualEffectEvent.LaserBeam(
                                    id = nextGemId(),
                                    origin = p,
                                    horizontal = horizontal,
                                    vertical = !horizontal,
                                    gemType = targetColor
                                )
                            )
                        }
                    }
                }
                effects.add(VisualEffectEvent.ColorZap(nextGemId(), center, converted, targetColor))
                bonusScore = 1100
            }

            // ColorBlast/Rainbow + Bomb -> Convert all gems of bomb gem's color into Bombs & detonate 3x3!
            (sA.isColorUniversal() && sB == SpecialGemType.BOMB) || (sB.isColorUniversal() && sA == SpecialGemType.BOMB) -> {
                val targetColor = if (sA == SpecialGemType.BOMB) gemA.type else gemB.type
                val converted = mutableListOf<Position>()
                for (r in 0 until BOARD_SIZE) {
                    for (c in 0 until BOARD_SIZE) {
                        val cell = board[r][c]
                        if (cell.canMatchColor && cell.gem?.type == targetColor) {
                            val p = Position(r, c)
                            converted.add(p)
                            addAreaTargets(p, radius = 1, targets = targets)
                            effects.add(VisualEffectEvent.GemBurst(nextGemId(), p, targetColor, isExplosion = true))
                        }
                    }
                }
                effects.add(VisualEffectEvent.ColorZap(nextGemId(), center, converted, targetColor))
                bonusScore = 1200
            }

            // Striped + Striped -> Cross row + column laser!
            sA.isStriped() && sB.isStriped() -> {
                for (c in 0 until BOARD_SIZE) targets.add(Position(center.row, c))
                for (r in 0 until BOARD_SIZE) targets.add(Position(r, center.col))
                effects.add(
                    VisualEffectEvent.LaserBeam(
                        id = nextGemId(),
                        origin = center,
                        horizontal = true,
                        vertical = true,
                        gemType = gemB.type
                    )
                )
                bonusScore = 600
            }

            // Striped + Bomb -> Giant 3-row + 3-column mega laser!
            (sA.isStriped() && sB == SpecialGemType.BOMB) || (sB.isStriped() && sA == SpecialGemType.BOMB) -> {
                for (dr in -1..1) {
                    val rr = center.row + dr
                    if (rr in 0 until BOARD_SIZE) {
                        for (c in 0 until BOARD_SIZE) targets.add(Position(rr, c))
                    }
                }
                for (dc in -1..1) {
                    val cc = center.col + dc
                    if (cc in 0 until BOARD_SIZE) {
                        for (r in 0 until BOARD_SIZE) targets.add(Position(r, cc))
                    }
                }
                effects.add(
                    VisualEffectEvent.LaserBeam(
                        id = nextGemId(),
                        origin = center,
                        horizontal = true,
                        vertical = true,
                        gemType = gemB.type,
                        spanWidth = 3
                    )
                )
                effects.add(VisualEffectEvent.GemBurst(nextGemId(), center, gemB.type, isExplosion = true))
                bonusScore = 850
            }

            // Bomb + Bomb -> Giant 5x5 double blast!
            sA == SpecialGemType.BOMB && sB == SpecialGemType.BOMB -> {
                addAreaTargets(center, radius = 2, targets = targets)
                effects.add(VisualEffectEvent.GemBurst(nextGemId(), center, gemB.type, isExplosion = true))
                bonusScore = 900
            }
        }

        // Remove the two combo gems themselves first so chain reactions don't re-trigger them infinitely
        board[posA.row][posA.col] = board[posA.row][posA.col].copy(gem = null)
        board[posB.row][posB.col] = board[posB.row][posB.col].copy(gem = null)

        return applyAreaClearAndObstacles(
            board = board,
            initialCleared = targets,
            adjacentMatchCells = emptySet(),
            newlySpawnedSpecials = emptyList(),
            baseExtraScore = bonusScore,
            comboCount = 2,
            cascadeDepth = 0,
            seedEffects = effects,
            initialSpecialsTriggered = 2
        )
    }

    private fun resolveUniversalColorClear(
        board: Array<Array<BoardCell>>,
        origin: Position,
        targetColor: GemType,
        comboCount: Int,
        cascadeDepth: Int
    ): ResolutionStepResult {
        val targets = linkedSetOf(origin)
        val zapped = mutableListOf<Position>()
        for (r in 0 until BOARD_SIZE) {
            for (c in 0 until BOARD_SIZE) {
                val cell = board[r][c]
                if (cell.canMatchColor && cell.gem?.type == targetColor) {
                    val p = Position(r, c)
                    targets.add(p)
                    zapped.add(p)
                }
            }
        }
        val effects = listOf(
            VisualEffectEvent.ColorZap(nextGemId(), origin, zapped, targetColor)
        )
        board[origin.row][origin.col] = board[origin.row][origin.col].copy(gem = null)
        return applyAreaClearAndObstacles(
            board = board,
            initialCleared = targets,
            adjacentMatchCells = emptySet(),
            newlySpawnedSpecials = emptyList(),
            baseExtraScore = 500,
            comboCount = comboCount,
            cascadeDepth = cascadeDepth,
            seedEffects = effects,
            initialSpecialsTriggered = 1
        )
    }

    private fun resolveMatches(
        board: Array<Array<BoardCell>>,
        matches: List<MatchGroup>,
        comboCount: Int,
        cascadeDepth: Int
    ): ResolutionStepResult {
        val cleared = linkedSetOf<Position>()
        val spawns = mutableListOf<Pair<Position, SpecialGemType>>()
        val spawnColorMap = mutableMapOf<Position, GemType>()

        for (group in matches) {
            cleared.addAll(group.positions)
            if (group.spawnSpecial != SpecialGemType.NONE) {
                spawns.add(group.spawnAnchor to group.spawnSpecial)
                spawnColorMap[group.spawnAnchor] =
                    if (group.spawnSpecial == SpecialGemType.RAINBOW) GemType.DIAMOND else group.gemType
            }
        }

        val result = applyAreaClearAndObstacles(
            board = board,
            initialCleared = cleared,
            adjacentMatchCells = cleared,
            newlySpawnedSpecials = spawns,
            baseExtraScore = matches.sumOf { groupBonus(it.shape) },
            comboCount = comboCount,
            cascadeDepth = cascadeDepth,
            seedEffects = emptyList(),
            initialSpecialsTriggered = 0,
            spawnColorMap = spawnColorMap
        )

        return result
    }

    private fun groupBonus(shape: MatchShape): Int = when (shape) {
        MatchShape.THREE -> 0
        MatchShape.FOUR_LINE -> 120
        MatchShape.T_SHAPE, MatchShape.L_SHAPE -> 200
        MatchShape.FIVE_LINE -> 350
    }

    private fun applyAreaClearAndObstacles(
        board: Array<Array<BoardCell>>,
        initialCleared: Set<Position>,
        adjacentMatchCells: Set<Position>,
        newlySpawnedSpecials: List<Pair<Position, SpecialGemType>>,
        baseExtraScore: Int,
        comboCount: Int,
        cascadeDepth: Int,
        seedEffects: List<VisualEffectEvent>,
        initialSpecialsTriggered: Int,
        spawnColorMap: Map<Position, GemType> = emptyMap()
    ): ResolutionStepResult {
        val effects = seedEffects.toMutableList()
        val spawnPositions = newlySpawnedSpecials.map { it.first }.toSet()
        val finalAffected = linkedSetOf<Position>()
        val queue = ArrayDeque<Position>()
        val triggeredSpecials = mutableSetOf<Position>()
        var specialsCount = initialSpecialsTriggered

        initialCleared.forEach {
            if (it.inBounds() && board[it.row][it.col].isPlayable) {
                if (finalAffected.add(it)) queue.add(it)
            }
        }

        // Chain-reaction BFS for any special gems caught in the blast!
        while (queue.isNotEmpty()) {
            val pos = queue.removeFirst()
            val cell = board[pos.row][pos.col]
            val gem = cell.gem ?: continue
            if (gem.special != SpecialGemType.NONE && triggeredSpecials.add(pos)) {
                specialsCount++
                when (gem.special) {
                    SpecialGemType.STRIPED_HORIZONTAL -> {
                        effects.add(VisualEffectEvent.LaserBeam(nextGemId(), pos, horizontal = true, vertical = false, gemType = gem.type))
                        for (c in 0 until BOARD_SIZE) {
                            val p = Position(pos.row, c)
                            if (board[p.row][p.col].isPlayable && finalAffected.add(p)) queue.add(p)
                        }
                    }

                    SpecialGemType.STRIPED_VERTICAL -> {
                        effects.add(VisualEffectEvent.LaserBeam(nextGemId(), pos, horizontal = false, vertical = true, gemType = gem.type))
                        for (r in 0 until BOARD_SIZE) {
                            val p = Position(r, pos.col)
                            if (board[p.row][p.col].isPlayable && finalAffected.add(p)) queue.add(p)
                        }
                    }

                    SpecialGemType.BOMB -> {
                        effects.add(VisualEffectEvent.GemBurst(nextGemId(), pos, gem.type, isExplosion = true))
                        for (dr in -1..1) {
                            for (dc in -1..1) {
                                val p = Position(pos.row + dr, pos.col + dc)
                                if (p.inBounds() && board[p.row][p.col].isPlayable && finalAffected.add(p)) {
                                    queue.add(p)
                                }
                            }
                        }
                    }

                    SpecialGemType.COLOR_BLAST, SpecialGemType.RAINBOW -> {
                        val targetColor = if (gem.type == GemType.DIAMOND) {
                            dominantColorOnBoard(board)
                        } else {
                            gem.type
                        }
                        val zapped = mutableListOf<Position>()
                        for (r in 0 until BOARD_SIZE) {
                            for (c in 0 until BOARD_SIZE) {
                                val targetCell = board[r][c]
                                if (targetCell.canMatchColor && targetCell.gem?.type == targetColor) {
                                    val p = Position(r, c)
                                    zapped.add(p)
                                    if (finalAffected.add(p)) queue.add(p)
                                }
                            }
                        }
                        effects.add(VisualEffectEvent.ColorZap(nextGemId(), pos, zapped, targetColor))
                    }

                    SpecialGemType.NONE -> Unit
                }
            }
        }

        val collectedGems = mutableMapOf<GemType, Int>()
        var iceCleared = 0
        var woodCleared = 0
        var stoneCleared = 0
        var frozenCleared = 0
        var lockedCleared = 0
        var poppedCount = 0

        // Damage adjacent wooden/stone blockers next to matched gems
        val adjacentBlockers = mutableSetOf<Position>()
        val dirs = listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1)
        for (m in adjacentMatchCells) {
            for ((dr, dc) in dirs) {
                val adj = Position(m.row + dr, m.col + dc)
                if (adj.inBounds() && board[adj.row][adj.col].isSolidBlocker) {
                    adjacentBlockers.add(adj)
                }
            }
        }

        val allToProcess = finalAffected + adjacentBlockers

        for (pos in allToProcess) {
            val cell = board[pos.row][pos.col]
            if (!cell.isPlayable) continue

            // Thaw frozen floor layers when cell is in match/blast
            var newFrozen = cell.frozenLayers
            if (pos in finalAffected && newFrozen > 0) {
                newFrozen--
                if (newFrozen == 0) frozenCleared++
            }

            // Handle solid blockers (Wood/Stone)
            if (cell.isSolidBlocker) {
                val newLayers = cell.obstacleLayers - 1
                if (newLayers <= 0) {
                    if (cell.obstacle == ObstacleType.WOOD_CRATE) woodCleared++
                    if (cell.obstacle == ObstacleType.STONE_BLOCKER) stoneCleared++
                    board[pos.row][pos.col] = cell.copy(
                        obstacle = ObstacleType.NONE,
                        obstacleLayers = 0,
                        frozenLayers = newFrozen
                    )
                    effects.add(VisualEffectEvent.GemBurst(nextGemId(), pos, GemType.TOPAZ))
                } else {
                    board[pos.row][pos.col] = cell.copy(
                        obstacleLayers = newLayers,
                        frozenLayers = newFrozen
                    )
                }
                continue
            }

            if (pos !in finalAffected) continue

            val gem = cell.gem
            // Collectibles are safe from blasts/matches; they drop down to exit
            if (gem != null && gem.isCollectible) {
                board[pos.row][pos.col] = cell.copy(frozenLayers = newFrozen)
                continue
            }

            // Locked cell: unlock first (and keep gem or pop if special)
            if (cell.obstacle == ObstacleType.LOCKED) {
                val newLayers = cell.obstacleLayers - 1
                if (newLayers <= 0) lockedCleared++
                board[pos.row][pos.col] = cell.copy(
                    obstacle = if (newLayers <= 0) ObstacleType.NONE else ObstacleType.LOCKED,
                    obstacleLayers = newLayers.coerceAtLeast(0),
                    frozenLayers = newFrozen
                )
                effects.add(VisualEffectEvent.GemBurst(nextGemId(), pos, gem?.type ?: GemType.SAPPHIRE))
                continue
            }

            // Ice-covered gem: damage ice layer; if ice was present, gem underneath may remain if multi-layer, or clear on final layer
            var newObstacle = cell.obstacle
            var newObsLayers = cell.obstacleLayers
            if (cell.obstacle == ObstacleType.ICE) {
                newObsLayers--
                if (newObsLayers <= 0) {
                    newObstacle = ObstacleType.NONE
                    newObsLayers = 0
                    iceCleared++
                } else {
                    // Multi-layer ice absorbs the hit on this pass
                    board[pos.row][pos.col] = cell.copy(
                        obstacle = newObstacle,
                        obstacleLayers = newObsLayers,
                        frozenLayers = newFrozen
                    )
                    effects.add(VisualEffectEvent.GemBurst(nextGemId(), pos, GemType.SAPPHIRE))
                    continue
                }
            }

            // Pop gem if not an anchor for a newly created special
            if (gem != null) {
                collectedGems[gem.type] = (collectedGems[gem.type] ?: 0) + 1
                poppedCount++
                effects.add(VisualEffectEvent.GemBurst(nextGemId(), pos, gem.type))
            }

            board[pos.row][pos.col] = cell.copy(
                gem = null,
                obstacle = newObstacle,
                obstacleLayers = newObsLayers,
                frozenLayers = newFrozen
            )
        }

        // Place newly formed special gems at their anchor positions
        for ((anchor, special) in newlySpawnedSpecials) {
            val anchorCell = board[anchor.row][anchor.col]
            if (anchorCell.canContainGem) {
                val color = spawnColorMap[anchor] ?: GemType.RUBY
                board[anchor.row][anchor.col] = anchorCell.copy(
                    gem = Gem(id = nextGemId(), type = color, special = special)
                )
            }
        }

        val cascadeBonus = cascadeDepth * 40
        val comboMultiplier = comboCount.coerceAtLeast(1)
        val rawScore = (poppedCount * 30 + baseExtraScore + specialsCount * 100 +
            (iceCleared + woodCleared + stoneCleared + frozenCleared + lockedCleared) * 60 + cascadeBonus) *
            comboMultiplier

        val popupAnchor = finalAffected.firstOrNull() ?: Position(BOARD_SIZE / 2, BOARD_SIZE / 2)
        if (rawScore > 0) {
            effects.add(VisualEffectEvent.ScorePopup(nextGemId(), popupAnchor, rawScore, comboMultiplier))
        }

        return ResolutionStepResult(
            board = board,
            clearedPositions = finalAffected,
            newlySpawnedSpecials = newlySpawnedSpecials,
            scoreGained = rawScore,
            comboCount = comboCount,
            cascadeDepth = cascadeDepth,
            gemsCollected = collectedGems,
            iceCleared = iceCleared,
            woodCleared = woodCleared,
            stoneCleared = stoneCleared,
            frozenCleared = frozenCleared,
            lockedCleared = lockedCleared,
            diamondsCollected = 0,
            effects = effects,
            specialsTriggered = specialsCount
        )
    }

    /**
     * Applies gravity within vertical playable column segments (separated by solid blockers or restricted cells),
     * collects any collectibles reaching the bottom-most playable cell of their column,
     * and spawns fresh gems into empty slots.
     */
    fun applyGravityAndRefill(
        board: Array<Array<BoardCell>>,
        availableColors: List<GemType> = GemType.standardColors
    ): Pair<Array<Array<BoardCell>>, Int> {
        val next = copyBoard(board)
        var diamondsCollected = 0

        for (c in 0 until BOARD_SIZE) {
            // Bottom-most playable cell in this column that can hold a gem acts as collectible exit
            val bottomExitRow = (BOARD_SIZE - 1 downTo 0).firstOrNull { r ->
                next[r][c].canContainGem
            }

            // Process contiguous vertical segments separated by non-containable cells (RESTRICTED / WOOD / STONE)
            var segBottom = BOARD_SIZE - 1
            while (segBottom >= 0) {
                if (!next[segBottom][c].canContainGem) {
                    segBottom--
                    continue
                }
                var segTop = segBottom
                while (segTop - 1 >= 0 && next[segTop - 1][c].canContainGem) {
                    segTop--
                }

                // Compact gems downward inside [segTop..segBottom]
                val fallingGems = mutableListOf<Gem>()
                for (r in segBottom downTo segTop) {
                    val cell = next[r][c]
                    // Locked cells cannot fall or have gems slide through them—only non-locked move
                    if (cell.obstacle == ObstacleType.LOCKED) {
                        continue
                    }
                    if (cell.gem != null) {
                        fallingGems.add(cell.gem)
                        next[r][c] = cell.copy(gem = null)
                    }
                }

                var gemIdx = 0
                for (r in segBottom downTo segTop) {
                    if (next[r][c].obstacle == ObstacleType.LOCKED) continue
                    val placedGem = if (gemIdx < fallingGems.size) {
                        fallingGems[gemIdx++]
                    } else {
                        Gem(
                            id = nextGemId(),
                            type = availableColors[random.nextInt(availableColors.size)],
                            special = SpecialGemType.NONE
                        )
                    }
                    next[r][c] = next[r][c].copy(gem = placedGem)
                }

                segBottom = segTop - 1
            }

            // Collect any collectible resting at the bottom-most gem-capable cell of this column
            if (bottomExitRow != null) {
                val exitCell = next[bottomExitRow][c]
                if (exitCell.gem?.isCollectible == true) {
                    diamondsCollected++
                    next[bottomExitRow][c] = exitCell.copy(
                        gem = Gem(
                            id = nextGemId(),
                            type = availableColors[random.nextInt(availableColors.size)]
                        )
                    )
                    // Run one compact pass in case more gems are above
                    for (r in bottomExitRow downTo 1) {
                        if (next[r][c].canContainGem && next[r][c].obstacle != ObstacleType.LOCKED &&
                            next[r - 1][c].canContainGem && next[r - 1][c].obstacle != ObstacleType.LOCKED &&
                            next[r - 1][c].gem?.isCollectible == true
                        ) {
                            val topGem = next[r - 1][c].gem
                            val curGem = next[r][c].gem
                            next[r][c] = next[r][c].copy(gem = topGem)
                            next[r - 1][c] = next[r - 1][c].copy(gem = curGem)
                        }
                    }
                }
            }
        }

        return next to diamondsCollected
    }

    /**
     * Applies any of the 7 Boosters safely onto the board.
     */
    fun applyBooster(
        board: Array<Array<BoardCell>>,
        booster: BoosterType,
        target: Position? = null,
        availableColors: List<GemType> = GemType.standardColors
    ): ResolutionStepResult? {
        val working = copyBoard(board)
        return when (booster) {
            BoosterType.HAMMER -> {
                val pos = target ?: return null
                if (!pos.inBounds() || !working[pos.row][pos.col].isPlayable) return null
                val cell = working[pos.row][pos.col]
                if (cell.gem == null && cell.obstacle == ObstacleType.NONE && cell.frozenLayers == 0) return null
                applyAreaClearAndObstacles(
                    board = working,
                    initialCleared = setOf(pos),
                    adjacentMatchCells = emptySet(),
                    newlySpawnedSpecials = emptyList(),
                    baseExtraScore = 150,
                    comboCount = 1,
                    cascadeDepth = 0,
                    seedEffects = listOf(VisualEffectEvent.GemBurst(nextGemId(), pos, cell.gem?.type ?: GemType.TOPAZ, isExplosion = true)),
                    initialSpecialsTriggered = 0
                )
            }

            BoosterType.ROW_CLEAR -> {
                val pos = target ?: return null
                if (!pos.inBounds()) return null
                val rowCells = (0 until BOARD_SIZE).map { Position(pos.row, it) }.toSet()
                applyAreaClearAndObstacles(
                    board = working,
                    initialCleared = rowCells,
                    adjacentMatchCells = emptySet(),
                    newlySpawnedSpecials = emptyList(),
                    baseExtraScore = 250,
                    comboCount = 1,
                    cascadeDepth = 0,
                    seedEffects = listOf(VisualEffectEvent.LaserBeam(nextGemId(), pos, horizontal = true, vertical = false, gemType = GemType.SAPPHIRE)),
                    initialSpecialsTriggered = 1
                )
            }

            BoosterType.COLUMN_CLEAR -> {
                val pos = target ?: return null
                if (!pos.inBounds()) return null
                val colCells = (0 until BOARD_SIZE).map { Position(it, pos.col) }.toSet()
                applyAreaClearAndObstacles(
                    board = working,
                    initialCleared = colCells,
                    adjacentMatchCells = emptySet(),
                    newlySpawnedSpecials = emptyList(),
                    baseExtraScore = 250,
                    comboCount = 1,
                    cascadeDepth = 0,
                    seedEffects = listOf(VisualEffectEvent.LaserBeam(nextGemId(), pos, horizontal = false, vertical = true, gemType = GemType.EMERALD)),
                    initialSpecialsTriggered = 1
                )
            }

            BoosterType.COLOR_CLEAR -> {
                val pos = target ?: return null
                if (!pos.inBounds()) return null
                val targetColor = working[pos.row][pos.col].gem?.type ?: return null
                if (targetColor == GemType.DIAMOND) return null
                resolveUniversalColorClear(working, pos, targetColor, comboCount = 1, cascadeDepth = 0)
            }

            BoosterType.SHUFFLE -> {
                val shuffled = shuffleBoard(working, availableColors)
                ResolutionStepResult(
                    board = shuffled,
                    clearedPositions = emptySet(),
                    newlySpawnedSpecials = emptyList(),
                    scoreGained = 0,
                    comboCount = 0,
                    cascadeDepth = 0,
                    gemsCollected = emptyMap(),
                    iceCleared = 0,
                    woodCleared = 0,
                    stoneCleared = 0,
                    frozenCleared = 0,
                    lockedCleared = 0,
                    diamondsCollected = 0,
                    effects = emptyList(),
                    specialsTriggered = 0
                )
            }

            BoosterType.EXTRA_MOVES, BoosterType.FREE_SWAP -> {
                // Handled directly at GameViewModel level (+5 moves or free swap flag)
                ResolutionStepResult(
                    board = working,
                    clearedPositions = emptySet(),
                    newlySpawnedSpecials = emptyList(),
                    scoreGained = 0,
                    comboCount = 0,
                    cascadeDepth = 0,
                    gemsCollected = emptyMap(),
                    iceCleared = 0,
                    woodCleared = 0,
                    stoneCleared = 0,
                    frozenCleared = 0,
                    lockedCleared = 0,
                    diamondsCollected = 0,
                    effects = emptyList(),
                    specialsTriggered = 0
                )
            }
        }
    }

    private fun addAreaTargets(center: Position, radius: Int, targets: MutableSet<Position>) {
        for (dr in -radius..radius) {
            for (dc in -radius..radius) {
                val p = Position(center.row + dr, center.col + dc)
                if (p.inBounds()) targets.add(p)
            }
        }
    }

    private fun dominantColorOnBoard(board: Array<Array<BoardCell>>): GemType {
        val counts = mutableMapOf<GemType, Int>()
        for (r in 0 until BOARD_SIZE) {
            for (c in 0 until BOARD_SIZE) {
                val g = board[r][c].gem
                if (g != null && g.type in GemType.standardColors) {
                    counts[g.type] = (counts[g.type] ?: 0) + 1
                }
            }
        }
        return counts.maxByOrNull { it.value }?.key ?: GemType.RUBY
    }

    fun calculateStars(score: Int, level: LevelConfig): Int {
        val (s1, s2, s3) = level.starThresholds
        return when {
            score >= s3 -> 3
            score >= s2 -> 2
            score >= s1 -> 1
            else -> 1 // Completed all level objectives earns at least 1 star
        }
    }

    fun calculateRemainingMovesBonus(remainingMoves: Int): Int =
        (remainingMoves.coerceAtLeast(0)) * 120
}

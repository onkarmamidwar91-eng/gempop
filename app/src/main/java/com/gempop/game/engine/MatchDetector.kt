package com.gempop.game.engine

/**
 * Pure match-detection engine for an 8x8 Gem Pop board.
 * Detects horizontal/vertical runs >= 3, merges intersecting runs into connected components,
 * and classifies each group as THREE, FOUR_LINE, FIVE_LINE, T_SHAPE, or L_SHAPE.
 */
object MatchDetector {

    private data class Run(
        val positions: List<Position>,
        val gemType: GemType,
        val isHorizontal: Boolean
    )

    fun findMatches(
        board: Array<Array<BoardCell>>,
        lastMovedPositions: Set<Position> = emptySet()
    ): List<MatchGroup> {
        val rows = board.size
        val cols = if (rows > 0) board[0].size else 0
        val horizontalRuns = mutableListOf<Run>()
        val verticalRuns = mutableListOf<Run>()

        // Scan horizontal runs
        for (r in 0 until rows) {
            var c = 0
            while (c < cols) {
                val startCell = board[r][c]
                if (!startCell.canMatchColor) {
                    c++
                    continue
                }
                val color = startCell.gem!!.type
                val run = mutableListOf(Position(r, c))
                var nc = c + 1
                while (nc < cols && board[r][nc].canMatchColor && board[r][nc].gem!!.type == color) {
                    run.add(Position(r, nc))
                    nc++
                }
                if (run.size >= 3) {
                    horizontalRuns.add(Run(run, color, isHorizontal = true))
                }
                c = nc
            }
        }

        // Scan vertical runs
        for (c in 0 until cols) {
            var r = 0
            while (r < rows) {
                val startCell = board[r][c]
                if (!startCell.canMatchColor) {
                    r++
                    continue
                }
                val color = startCell.gem!!.type
                val run = mutableListOf(Position(r, c))
                var nr = r + 1
                while (nr < rows && board[nr][c].canMatchColor && board[nr][c].gem!!.type == color) {
                    run.add(Position(nr, c))
                    nr++
                }
                if (run.size >= 3) {
                    verticalRuns.add(Run(run, color, isHorizontal = false))
                }
                r = nr
            }
        }

        val allRuns = horizontalRuns + verticalRuns
        if (allRuns.isEmpty()) return emptyList()

        // Merge intersecting same-color runs into connected components
        val visited = BooleanArray(allRuns.size)
        val groups = mutableListOf<MatchGroup>()

        for (i in allRuns.indices) {
            if (visited[i]) continue
            val queue = ArrayDeque<Int>()
            val componentRuns = mutableListOf<Run>()
            queue.add(i)
            visited[i] = true

            while (queue.isNotEmpty()) {
                val idx = queue.removeFirst()
                val current = allRuns[idx]
                componentRuns.add(current)
                val currentSet = current.positions.toSet()

                for (j in allRuns.indices) {
                    if (!visited[j] && allRuns[j].gemType == current.gemType) {
                        if (allRuns[j].positions.any { it in currentSet }) {
                            visited[j] = true
                            queue.add(j)
                        }
                    }
                }
            }

            groups.add(classifyComponent(componentRuns, lastMovedPositions))
        }

        return groups
    }

    private fun classifyComponent(
        runs: List<Run>,
        lastMovedPositions: Set<Position>
    ): MatchGroup {
        val allPositions = runs.flatMap { it.positions }.toSet()
        val gemType = runs.first().gemType
        val hRuns = runs.filter { it.isHorizontal }
        val vRuns = runs.filter { !it.isHorizontal }
        val maxH = hRuns.maxOfOrNull { it.positions.size } ?: 0
        val maxV = vRuns.maxOfOrNull { it.positions.size } ?: 0
        val maxLine = maxOf(maxH, maxV)

        val anchor = chooseAnchor(allPositions, hRuns, vRuns, lastMovedPositions)

        // 5 or more in a single straight line -> Color Blast (or Rainbow if 6+ straight)
        if (maxLine >= 5) {
            val special = if (maxLine >= 6) SpecialGemType.RAINBOW else SpecialGemType.COLOR_BLAST
            return MatchGroup(
                positions = allPositions,
                gemType = gemType,
                shape = MatchShape.FIVE_LINE,
                spawnSpecial = special,
                spawnAnchor = anchor
            )
        }

        // Intersection of horizontal and vertical runs -> T or L shape -> Bomb Gem
        if (hRuns.isNotEmpty() && vRuns.isNotEmpty()) {
            val shape = classifyIntersectionShape(hRuns, vRuns)
            return MatchGroup(
                positions = allPositions,
                gemType = gemType,
                shape = shape,
                spawnSpecial = SpecialGemType.BOMB,
                spawnAnchor = anchor
            )
        }

        // Single line of 4 -> Striped Gem (perpendicular to line direction)
        if (maxLine == 4) {
            val special = if (maxH == 4) {
                SpecialGemType.STRIPED_VERTICAL
            } else {
                SpecialGemType.STRIPED_HORIZONTAL
            }
            return MatchGroup(
                positions = allPositions,
                gemType = gemType,
                shape = MatchShape.FOUR_LINE,
                spawnSpecial = special,
                spawnAnchor = anchor
            )
        }

        // Standard Match 3
        return MatchGroup(
            positions = allPositions,
            gemType = gemType,
            shape = MatchShape.THREE,
            spawnSpecial = SpecialGemType.NONE,
            spawnAnchor = anchor
        )
    }

    private fun classifyIntersectionShape(hRuns: List<Run>, vRuns: List<Run>): MatchShape {
        for (h in hRuns) {
            for (v in vRuns) {
                val hSet = h.positions.toSet()
                val inter = v.positions.firstOrNull { it in hSet } ?: continue
                val hIsEndpoint = inter == h.positions.first() || inter == h.positions.last()
                val vIsEndpoint = inter == v.positions.first() || inter == v.positions.last()
                return if (hIsEndpoint && vIsEndpoint) MatchShape.L_SHAPE else MatchShape.T_SHAPE
            }
        }
        return MatchShape.T_SHAPE
    }

    private fun chooseAnchor(
        allPositions: Set<Position>,
        hRuns: List<Run>,
        vRuns: List<Run>,
        lastMovedPositions: Set<Position>
    ): Position {
        // Prefer the cell the player directly moved into
        val movedHit = allPositions.firstOrNull { it in lastMovedPositions }
        if (movedHit != null) return movedHit

        // Next prefer intersection point if T/L
        if (hRuns.isNotEmpty() && vRuns.isNotEmpty()) {
            val hSet = hRuns.flatMap { it.positions }.toSet()
            val intersection = vRuns.flatMap { it.positions }.firstOrNull { it in hSet }
            if (intersection != null) return intersection
        }

        // Fallback to middle position sorted deterministically
        val sorted = allPositions.sortedWith(compareBy({ it.row }, { it.col }))
        return sorted[sorted.size / 2]
    }
}

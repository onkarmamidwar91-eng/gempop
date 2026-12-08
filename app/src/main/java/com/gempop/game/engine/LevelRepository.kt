package com.gempop.game.engine

/**
 * Provides 50 distinct handcrafted levels across 6 progression chapters
 * plus a deterministic Daily Puzzle generator.
 * Uses collision-free setup placement so every level objective is guaranteed achievable.
 */
object LevelRepository {

    private val layouts = BoardLayouts()

    val levels: List<LevelConfig> by lazy { buildAll50Levels() }

    fun getLevel(levelNumber: Int): LevelConfig =
        levels.firstOrNull { it.levelNumber == levelNumber } ?: levels.first()

    fun getDailyPuzzle(dateSeed: Long): LevelConfig {
        val patternIndex = (dateSeed % 6).toInt().let { if (it < 0) -it else it }
        val baseRestricted = when (patternIndex) {
            0 -> layouts.diamondCutout()
            1 -> layouts.crossLayout()
            2 -> layouts.twinChambers()
            3 -> layouts.frameCutout()
            4 -> layouts.hourglassCutout()
            else -> layouts.archwayCutout()
        }
        val extra = when (patternIndex) {
            0 -> placeIce(baseRestricted, count = 10, layers = 1)
            1 -> placeWood(baseRestricted, count = 6, layers = 1)
            2 -> placeLocked(baseRestricted, count = 6)
            3 -> placeCollectibles(baseRestricted, count = 2)
            4 -> placeFrozen(baseRestricted, count = 10, layers = 1)
            else -> placeStone(baseRestricted, count = 4, layers = 2)
        }
        val setups = baseRestricted + extra

        val iceCount = setups.count { it.obstacle == ObstacleType.ICE }
        val woodCount = setups.count { it.obstacle == ObstacleType.WOOD_CRATE }
        val lockedCount = setups.count { it.obstacle == ObstacleType.LOCKED }
        val frozenCount = setups.count { it.frozenLayers > 0 || it.obstacle == ObstacleType.FROZEN_CELL }
        val diamondCount = setups.count { it.hasCollectible }
        val stoneCount = setups.count { it.obstacle == ObstacleType.STONE_BLOCKER }

        val objectives = buildList {
            add(LevelObjective(ObjectiveType.REACH_SCORE, 4500))
            if (iceCount > 0) add(LevelObjective(ObjectiveType.CLEAR_ICE, iceCount))
            if (woodCount > 0) add(LevelObjective(ObjectiveType.CLEAR_WOOD, woodCount))
            if (lockedCount > 0) add(LevelObjective(ObjectiveType.CLEAR_LOCKED, lockedCount))
            if (frozenCount > 0) add(LevelObjective(ObjectiveType.CLEAR_FROZEN, frozenCount))
            if (diamondCount > 0) add(LevelObjective(ObjectiveType.COLLECT_DIAMONDS, diamondCount))
            if (stoneCount > 0) add(LevelObjective(ObjectiveType.CLEAR_STONE, stoneCount))
            if (size == 1) add(LevelObjective(ObjectiveType.COLLECT_GEMS, 24, GemType.SAPPHIRE))
        }

        return LevelConfig(
            levelNumber = 0,
            title = "Daily Gem Puzzle",
            subtitle = "Special Daily Board Challenge",
            moveLimit = 22,
            objectives = objectives,
            targetScore = 4500,
            starThresholds = Triple(4500, 7000, 10000),
            difficulty = DifficultyTier.MEDIUM,
            coinReward = 150,
            xpReward = 200,
            cellSetups = setups,
            tutorialHint = "Complete today's unique layout to earn bonus coins!"
        )
    }

    private fun composeSetups(
        restricted: List<CellSetup> = emptyList(),
        collectibles: Int = 0,
        stoneCount: Int = 0,
        stoneLayers: Int = 2,
        woodCount: Int = 0,
        woodLayers: Int = 1,
        iceCount: Int = 0,
        iceLayers: Int = 1,
        lockedCount: Int = 0,
        frozenCount: Int = 0,
        frozenLayers: Int = 1,
        specials: List<Pair<Position, SpecialGemType>> = emptyList()
    ): List<CellSetup> {
        val result = mutableListOf<CellSetup>()
        result.addAll(restricted)

        val occupied = restricted.map { it.position }.toMutableSet()

        if (collectibles > 0) {
            val cols = listOf(1, 6, 2, 5, 3, 4).filter { c -> Position(0, c) !in occupied }
            cols.take(collectibles).forEach { c ->
                val p = Position(0, c)
                occupied.add(p)
                result.add(CellSetup(p, hasCollectible = true))
            }
        }

        specials.forEach { (pos, spec) ->
            if (pos !in occupied) {
                occupied.add(pos)
                result.add(CellSetup(pos, presetSpecial = spec))
            }
        }

        fun addObstacles(
            count: Int,
            candidates: List<Position>,
            builder: (Position) -> CellSetup
        ) {
            var placed = 0
            for (p in candidates) {
                if (placed >= count) break
                if (p !in occupied) {
                    occupied.add(p)
                    result.add(builder(p))
                    placed++
                }
            }
            if (placed < count) {
                for (r in 1 until BOARD_SIZE - 1) {
                    for (c in 0 until BOARD_SIZE) {
                        if (placed >= count) break
                        val p = Position(r, c)
                        if (p !in occupied) {
                            occupied.add(p)
                            result.add(builder(p))
                            placed++
                        }
                    }
                }
            }
        }

        if (stoneCount > 0) {
            addObstacles(stoneCount, layouts.stoneCandidates) {
                CellSetup(it, obstacle = ObstacleType.STONE_BLOCKER, layers = stoneLayers)
            }
        }
        if (woodCount > 0) {
            addObstacles(woodCount, layouts.woodCandidates) {
                CellSetup(it, obstacle = ObstacleType.WOOD_CRATE, layers = woodLayers)
            }
        }
        if (iceCount > 0) {
            addObstacles(iceCount, layouts.iceCandidates) {
                CellSetup(it, obstacle = ObstacleType.ICE, layers = iceLayers)
            }
        }
        if (lockedCount > 0) {
            addObstacles(lockedCount, layouts.lockedCandidates) {
                CellSetup(it, obstacle = ObstacleType.LOCKED, layers = 1)
            }
        }
        if (frozenCount > 0) {
            // Frozen floor can coexist with normal gems; place on unoccupied cells first
            addObstacles(frozenCount, layouts.frozenCandidates) {
                CellSetup(it, frozenLayers = frozenLayers)
            }
        }

        return result
    }

    private fun placeIce(base: List<CellSetup>, count: Int, layers: Int) =
        composeSetups(restricted = base, iceCount = count, iceLayers = layers).drop(base.size)

    private fun placeWood(base: List<CellSetup>, count: Int, layers: Int) =
        composeSetups(restricted = base, woodCount = count, woodLayers = layers).drop(base.size)

    private fun placeLocked(base: List<CellSetup>, count: Int) =
        composeSetups(restricted = base, lockedCount = count).drop(base.size)

    private fun placeCollectibles(base: List<CellSetup>, count: Int) =
        composeSetups(restricted = base, collectibles = count).drop(base.size)

    private fun placeFrozen(base: List<CellSetup>, count: Int, layers: Int) =
        composeSetups(restricted = base, frozenCount = count, frozenLayers = layers).drop(base.size)

    private fun placeStone(base: List<CellSetup>, count: Int, layers: Int) =
        composeSetups(restricted = base, stoneCount = count, stoneLayers = layers).drop(base.size)

    private fun buildAll50Levels(): List<LevelConfig> {
        val list = mutableListOf<LevelConfig>()

        // CHAPTER 1 (Levels 1–5): Basic Matching & Score Targets
        list += LevelConfig(
            levelNumber = 1,
            title = "Crystal Dawn",
            subtitle = "Swap adjacent gems to match 3",
            moveLimit = 18,
            objectives = listOf(LevelObjective(ObjectiveType.REACH_SCORE, 900)),
            targetScore = 900,
            starThresholds = Triple(900, 1600, 2400),
            difficulty = DifficultyTier.EASY,
            coinReward = 50,
            xpReward = 60,
            availableColors = listOf(GemType.RUBY, GemType.SAPPHIRE, GemType.EMERALD, GemType.TOPAZ),
            tutorialHint = "Tap or drag two adjacent gems to align 3 of the same color & shape."
        )
        list += LevelConfig(
            levelNumber = 2,
            title = "Prism Meadow",
            subtitle = "Build combos for bonus points",
            moveLimit = 18,
            objectives = listOf(
                LevelObjective(ObjectiveType.REACH_SCORE, 1400),
                LevelObjective(ObjectiveType.COLLECT_GEMS, 12, GemType.RUBY)
            ),
            targetScore = 1400,
            starThresholds = Triple(1400, 2200, 3200),
            difficulty = DifficultyTier.EASY,
            coinReward = 55,
            xpReward = 70,
            availableColors = listOf(GemType.RUBY, GemType.SAPPHIRE, GemType.EMERALD, GemType.TOPAZ),
            cellSetups = layouts.cornerCutouts(),
            tutorialHint = "Collect 12 Ruby gems and reach 1,400 points. Cascades multiply your score!"
        )
        list += LevelConfig(
            levelNumber = 3,
            title = "Amethyst Gate",
            subtitle = "Five jewel colors enter the board",
            moveLimit = 20,
            objectives = listOf(
                LevelObjective(ObjectiveType.REACH_SCORE, 1800),
                LevelObjective(ObjectiveType.COLLECT_GEMS, 15, GemType.AMETHYST)
            ),
            targetScore = 1800,
            starThresholds = Triple(1800, 2800, 3900),
            difficulty = DifficultyTier.EASY,
            coinReward = 60,
            xpReward = 80,
            cellSetups = layouts.sideNotches(),
            tutorialHint = "Watch for cascades from the top! Look near the bottom for bigger chain reactions."
        )
        list += LevelConfig(
            levelNumber = 4,
            title = "Emerald Atrium",
            subtitle = "Match inside the diamond arena",
            moveLimit = 20,
            objectives = listOf(
                LevelObjective(ObjectiveType.REACH_SCORE, 2200),
                LevelObjective(ObjectiveType.COLLECT_GEMS, 18, GemType.EMERALD)
            ),
            targetScore = 2200,
            starThresholds = Triple(2200, 3400, 4600),
            difficulty = DifficultyTier.EASY,
            coinReward = 65,
            xpReward = 90,
            cellSetups = layouts.diamondCutout(),
            tutorialHint = "Void corners shape the board—plan matches through the center!"
        )
        list += LevelConfig(
            levelNumber = 5,
            title = "Sunlit Vault",
            subtitle = "Master the basics",
            moveLimit = 22,
            objectives = listOf(
                LevelObjective(ObjectiveType.REACH_SCORE, 2600),
                LevelObjective(ObjectiveType.COLLECT_GEMS, 16, GemType.TOPAZ),
                LevelObjective(ObjectiveType.COLLECT_GEMS, 16, GemType.SAPPHIRE)
            ),
            targetScore = 2600,
            starThresholds = Triple(2600, 3900, 5200),
            difficulty = DifficultyTier.EASY,
            coinReward = 75,
            xpReward = 100,
            cellSetups = layouts.centerWindow(),
            tutorialHint = "Try matching 4 gems in a row to forge your first Striped Gem!"
        )

        // CHAPTER 2 (Levels 6–10): 4-Gem Matches, Striped Gems & Collections
        list += LevelConfig(
            levelNumber = 6,
            title = "Laser Line",
            subtitle = "Forge Striped Gems with 4-in-a-row",
            moveLimit = 20,
            objectives = listOf(
                LevelObjective(ObjectiveType.REACH_SCORE, 3000),
                LevelObjective(ObjectiveType.COLLECT_GEMS, 24, GemType.SAPPHIRE)
            ),
            targetScore = 3000,
            starThresholds = Triple(3000, 4500, 6200),
            difficulty = DifficultyTier.EASY,
            coinReward = 80,
            xpReward = 110,
            cellSetups = composeSetups(
                specials = listOf(
                    Position(3, 3) to SpecialGemType.STRIPED_HORIZONTAL,
                    Position(4, 4) to SpecialGemType.STRIPED_VERTICAL
                )
            ),
            tutorialHint = "Match 4 gems to create a Striped Gem—triggering it blasts an entire row or column!"
        )
        list += LevelConfig(
            levelNumber = 7,
            title = "Twin Columns",
            subtitle = "Vertical strikes clear fast",
            moveLimit = 21,
            objectives = listOf(
                LevelObjective(ObjectiveType.COLLECT_GEMS, 26, GemType.RUBY),
                LevelObjective(ObjectiveType.COLLECT_GEMS, 26, GemType.EMERALD)
            ),
            targetScore = 3200,
            starThresholds = Triple(3200, 4800, 6600),
            difficulty = DifficultyTier.EASY,
            coinReward = 85,
            xpReward = 115,
            cellSetups = layouts.twinChambers()
        )
        list += LevelConfig(
            levelNumber = 8,
            title = "Prism Cross",
            subtitle = "Crossroads of power",
            moveLimit = 22,
            objectives = listOf(
                LevelObjective(ObjectiveType.REACH_SCORE, 3800),
                LevelObjective(ObjectiveType.COLLECT_GEMS, 28, GemType.TOPAZ)
            ),
            targetScore = 3800,
            starThresholds = Triple(3800, 5600, 7400),
            difficulty = DifficultyTier.MEDIUM,
            coinReward = 90,
            xpReward = 120,
            cellSetups = composeSetups(
                restricted = layouts.crossLayout(),
                specials = listOf(Position(3, 4) to SpecialGemType.STRIPED_HORIZONTAL)
            )
        )
        list += LevelConfig(
            levelNumber = 9,
            title = "Sapphire Cascade",
            subtitle = "Harvest deep blue crystals",
            moveLimit = 22,
            objectives = listOf(
                LevelObjective(ObjectiveType.COLLECT_GEMS, 34, GemType.SAPPHIRE),
                LevelObjective(ObjectiveType.REACH_SCORE, 4000)
            ),
            targetScore = 4000,
            starThresholds = Triple(4000, 6000, 8000),
            difficulty = DifficultyTier.MEDIUM,
            coinReward = 95,
            xpReward = 125,
            cellSetups = layouts.staircaseCutout()
        )
        list += LevelConfig(
            levelNumber = 10,
            title = "Starlight Burst",
            subtitle = "Combine two Striped Gems!",
            moveLimit = 20,
            objectives = listOf(
                LevelObjective(ObjectiveType.REACH_SCORE, 4800),
                LevelObjective(ObjectiveType.COLLECT_GEMS, 22, GemType.AMETHYST),
                LevelObjective(ObjectiveType.COLLECT_GEMS, 22, GemType.RUBY)
            ),
            targetScore = 4800,
            starThresholds = Triple(4800, 7000, 9500),
            difficulty = DifficultyTier.MEDIUM,
            coinReward = 110,
            xpReward = 140,
            cellSetups = composeSetups(
                restricted = layouts.archwayCutout(),
                specials = listOf(
                    Position(4, 3) to SpecialGemType.STRIPED_HORIZONTAL,
                    Position(4, 4) to SpecialGemType.STRIPED_VERTICAL
                )
            )
        )

        // CHAPTER 3 (Levels 11–20): Bombs, Ice Obstacles & Timed Levels
        list += LevelConfig(
            levelNumber = 11,
            title = "Glacier Edge",
            subtitle = "Shatter the frozen gem shells",
            moveLimit = 22,
            objectives = listOf(
                LevelObjective(ObjectiveType.CLEAR_ICE, 8),
                LevelObjective(ObjectiveType.REACH_SCORE, 3600)
            ),
            targetScore = 3600,
            starThresholds = Triple(3600, 5400, 7500),
            difficulty = DifficultyTier.MEDIUM,
            coinReward = 110,
            xpReward = 145,
            cellSetups = composeSetups(iceCount = 8, iceLayers = 1),
            tutorialHint = "Match iced gems with same colors or hit them with specials to crack the ice!"
        )
        list += LevelConfig(
            levelNumber = 12,
            title = "Bomb Forge",
            subtitle = "Make T or L matches for Bomb Gems",
            moveLimit = 21,
            objectives = listOf(
                LevelObjective(ObjectiveType.CLEAR_ICE, 10),
                LevelObjective(ObjectiveType.REACH_SCORE, 4500)
            ),
            targetScore = 4500,
            starThresholds = Triple(4500, 6800, 9200),
            difficulty = DifficultyTier.MEDIUM,
            coinReward = 115,
            xpReward = 150,
            cellSetups = composeSetups(
                iceCount = 10,
                iceLayers = 1,
                specials = listOf(Position(1, 2) to SpecialGemType.BOMB)
            ),
            tutorialHint = "Form T-shaped or L-shaped matches to create a 3x3 Bomb Gem!"
        )
        list += LevelConfig(
            levelNumber = 13,
            title = "Frost Frame",
            subtitle = "Melt frozen floor tiles",
            moveLimit = 22,
            objectives = listOf(
                LevelObjective(ObjectiveType.CLEAR_FROZEN, 10),
                LevelObjective(ObjectiveType.COLLECT_GEMS, 24, GemType.EMERALD)
            ),
            targetScore = 4400,
            starThresholds = Triple(4400, 6600, 8900),
            difficulty = DifficultyTier.MEDIUM,
            coinReward = 120,
            xpReward = 155,
            cellSetups = composeSetups(restricted = layouts.frameCutout(), frozenCount = 10, frozenLayers = 1)
        )
        list += LevelConfig(
            levelNumber = 14,
            title = "Crystal Detonation",
            subtitle = "Blast away the ice ring",
            moveLimit = 22,
            objectives = listOf(
                LevelObjective(ObjectiveType.CLEAR_ICE, 12),
                LevelObjective(ObjectiveType.REACH_SCORE, 5000)
            ),
            targetScore = 5000,
            starThresholds = Triple(5000, 7400, 10000),
            difficulty = DifficultyTier.MEDIUM,
            coinReward = 125,
            xpReward = 160,
            cellSetups = composeSetups(iceCount = 12, iceLayers = 1)
        )
        list += LevelConfig(
            levelNumber = 15,
            title = "Frostbite Blitz",
            subtitle = "Timed Challenge — Beat the Clock!",
            moveLimit = 40,
            timeLimitSeconds = 75,
            objectives = listOf(
                LevelObjective(ObjectiveType.REACH_SCORE, 5200),
                LevelObjective(ObjectiveType.CLEAR_ICE, 8)
            ),
            targetScore = 5200,
            starThresholds = Triple(5200, 7800, 10800),
            difficulty = DifficultyTier.MEDIUM,
            coinReward = 140,
            xpReward = 175,
            cellSetups = composeSetups(restricted = layouts.cornerCutouts(), iceCount = 8, iceLayers = 1)
        )
        list += LevelConfig(
            levelNumber = 16,
            title = "Hourglass Cavern",
            subtitle = "Tight choke point in the center",
            moveLimit = 22,
            objectives = listOf(
                LevelObjective(ObjectiveType.CLEAR_ICE, 10),
                LevelObjective(ObjectiveType.COLLECT_GEMS, 28, GemType.TOPAZ)
            ),
            targetScore = 4800,
            starThresholds = Triple(4800, 7200, 9600),
            difficulty = DifficultyTier.MEDIUM,
            coinReward = 130,
            xpReward = 165,
            cellSetups = composeSetups(restricted = layouts.hourglassCutout(), iceCount = 10, iceLayers = 1)
        )
        list += LevelConfig(
            levelNumber = 17,
            title = "Shatter Spire",
            subtitle = "Twin frost zones",
            moveLimit = 23,
            objectives = listOf(
                LevelObjective(ObjectiveType.CLEAR_FROZEN, 12),
                LevelObjective(ObjectiveType.REACH_SCORE, 5400)
            ),
            targetScore = 5400,
            starThresholds = Triple(5400, 8000, 11000),
            difficulty = DifficultyTier.MEDIUM,
            coinReward = 135,
            xpReward = 170,
            cellSetups = composeSetups(restricted = layouts.sideNotches(), frozenCount = 12, frozenLayers = 1)
        )
        list += LevelConfig(
            levelNumber = 18,
            title = "Powder Keg",
            subtitle = "Chain bombs for massive clears",
            moveLimit = 20,
            objectives = listOf(
                LevelObjective(ObjectiveType.CLEAR_ICE, 14),
                LevelObjective(ObjectiveType.REACH_SCORE, 5800)
            ),
            targetScore = 5800,
            starThresholds = Triple(5800, 8600, 11800),
            difficulty = DifficultyTier.HARD,
            coinReward = 140,
            xpReward = 180,
            cellSetups = composeSetups(
                iceCount = 14,
                iceLayers = 1,
                specials = listOf(
                    Position(1, 3) to SpecialGemType.BOMB,
                    Position(1, 4) to SpecialGemType.BOMB
                )
            )
        )
        list += LevelConfig(
            levelNumber = 19,
            title = "Arctic Prism",
            subtitle = "Freeze meets Color Blast",
            moveLimit = 22,
            objectives = listOf(
                LevelObjective(ObjectiveType.CLEAR_ICE, 12),
                LevelObjective(ObjectiveType.COLLECT_GEMS, 30, GemType.AMETHYST)
            ),
            targetScore = 6000,
            starThresholds = Triple(6000, 9000, 12400),
            difficulty = DifficultyTier.HARD,
            coinReward = 145,
            xpReward = 185,
            cellSetups = composeSetups(
                restricted = layouts.diamondCutout(),
                iceCount = 12,
                iceLayers = 1,
                specials = listOf(Position(1, 3) to SpecialGemType.COLOR_BLAST)
            )
        )
        list += LevelConfig(
            levelNumber = 20,
            title = "Chrono Avalanche",
            subtitle = "Timed Challenge — Clear fast!",
            moveLimit = 45,
            timeLimitSeconds = 80,
            objectives = listOf(
                LevelObjective(ObjectiveType.REACH_SCORE, 6800),
                LevelObjective(ObjectiveType.CLEAR_FROZEN, 10)
            ),
            targetScore = 6800,
            starThresholds = Triple(6800, 9800, 13200),
            difficulty = DifficultyTier.HARD,
            coinReward = 160,
            xpReward = 200,
            cellSetups = composeSetups(restricted = layouts.archwayCutout(), frozenCount = 10, frozenLayers = 1)
        )

        // CHAPTER 4 (Levels 21–30): Special Combos, Locked Gems & Wood Crates
        list += LevelConfig(
            levelNumber = 21,
            title = "Timber Yard",
            subtitle = "Match next to Wooden Crates to smash them",
            moveLimit = 22,
            objectives = listOf(
                LevelObjective(ObjectiveType.CLEAR_WOOD, 8),
                LevelObjective(ObjectiveType.REACH_SCORE, 4800)
            ),
            targetScore = 4800,
            starThresholds = Triple(4800, 7200, 9800),
            difficulty = DifficultyTier.MEDIUM,
            coinReward = 150,
            xpReward = 190,
            cellSetups = composeSetups(woodCount = 8, woodLayers = 1),
            tutorialHint = "Wooden Crates block gems—match adjacent to a crate or hit it with a special blast!"
        )
        list += LevelConfig(
            levelNumber = 22,
            title = "Chained Vault",
            subtitle = "Unlock chained gems by matching them",
            moveLimit = 22,
            objectives = listOf(
                LevelObjective(ObjectiveType.CLEAR_LOCKED, 8),
                LevelObjective(ObjectiveType.COLLECT_GEMS, 26, GemType.RUBY)
            ),
            targetScore = 5200,
            starThresholds = Triple(5200, 7800, 10400),
            difficulty = DifficultyTier.MEDIUM,
            coinReward = 155,
            xpReward = 195,
            cellSetups = composeSetups(lockedCount = 8),
            tutorialHint = "Locked gems can't move, but matching 2 neighbors of the same color frees them!"
        )
        list += LevelConfig(
            levelNumber = 23,
            title = "Crossed Timber",
            subtitle = "Navigate the wooden cross",
            moveLimit = 23,
            objectives = listOf(
                LevelObjective(ObjectiveType.CLEAR_WOOD, 10),
                LevelObjective(ObjectiveType.CLEAR_ICE, 6)
            ),
            targetScore = 5600,
            starThresholds = Triple(5600, 8400, 11400),
            difficulty = DifficultyTier.HARD,
            coinReward = 160,
            xpReward = 200,
            cellSetups = composeSetups(
                restricted = layouts.crossLayout(),
                woodCount = 10,
                woodLayers = 1,
                iceCount = 6,
                iceLayers = 1
            )
        )
        list += LevelConfig(
            levelNumber = 24,
            title = "Rainbow Fusion",
            subtitle = "Swap Rainbow + Striped for fireworks!",
            moveLimit = 20,
            objectives = listOf(
                LevelObjective(ObjectiveType.REACH_SCORE, 7200),
                LevelObjective(ObjectiveType.CLEAR_LOCKED, 8)
            ),
            targetScore = 7200,
            starThresholds = Triple(7200, 10500, 14000),
            difficulty = DifficultyTier.HARD,
            coinReward = 165,
            xpReward = 210,
            cellSetups = composeSetups(
                lockedCount = 8,
                specials = listOf(
                    Position(1, 3) to SpecialGemType.RAINBOW,
                    Position(1, 4) to SpecialGemType.STRIPED_HORIZONTAL
                )
            )
        )
        list += LevelConfig(
            levelNumber = 25,
            title = "Twin Bridges",
            subtitle = "Break crates linking both chambers",
            moveLimit = 24,
            objectives = listOf(
                LevelObjective(ObjectiveType.CLEAR_WOOD, 12),
                LevelObjective(ObjectiveType.COLLECT_GEMS, 30, GemType.SAPPHIRE)
            ),
            targetScore = 6200,
            starThresholds = Triple(6200, 9200, 12600),
            difficulty = DifficultyTier.HARD,
            coinReward = 170,
            xpReward = 215,
            cellSetups = composeSetups(restricted = layouts.twinChambers(), woodCount = 12, woodLayers = 1)
        )
        list += LevelConfig(
            levelNumber = 26,
            title = "Relic Drop",
            subtitle = "Guide Diamonds to the bottom row!",
            moveLimit = 24,
            objectives = listOf(
                LevelObjective(ObjectiveType.COLLECT_DIAMONDS, 2),
                LevelObjective(ObjectiveType.REACH_SCORE, 5500)
            ),
            targetScore = 5500,
            starThresholds = Triple(5500, 8200, 11000),
            difficulty = DifficultyTier.HARD,
            coinReward = 175,
            xpReward = 220,
            cellSetups = composeSetups(collectibles = 2, woodCount = 4, woodLayers = 1),
            tutorialHint = "Clear gems beneath white Diamond Relics so they drop to the bottom edge!"
        )
        list += LevelConfig(
            levelNumber = 27,
            title = "Locked Labyrinth",
            subtitle = "Chains inside the frame",
            moveLimit = 23,
            objectives = listOf(
                LevelObjective(ObjectiveType.CLEAR_LOCKED, 10),
                LevelObjective(ObjectiveType.CLEAR_FROZEN, 8)
            ),
            targetScore = 6400,
            starThresholds = Triple(6400, 9400, 12800),
            difficulty = DifficultyTier.HARD,
            coinReward = 180,
            xpReward = 225,
            cellSetups = composeSetups(
                restricted = layouts.frameCutout(),
                lockedCount = 10,
                frozenCount = 8,
                frozenLayers = 1
            )
        )
        list += LevelConfig(
            levelNumber = 28,
            title = "Mega Blast",
            subtitle = "Combine Bomb + Bomb!",
            moveLimit = 21,
            objectives = listOf(
                LevelObjective(ObjectiveType.CLEAR_WOOD, 12),
                LevelObjective(ObjectiveType.REACH_SCORE, 7800)
            ),
            targetScore = 7800,
            starThresholds = Triple(7800, 11400, 15200),
            difficulty = DifficultyTier.HARD,
            coinReward = 185,
            xpReward = 230,
            cellSetups = composeSetups(
                woodCount = 12,
                woodLayers = 1,
                specials = listOf(
                    Position(0, 3) to SpecialGemType.BOMB,
                    Position(0, 4) to SpecialGemType.BOMB
                )
            )
        )
        list += LevelConfig(
            levelNumber = 29,
            title = "Stairway of Locks",
            subtitle = "Ascend the terraced grid",
            moveLimit = 24,
            objectives = listOf(
                LevelObjective(ObjectiveType.CLEAR_LOCKED, 10),
                LevelObjective(ObjectiveType.COLLECT_GEMS, 32, GemType.EMERALD)
            ),
            targetScore = 6800,
            starThresholds = Triple(6800, 9900, 13400),
            difficulty = DifficultyTier.HARD,
            coinReward = 190,
            xpReward = 240,
            cellSetups = composeSetups(restricted = layouts.staircaseCutout(), lockedCount = 10)
        )
        list += LevelConfig(
            levelNumber = 30,
            title = "Prism Finale",
            subtitle = "Timed Special Showcase",
            moveLimit = 45,
            timeLimitSeconds = 85,
            objectives = listOf(
                LevelObjective(ObjectiveType.REACH_SCORE, 9000),
                LevelObjective(ObjectiveType.CLEAR_WOOD, 8),
                LevelObjective(ObjectiveType.COLLECT_DIAMONDS, 2)
            ),
            targetScore = 9000,
            starThresholds = Triple(9000, 12800, 17000),
            difficulty = DifficultyTier.HARD,
            coinReward = 220,
            xpReward = 260,
            cellSetups = composeSetups(
                collectibles = 2,
                woodCount = 8,
                woodLayers = 1,
                specials = listOf(Position(1, 3) to SpecialGemType.COLOR_BLAST)
            )
        )

        // CHAPTER 5 (Levels 31–40): Multi-Layer Obstacles & Stone Blockers
        list += LevelConfig(
            levelNumber = 31,
            title = "Granite Bastion",
            subtitle = "Stone Blockers take 2 hits to shatter",
            moveLimit = 24,
            objectives = listOf(
                LevelObjective(ObjectiveType.CLEAR_STONE, 6),
                LevelObjective(ObjectiveType.REACH_SCORE, 6200)
            ),
            targetScore = 6200,
            starThresholds = Triple(6200, 9200, 12500),
            difficulty = DifficultyTier.HARD,
            coinReward = 200,
            xpReward = 250,
            cellSetups = composeSetups(stoneCount = 6, stoneLayers = 2),
            tutorialHint = "Stone Blockers require multiple adjacent matches or special blasts to break!"
        )
        list += LevelConfig(
            levelNumber = 32,
            title = "Permafrost Vault",
            subtitle = "Double-layer ice shields",
            moveLimit = 24,
            objectives = listOf(
                LevelObjective(ObjectiveType.CLEAR_ICE, 10),
                LevelObjective(ObjectiveType.CLEAR_STONE, 4)
            ),
            targetScore = 6600,
            starThresholds = Triple(6600, 9800, 13400),
            difficulty = DifficultyTier.HARD,
            coinReward = 205,
            xpReward = 255,
            cellSetups = composeSetups(stoneCount = 4, stoneLayers = 2, iceCount = 10, iceLayers = 2)
        )
        list += LevelConfig(
            levelNumber = 33,
            title = "Deep Quarry",
            subtitle = "Crates & Stone guard the relics",
            moveLimit = 25,
            objectives = listOf(
                LevelObjective(ObjectiveType.COLLECT_DIAMONDS, 3),
                LevelObjective(ObjectiveType.CLEAR_WOOD, 8),
                LevelObjective(ObjectiveType.CLEAR_STONE, 4)
            ),
            targetScore = 7000,
            starThresholds = Triple(7000, 10500, 14200),
            difficulty = DifficultyTier.HARD,
            coinReward = 210,
            xpReward = 260,
            cellSetups = composeSetups(collectibles = 3, stoneCount = 4, stoneLayers = 2, woodCount = 8, woodLayers = 2)
        )
        list += LevelConfig(
            levelNumber = 34,
            title = "Frozen Citadel",
            subtitle = "Thaw double-frozen cells",
            moveLimit = 24,
            objectives = listOf(
                LevelObjective(ObjectiveType.CLEAR_FROZEN, 10),
                LevelObjective(ObjectiveType.CLEAR_LOCKED, 8),
                LevelObjective(ObjectiveType.COLLECT_GEMS, 32, GemType.TOPAZ)
            ),
            targetScore = 7200,
            starThresholds = Triple(7200, 10800, 14600),
            difficulty = DifficultyTier.HARD,
            coinReward = 215,
            xpReward = 270,
            cellSetups = composeSetups(
                restricted = layouts.diamondCutout(),
                lockedCount = 8,
                frozenCount = 10,
                frozenLayers = 2
            )
        )
        list += LevelConfig(
            levelNumber = 35,
            title = "Monolith Hourglass",
            subtitle = "Smash stone inside the hourglass",
            moveLimit = 25,
            objectives = listOf(
                LevelObjective(ObjectiveType.CLEAR_STONE, 6),
                LevelObjective(ObjectiveType.CLEAR_ICE, 8),
                LevelObjective(ObjectiveType.REACH_SCORE, 7800)
            ),
            targetScore = 7800,
            starThresholds = Triple(7800, 11500, 15500),
            difficulty = DifficultyTier.HARD,
            coinReward = 225,
            xpReward = 280,
            cellSetups = composeSetups(
                restricted = layouts.hourglassCutout(),
                stoneCount = 6,
                stoneLayers = 2,
                iceCount = 8,
                iceLayers = 2
            )
        )
        list += LevelConfig(
            levelNumber = 36,
            title = "Obsidian Arch",
            subtitle = "Multi-layer crates & locks",
            moveLimit = 24,
            objectives = listOf(
                LevelObjective(ObjectiveType.CLEAR_WOOD, 10),
                LevelObjective(ObjectiveType.CLEAR_LOCKED, 8),
                LevelObjective(ObjectiveType.COLLECT_GEMS, 34, GemType.AMETHYST)
            ),
            targetScore = 8000,
            starThresholds = Triple(8000, 11800, 15800),
            difficulty = DifficultyTier.HARD,
            coinReward = 230,
            xpReward = 285,
            cellSetups = composeSetups(
                restricted = layouts.archwayCutout(),
                woodCount = 10,
                woodLayers = 2,
                lockedCount = 8
            )
        )
        list += LevelConfig(
            levelNumber = 37,
            title = "Crystal Avalanche",
            subtitle = "Collect 3 Diamonds through ice",
            moveLimit = 25,
            objectives = listOf(
                LevelObjective(ObjectiveType.COLLECT_DIAMONDS, 3),
                LevelObjective(ObjectiveType.CLEAR_ICE, 12)
            ),
            targetScore = 8200,
            starThresholds = Triple(8200, 12200, 16400),
            difficulty = DifficultyTier.MASTER,
            coinReward = 235,
            xpReward = 290,
            cellSetups = composeSetups(collectibles = 3, iceCount = 12, iceLayers = 2)
        )
        list += LevelConfig(
            levelNumber = 38,
            title = "Bastion Blitz",
            subtitle = "Timed Multi-Layer Gauntlet",
            moveLimit = 45,
            timeLimitSeconds = 85,
            objectives = listOf(
                LevelObjective(ObjectiveType.CLEAR_STONE, 6),
                LevelObjective(ObjectiveType.REACH_SCORE, 9500)
            ),
            targetScore = 9500,
            starThresholds = Triple(9500, 13600, 18000),
            difficulty = DifficultyTier.MASTER,
            coinReward = 240,
            xpReward = 300,
            cellSetups = composeSetups(restricted = layouts.crossLayout(), stoneCount = 6, stoneLayers = 2)
        )
        list += LevelConfig(
            levelNumber = 39,
            title = "Double Prism",
            subtitle = "Unleash Rainbow + Rainbow!",
            moveLimit = 22,
            objectives = listOf(
                LevelObjective(ObjectiveType.CLEAR_STONE, 6),
                LevelObjective(ObjectiveType.CLEAR_ICE, 10),
                LevelObjective(ObjectiveType.REACH_SCORE, 10500)
            ),
            targetScore = 10500,
            starThresholds = Triple(10500, 15000, 20000),
            difficulty = DifficultyTier.MASTER,
            coinReward = 250,
            xpReward = 310,
            cellSetups = composeSetups(
                stoneCount = 6,
                stoneLayers = 2,
                iceCount = 10,
                iceLayers = 2,
                specials = listOf(
                    Position(0, 3) to SpecialGemType.RAINBOW,
                    Position(0, 4) to SpecialGemType.RAINBOW
                )
            )
        )
        list += LevelConfig(
            levelNumber = 40,
            title = "Emperor's Seal",
            subtitle = "Chapter 5 Boss Board",
            moveLimit = 26,
            objectives = listOf(
                LevelObjective(ObjectiveType.COLLECT_DIAMONDS, 3),
                LevelObjective(ObjectiveType.CLEAR_STONE, 6),
                LevelObjective(ObjectiveType.CLEAR_FROZEN, 8)
            ),
            targetScore = 9800,
            starThresholds = Triple(9800, 14200, 19000),
            difficulty = DifficultyTier.MASTER,
            coinReward = 280,
            xpReward = 340,
            cellSetups = composeSetups(
                restricted = layouts.frameCutout(),
                collectibles = 3,
                stoneCount = 6,
                stoneLayers = 2,
                frozenCount = 8,
                frozenLayers = 2
            )
        )

        // CHAPTER 6 (Levels 41–50): Grandmaster Boards & Strategic Combos
        list += LevelConfig(
            levelNumber = 41,
            title = "Astral Fortress",
            subtitle = "Break 3-layer stone pillars",
            moveLimit = 25,
            objectives = listOf(
                LevelObjective(ObjectiveType.CLEAR_STONE, 6),
                LevelObjective(ObjectiveType.CLEAR_LOCKED, 8),
                LevelObjective(ObjectiveType.REACH_SCORE, 9600)
            ),
            targetScore = 9600,
            starThresholds = Triple(9600, 14000, 18500),
            difficulty = DifficultyTier.MASTER,
            coinReward = 260,
            xpReward = 320,
            cellSetups = composeSetups(stoneCount = 6, stoneLayers = 3, lockedCount = 8)
        )
        list += LevelConfig(
            levelNumber = 42,
            title = "Sapphire Mirage",
            subtitle = "Twin chambers under siege",
            moveLimit = 24,
            objectives = listOf(
                LevelObjective(ObjectiveType.COLLECT_GEMS, 40, GemType.SAPPHIRE),
                LevelObjective(ObjectiveType.CLEAR_ICE, 12),
                LevelObjective(ObjectiveType.CLEAR_WOOD, 8)
            ),
            targetScore = 10000,
            starThresholds = Triple(10000, 14500, 19500),
            difficulty = DifficultyTier.MASTER,
            coinReward = 270,
            xpReward = 330,
            cellSetups = composeSetups(
                restricted = layouts.twinChambers(),
                woodCount = 8,
                woodLayers = 2,
                iceCount = 12,
                iceLayers = 2
            )
        )
        list += LevelConfig(
            levelNumber = 43,
            title = "Ruby Reactor",
            subtitle = "Color Blast + Bomb chain reaction",
            moveLimit = 22,
            objectives = listOf(
                LevelObjective(ObjectiveType.CLEAR_STONE, 6),
                LevelObjective(ObjectiveType.COLLECT_GEMS, 38, GemType.RUBY),
                LevelObjective(ObjectiveType.REACH_SCORE, 11200)
            ),
            targetScore = 11200,
            starThresholds = Triple(11200, 16000, 21500),
            difficulty = DifficultyTier.MASTER,
            coinReward = 280,
            xpReward = 340,
            cellSetups = composeSetups(
                restricted = layouts.crossLayout(),
                stoneCount = 6,
                stoneLayers = 2,
                specials = listOf(
                    Position(0, 3) to SpecialGemType.COLOR_BLAST,
                    Position(0, 4) to SpecialGemType.BOMB
                )
            )
        )
        list += LevelConfig(
            levelNumber = 44,
            title = "Glacial Staircase",
            subtitle = "Escort 4 Diamonds down the stairs",
            moveLimit = 26,
            objectives = listOf(
                LevelObjective(ObjectiveType.COLLECT_DIAMONDS, 4),
                LevelObjective(ObjectiveType.CLEAR_FROZEN, 10)
            ),
            targetScore = 10400,
            starThresholds = Triple(10400, 15000, 20000),
            difficulty = DifficultyTier.MASTER,
            coinReward = 290,
            xpReward = 350,
            cellSetups = composeSetups(
                restricted = layouts.staircaseCutout(),
                collectibles = 4,
                frozenCount = 10,
                frozenLayers = 2
            )
        )
        list += LevelConfig(
            levelNumber = 45,
            title = "Chrono Prism",
            subtitle = "Timed Master Sprint",
            moveLimit = 50,
            timeLimitSeconds = 80,
            objectives = listOf(
                LevelObjective(ObjectiveType.REACH_SCORE, 12500),
                LevelObjective(ObjectiveType.CLEAR_ICE, 10),
                LevelObjective(ObjectiveType.CLEAR_WOOD, 8)
            ),
            targetScore = 12500,
            starThresholds = Triple(12500, 17500, 23000),
            difficulty = DifficultyTier.MASTER,
            coinReward = 300,
            xpReward = 360,
            cellSetups = composeSetups(
                restricted = layouts.diamondCutout(),
                woodCount = 8,
                woodLayers = 1,
                iceCount = 10,
                iceLayers = 2
            )
        )
        list += LevelConfig(
            levelNumber = 46,
            title = "Shattered Crown",
            subtitle = "Heavy stone & locked jewels",
            moveLimit = 25,
            objectives = listOf(
                LevelObjective(ObjectiveType.CLEAR_STONE, 8),
                LevelObjective(ObjectiveType.CLEAR_LOCKED, 10),
                LevelObjective(ObjectiveType.COLLECT_GEMS, 36, GemType.EMERALD)
            ),
            targetScore = 11000,
            starThresholds = Triple(11000, 15800, 21000),
            difficulty = DifficultyTier.MASTER,
            coinReward = 310,
            xpReward = 370,
            cellSetups = composeSetups(
                restricted = layouts.archwayCutout(),
                stoneCount = 8,
                stoneLayers = 3,
                lockedCount = 10
            )
        )
        list += LevelConfig(
            levelNumber = 47,
            title = "Topaz Singularity",
            subtitle = "Dense frost & crates",
            moveLimit = 25,
            objectives = listOf(
                LevelObjective(ObjectiveType.CLEAR_FROZEN, 12),
                LevelObjective(ObjectiveType.CLEAR_WOOD, 10),
                LevelObjective(ObjectiveType.COLLECT_GEMS, 40, GemType.TOPAZ)
            ),
            targetScore = 11600,
            starThresholds = Triple(11600, 16500, 22000),
            difficulty = DifficultyTier.MASTER,
            coinReward = 320,
            xpReward = 380,
            cellSetups = composeSetups(
                restricted = layouts.hourglassCutout(),
                woodCount = 10,
                woodLayers = 2,
                frozenCount = 12,
                frozenLayers = 2
            )
        )
        list += LevelConfig(
            levelNumber = 48,
            title = "Celestial Spire",
            subtitle = "Four relics through triple ice",
            moveLimit = 26,
            objectives = listOf(
                LevelObjective(ObjectiveType.COLLECT_DIAMONDS, 4),
                LevelObjective(ObjectiveType.CLEAR_ICE, 12),
                LevelObjective(ObjectiveType.CLEAR_STONE, 6)
            ),
            targetScore = 12000,
            starThresholds = Triple(12000, 17200, 23000),
            difficulty = DifficultyTier.MASTER,
            coinReward = 340,
            xpReward = 400,
            cellSetups = composeSetups(
                collectibles = 4,
                stoneCount = 6,
                stoneLayers = 2,
                iceCount = 12,
                iceLayers = 3
            )
        )
        list += LevelConfig(
            levelNumber = 49,
            title = "Amethyst Eclipse",
            subtitle = "Penultimate Jewel Trials",
            moveLimit = 25,
            objectives = listOf(
                LevelObjective(ObjectiveType.REACH_SCORE, 14000),
                LevelObjective(ObjectiveType.CLEAR_STONE, 8),
                LevelObjective(ObjectiveType.CLEAR_FROZEN, 10),
                LevelObjective(ObjectiveType.CLEAR_LOCKED, 8)
            ),
            targetScore = 14000,
            starThresholds = Triple(14000, 19500, 26000),
            difficulty = DifficultyTier.MASTER,
            coinReward = 360,
            xpReward = 420,
            cellSetups = composeSetups(
                restricted = layouts.frameCutout(),
                stoneCount = 8,
                stoneLayers = 3,
                lockedCount = 8,
                frozenCount = 10,
                frozenLayers = 2
            )
        )
        list += LevelConfig(
            levelNumber = 50,
            title = "Crown of Gem Pop",
            subtitle = "Grand Finale — Conquer the Royal Vault",
            moveLimit = 28,
            objectives = listOf(
                LevelObjective(ObjectiveType.REACH_SCORE, 16000),
                LevelObjective(ObjectiveType.COLLECT_DIAMONDS, 4),
                LevelObjective(ObjectiveType.CLEAR_STONE, 8),
                LevelObjective(ObjectiveType.CLEAR_ICE, 10)
            ),
            targetScore = 16000,
            starThresholds = Triple(16000, 22500, 30000),
            difficulty = DifficultyTier.MASTER,
            coinReward = 500,
            xpReward = 600,
            cellSetups = composeSetups(
                collectibles = 4,
                stoneCount = 8,
                stoneLayers = 3,
                iceCount = 10,
                iceLayers = 2,
                specials = listOf(
                    Position(0, 3) to SpecialGemType.RAINBOW,
                    Position(0, 4) to SpecialGemType.BOMB
                )
            ),
            tutorialHint = "Use every combo you've mastered to claim the Royal Crown of Gem Pop!"
        )

        return list
    }

    private class BoardLayouts {
        val stoneCandidates = listOf(
            Position(2, 2), Position(2, 5), Position(5, 2), Position(5, 5),
            Position(3, 1), Position(3, 6), Position(4, 1), Position(4, 6),
            Position(1, 2), Position(1, 5), Position(6, 2), Position(6, 5)
        )
        val woodCandidates = listOf(
            Position(2, 1), Position(2, 6), Position(4, 1), Position(4, 6),
            Position(3, 2), Position(3, 5), Position(5, 1), Position(5, 6),
            Position(1, 3), Position(1, 4), Position(6, 3), Position(6, 4)
        )
        val iceCandidates = listOf(
            Position(3, 3), Position(3, 4), Position(4, 3), Position(4, 4),
            Position(2, 3), Position(2, 4), Position(5, 3), Position(5, 4),
            Position(3, 0), Position(3, 7), Position(4, 0), Position(4, 7),
            Position(2, 0), Position(2, 7), Position(5, 0), Position(5, 7)
        )
        val lockedCandidates = listOf(
            Position(1, 1), Position(1, 6), Position(6, 1), Position(6, 6),
            Position(2, 0), Position(2, 7), Position(5, 0), Position(5, 7),
            Position(4, 2), Position(4, 5), Position(3, 0), Position(3, 7)
        )
        val frozenCandidates = listOf(
            Position(1, 2), Position(1, 5), Position(6, 2), Position(6, 5),
            Position(2, 3), Position(2, 4), Position(5, 3), Position(5, 4),
            Position(3, 3), Position(3, 4), Position(4, 3), Position(4, 4),
            Position(1, 3), Position(1, 4), Position(6, 3), Position(6, 4)
        )

        fun cornerCutouts(): List<CellSetup> = listOf(
            Position(0, 0), Position(0, 7), Position(7, 0), Position(7, 7)
        ).map { CellSetup(it, obstacle = ObstacleType.RESTRICTED) }

        fun sideNotches(): List<CellSetup> = listOf(
            Position(3, 0), Position(4, 0), Position(3, 7), Position(4, 7)
        ).map { CellSetup(it, obstacle = ObstacleType.RESTRICTED) }

        fun diamondCutout(): List<CellSetup> = listOf(
            Position(0, 0), Position(0, 1), Position(1, 0),
            Position(0, 6), Position(0, 7), Position(1, 7),
            Position(6, 0), Position(7, 0), Position(7, 1),
            Position(6, 7), Position(7, 6), Position(7, 7)
        ).map { CellSetup(it, obstacle = ObstacleType.RESTRICTED) }

        fun centerWindow(): List<CellSetup> = listOf(
            Position(3, 3), Position(3, 4), Position(4, 3), Position(4, 4)
        ).map { CellSetup(it, obstacle = ObstacleType.RESTRICTED) }

        fun crossLayout(): List<CellSetup> = listOf(
            Position(0, 0), Position(0, 1), Position(1, 0), Position(1, 1),
            Position(0, 6), Position(0, 7), Position(1, 6), Position(1, 7),
            Position(6, 0), Position(6, 1), Position(7, 0), Position(7, 1),
            Position(6, 6), Position(6, 7), Position(7, 6), Position(7, 7)
        ).map { CellSetup(it, obstacle = ObstacleType.RESTRICTED) }

        fun twinChambers(): List<CellSetup> = listOf(
            Position(0, 3), Position(0, 4), Position(7, 3), Position(7, 4),
            Position(3, 3), Position(4, 4)
        ).map { CellSetup(it, obstacle = ObstacleType.RESTRICTED) }

        fun staircaseCutout(): List<CellSetup> = listOf(
            Position(0, 5), Position(0, 6), Position(0, 7),
            Position(1, 6), Position(1, 7),
            Position(2, 7),
            Position(5, 0),
            Position(6, 0), Position(6, 1),
            Position(7, 0), Position(7, 1), Position(7, 2)
        ).map { CellSetup(it, obstacle = ObstacleType.RESTRICTED) }

        fun archwayCutout(): List<CellSetup> = listOf(
            Position(0, 0), Position(0, 7),
            Position(6, 3), Position(6, 4), Position(7, 3), Position(7, 4)
        ).map { CellSetup(it, obstacle = ObstacleType.RESTRICTED) }

        fun frameCutout(): List<CellSetup> = listOf(
            Position(2, 2), Position(2, 5), Position(5, 2), Position(5, 5)
        ).map { CellSetup(it, obstacle = ObstacleType.RESTRICTED) }

        fun hourglassCutout(): List<CellSetup> = listOf(
            Position(2, 0), Position(3, 0), Position(3, 1), Position(4, 0), Position(4, 1), Position(5, 0),
            Position(2, 7), Position(3, 7), Position(3, 6), Position(4, 7), Position(4, 6), Position(5, 7)
        ).map { CellSetup(it, obstacle = ObstacleType.RESTRICTED) }
    }
}

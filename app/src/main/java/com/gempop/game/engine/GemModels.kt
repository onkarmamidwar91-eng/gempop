package com.gempop.game.engine

import kotlin.math.abs

const val BOARD_SIZE = 8

enum class GemType(val displayName: String) {
    RUBY("Ruby"),
    SAPPHIRE("Sapphire"),
    EMERALD("Emerald"),
    TOPAZ("Topaz"),
    AMETHYST("Amethyst"),
    DIAMOND("Diamond");

    companion object {
        val standardColors: List<GemType> = listOf(RUBY, SAPPHIRE, EMERALD, TOPAZ, AMETHYST)
    }
}

enum class SpecialGemType {
    NONE,
    STRIPED_HORIZONTAL,
    STRIPED_VERTICAL,
    BOMB,
    COLOR_BLAST,
    RAINBOW;

    fun isStriped(): Boolean = this == STRIPED_HORIZONTAL || this == STRIPED_VERTICAL
    fun isColorUniversal(): Boolean = this == COLOR_BLAST || this == RAINBOW
}

enum class ObstacleType {
    NONE,
    ICE,
    WOOD_CRATE,
    STONE_BLOCKER,
    LOCKED,
    FROZEN_CELL,
    RESTRICTED
}

enum class BoosterType(
    val title: String,
    val description: String,
    val coinCost: Int
) {
    HAMMER("Crystal Hammer", "Smash any single gem or obstacle layer.", 120),
    SHUFFLE("Prism Shuffle", "Rearrange all gems on the board.", 80),
    EXTRA_MOVES("+5 Moves", "Add 5 extra moves to the current level.", 150),
    COLOR_CLEAR("Color Nova", "Clear every gem of a chosen color.", 200),
    ROW_CLEAR("Row Beam", "Blast across an entire horizontal row.", 140),
    COLUMN_CLEAR("Column Beam", "Blast down an entire vertical column.", 140),
    FREE_SWAP("Free Swap", "Swap any two adjacent gems without costing a move.", 100)
}

enum class GameState {
    READY,
    SWAPPING,
    REVERTING,
    RESOLVING,
    FALLING,
    CHECKING_DEADLOCK,
    SHUFFLING,
    BOOSTER_TARGETING,
    PAUSED,
    WON,
    LOST
}

data class Position(val row: Int, val col: Int) {
    fun isAdjacentTo(other: Position): Boolean {
        val dr = abs(row - other.row)
        val dc = abs(col - other.col)
        return (dr == 1 && dc == 0) || (dr == 0 && dc == 1)
    }

    fun inBounds(size: Int = BOARD_SIZE): Boolean = row in 0 until size && col in 0 until size
}

data class Move(val from: Position, val to: Position)

data class Gem(
    val id: Long,
    val type: GemType,
    val special: SpecialGemType = SpecialGemType.NONE,
    val isCollectible: Boolean = false
)

data class BoardCell(
    val position: Position,
    val gem: Gem? = null,
    val obstacle: ObstacleType = ObstacleType.NONE,
    val obstacleLayers: Int = 0,
    val frozenLayers: Int = 0
) {
    val isRestricted: Boolean get() = obstacle == ObstacleType.RESTRICTED
    val isSolidBlocker: Boolean
        get() = obstacle == ObstacleType.WOOD_CRATE || obstacle == ObstacleType.STONE_BLOCKER
    val isPlayable: Boolean get() = !isRestricted
    val canContainGem: Boolean get() = isPlayable && !isSolidBlocker
    val canSwap: Boolean
        get() = canContainGem && gem != null && obstacle != ObstacleType.LOCKED && !gem.isCollectible
    val canMatchColor: Boolean
        get() = canContainGem && gem != null && !gem.isCollectible && !gem.special.isColorUniversal()
}

enum class MatchShape {
    THREE,
    FOUR_LINE,
    FIVE_LINE,
    T_SHAPE,
    L_SHAPE
}

data class MatchGroup(
    val positions: Set<Position>,
    val gemType: GemType,
    val shape: MatchShape,
    val spawnSpecial: SpecialGemType,
    val spawnAnchor: Position
)

sealed interface VisualEffectEvent {
    val id: Long

    data class GemBurst(
        override val id: Long,
        val position: Position,
        val gemType: GemType,
        val isExplosion: Boolean = false
    ) : VisualEffectEvent

    data class LaserBeam(
        override val id: Long,
        val origin: Position,
        val horizontal: Boolean,
        val vertical: Boolean,
        val gemType: GemType,
        val spanWidth: Int = 1
    ) : VisualEffectEvent

    data class ScorePopup(
        override val id: Long,
        val position: Position,
        val points: Int,
        val comboMultiplier: Int
    ) : VisualEffectEvent

    data class ColorZap(
        override val id: Long,
        val origin: Position,
        val targets: List<Position>,
        val targetColor: GemType
    ) : VisualEffectEvent
}

enum class ObjectiveType {
    REACH_SCORE,
    COLLECT_GEMS,
    CLEAR_ICE,
    CLEAR_WOOD,
    CLEAR_STONE,
    CLEAR_FROZEN,
    CLEAR_LOCKED,
    COLLECT_DIAMONDS
}

data class LevelObjective(
    val type: ObjectiveType,
    val targetAmount: Int,
    val targetGem: GemType? = null
)

enum class DifficultyTier(val label: String) {
    EASY("Casual"),
    MEDIUM("Challenging"),
    HARD("Hard"),
    MASTER("Master")
}

data class CellSetup(
    val position: Position,
    val obstacle: ObstacleType = ObstacleType.NONE,
    val layers: Int = 1,
    val frozenLayers: Int = 0,
    val hasCollectible: Boolean = false,
    val presetSpecial: SpecialGemType = SpecialGemType.NONE
)

data class LevelConfig(
    val levelNumber: Int,
    val title: String,
    val subtitle: String,
    val moveLimit: Int,
    val timeLimitSeconds: Int? = null,
    val objectives: List<LevelObjective>,
    val targetScore: Int,
    val starThresholds: Triple<Int, Int, Int>,
    val difficulty: DifficultyTier,
    val coinReward: Int,
    val xpReward: Int,
    val availableColors: List<GemType> = GemType.standardColors,
    val cellSetups: List<CellSetup> = emptyList(),
    val tutorialHint: String? = null
)

data class ObjectiveProgress(
    val objective: LevelObjective,
    val currentAmount: Int
) {
    val isComplete: Boolean get() = currentAmount >= objective.targetAmount
    val progressFraction: Float
        get() = if (objective.targetAmount <= 0) 1f
        else (currentAmount.toFloat() / objective.targetAmount).coerceIn(0f, 1f)
}

data class ResolutionStepResult(
    val board: Array<Array<BoardCell>>,
    val clearedPositions: Set<Position>,
    val newlySpawnedSpecials: List<Pair<Position, SpecialGemType>>,
    val scoreGained: Int,
    val comboCount: Int,
    val cascadeDepth: Int,
    val gemsCollected: Map<GemType, Int>,
    val iceCleared: Int,
    val woodCleared: Int,
    val stoneCleared: Int,
    val frozenCleared: Int,
    val lockedCleared: Int,
    val diamondsCollected: Int,
    val effects: List<VisualEffectEvent>,
    val specialsTriggered: Int
) {
    override fun equals(other: Any?): Boolean = this === other
    override fun hashCode(): Int = System.identityHashCode(this)
}

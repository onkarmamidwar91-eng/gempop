package com.gempop.game.viewmodel

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.gempop.game.audio.SoundEngine
import com.gempop.game.data.GameRepository
import com.gempop.game.data.PlayerPreferences
import com.gempop.game.engine.BOARD_SIZE
import com.gempop.game.engine.BoardCell
import com.gempop.game.engine.BoardEngine
import com.gempop.game.engine.BoosterType
import com.gempop.game.engine.GameState
import com.gempop.game.engine.GemType
import com.gempop.game.engine.LevelConfig
import com.gempop.game.engine.LevelRepository
import com.gempop.game.engine.ObjectiveProgress
import com.gempop.game.engine.ObjectiveType
import com.gempop.game.engine.Position
import com.gempop.game.engine.ResolutionStepResult
import com.gempop.game.engine.VisualEffectEvent
import com.gempop.game.monetization.AdManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class GameplayUiState(
    val level: LevelConfig = LevelRepository.getLevel(1),
    val board: List<List<BoardCell>> = emptyList(),
    val gameState: GameState = GameState.READY,
    val selectedPosition: Position? = null,
    val swappingPair: Pair<Position, Position>? = null,
    val revertingPair: Pair<Position, Position>? = null,
    val activeBooster: BoosterType? = null,
    val freeSwapActive: Boolean = false,
    val score: Int = 0,
    val movesRemaining: Int = 18,
    val timeRemainingSeconds: Int? = null,
    val comboCount: Int = 0,
    val objectiveProgress: List<ObjectiveProgress> = emptyList(),
    val activeEffects: List<VisualEffectEvent> = emptyList(),
    val showShuffleBanner: Boolean = false,
    val starsEarned: Int = 0,
    val coinsEarned: Int = 0,
    val moveBonusScore: Int = 0,
    val failureReason: String = "",
    val usedExtraMovesOffer: Boolean = false,
    val hintPair: Pair<Position, Position>? = null
)

class GameViewModel(
    private val repository: GameRepository,
    private val soundEngine: SoundEngine,
    private val adManager: AdManager
) : ViewModel() {

    private val engine = BoardEngine()

    private val _uiState = MutableStateFlow(GameplayUiState())
    val uiState: StateFlow<GameplayUiState> = _uiState.asStateFlow()

    val preferences: StateFlow<PlayerPreferences> = repository.playerPreferences
        .stateIn(viewModelScope, SharingStarted.Eagerly, PlayerPreferences())

    private var timerJob: Job? = null
    private var resolutionJob: Job? = null
    private var totalGemsPoppedThisLevel = 0
    private var totalSpecialsThisLevel = 0
    private val collectedByColor = mutableMapOf<GemType, Int>()
    private var clearedIce = 0
    private var clearedWood = 0
    private var clearedStone = 0
    private var clearedFrozen = 0
    private var clearedLocked = 0
    private var collectedDiamonds = 0

    fun startLevel(levelNumber: Int, isDailyPuzzle: Boolean = false) {
        timerJob?.cancel()
        resolutionJob?.cancel()

        val level = if (isDailyPuzzle) {
            val todayEpoch = System.currentTimeMillis() / 86_400_000L
            LevelRepository.getDailyPuzzle(todayEpoch)
        } else {
            LevelRepository.getLevel(levelNumber)
        }

        val rawBoard = engine.createBoard(level)
        totalGemsPoppedThisLevel = 0
        totalSpecialsThisLevel = 0
        collectedByColor.clear()
        clearedIce = 0
        clearedWood = 0
        clearedStone = 0
        clearedFrozen = 0
        clearedLocked = 0
        collectedDiamonds = 0

        _uiState.value = GameplayUiState(
            level = level,
            board = rawBoard.toImmutableLists(),
            gameState = GameState.READY,
            movesRemaining = level.moveLimit,
            timeRemainingSeconds = level.timeLimitSeconds,
            objectiveProgress = computeObjectiveProgress(level, 0)
        )

        viewModelScope.launch {
            repository.recordLevelAttempt(level.levelNumber)
        }

        if (level.timeLimitSeconds != null) {
            startTimerLoop()
        }
    }

    private fun startTimerLoop() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                val cur = _uiState.value
                if (cur.gameState == GameState.WON || cur.gameState == GameState.LOST) break
                if (cur.gameState == GameState.PAUSED) continue
                val t = cur.timeRemainingSeconds ?: break
                val nextT = (t - 1).coerceAtLeast(0)
                _uiState.update { it.copy(timeRemainingSeconds = nextT) }
                if (nextT == 0 && cur.gameState == GameState.READY) {
                    triggerLoss("Time ran out before finishing all objectives!")
                    break
                }
            }
        }
    }

    fun pauseGame() {
        val state = _uiState.value.gameState
        if (state == GameState.READY || state == GameState.BOOSTER_TARGETING) {
            _uiState.update { it.copy(gameState = GameState.PAUSED) }
        }
    }

    fun resumeGame() {
        if (_uiState.value.gameState == GameState.PAUSED) {
            val next = if (_uiState.value.activeBooster != null) GameState.BOOSTER_TARGETING else GameState.READY
            _uiState.update { it.copy(gameState = next) }
        }
    }

    fun showMoveHint() {
        val state = _uiState.value
        if (state.gameState != GameState.READY) return
        val board = state.board.toMutableArray()
        val move = engine.findPossibleMoves(board).firstOrNull()
        if (move != null) {
            soundEngine.playSelect()
            _uiState.update { it.copy(hintPair = move.from to move.to) }
        }
    }

    fun onCellTapped(position: Position) {
        val cur = _uiState.value
        if (cur.gameState == GameState.BOOSTER_TARGETING && cur.activeBooster != null) {
            applyTargetedBooster(cur.activeBooster, position)
            return
        }
        if (cur.gameState != GameState.READY) return

        val board = cur.board.toMutableArray()
        val tappedCell = board[position.row][position.col]
        if (!tappedCell.canSwap && cur.selectedPosition == null) {
            soundEngine.playInvalidSwap()
            return
        }

        val prev = cur.selectedPosition
        if (prev == null) {
            soundEngine.playSelect()
            _uiState.update { it.copy(selectedPosition = position, hintPair = null) }
            return
        }
        if (prev == position) {
            _uiState.update { it.copy(selectedPosition = null) }
            return
        }
        if (prev.isAdjacentTo(position)) {
            attemptSwap(prev, position)
        } else if (tappedCell.canSwap) {
            soundEngine.playSelect()
            _uiState.update { it.copy(selectedPosition = position, hintPair = null) }
        } else {
            _uiState.update { it.copy(selectedPosition = null) }
        }
    }

    fun onSwipeSwap(from: Position, to: Position) {
        val cur = _uiState.value
        if (cur.gameState != GameState.READY) return
        if (!from.inBounds() || !to.inBounds() || !from.isAdjacentTo(to)) return
        attemptSwap(from, to)
    }

    private fun attemptSwap(from: Position, to: Position) {
        val cur = _uiState.value
        if (cur.gameState != GameState.READY) return

        val board = cur.board.toMutableArray()
        val freeSwap = cur.freeSwapActive

        resolutionJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    gameState = GameState.SWAPPING,
                    selectedPosition = null,
                    hintPair = null,
                    swappingPair = from to to
                )
            }
            soundEngine.playSwap()
            delay(170L)

            val result = engine.executeSwap(board, from, to, freeSwap)
            if (result == null) {
                soundEngine.playInvalidSwap()
                _uiState.update {
                    it.copy(
                        gameState = GameState.REVERTING,
                        swappingPair = null,
                        revertingPair = from to to
                    )
                }
                delay(180L)
                _uiState.update {
                    it.copy(
                        gameState = GameState.READY,
                        revertingPair = null
                    )
                }
                return@launch
            }

            val movesAfter = if (freeSwap) cur.movesRemaining else (cur.movesRemaining - 1).coerceAtLeast(0)
            _uiState.update {
                it.copy(
                    swappingPair = null,
                    movesRemaining = movesAfter,
                    freeSwapActive = false
                )
            }

            if (result.clearedPositions.isEmpty() && freeSwap) {
                // Free swap rearranged gems without immediate match
                _uiState.update {
                    it.copy(
                        board = result.board.toImmutableLists(),
                        gameState = GameState.READY
                    )
                }
                checkDeadlockAndEndConditions()
                return@launch
            }

            runResolutionAndCascades(result)
        }
    }

    fun onBoosterClicked(type: BoosterType) {
        val cur = _uiState.value
        // Prevent boosters from being used during board animations
        if (cur.gameState != GameState.READY && cur.gameState != GameState.BOOSTER_TARGETING) return

        if (cur.activeBooster == type) {
            _uiState.update { it.copy(activeBooster = null, gameState = GameState.READY) }
            return
        }

        val count = preferences.value.boosterCounts[type] ?: 0
        if (count <= 0) return

        soundEngine.playButton()

        when (type) {
            BoosterType.EXTRA_MOVES -> {
                viewModelScope.launch {
                    if (repository.consumeBooster(type)) {
                        soundEngine.playSpecialCreate()
                        _uiState.update {
                            it.copy(
                                movesRemaining = it.movesRemaining + 5,
                                activeBooster = null,
                                gameState = GameState.READY
                            )
                        }
                    }
                }
            }

            BoosterType.FREE_SWAP -> {
                viewModelScope.launch {
                    if (repository.consumeBooster(type)) {
                        soundEngine.playSpecialCreate()
                        _uiState.update {
                            it.copy(
                                freeSwapActive = true,
                                activeBooster = null,
                                gameState = GameState.READY
                            )
                        }
                    }
                }
            }

            BoosterType.SHUFFLE -> {
                resolutionJob = viewModelScope.launch {
                    if (repository.consumeBooster(type)) {
                        _uiState.update { it.copy(gameState = GameState.SHUFFLING, showShuffleBanner = true) }
                        delay(420L)
                        val board = _uiState.value.board.toMutableArray()
                        val res = engine.applyBooster(board, BoosterType.SHUFFLE, null, _uiState.value.level.availableColors)
                        soundEngine.playSpecialCreate()
                        _uiState.update {
                            it.copy(
                                board = (res?.board ?: board).toImmutableLists(),
                                gameState = GameState.READY,
                                showShuffleBanner = false,
                                activeBooster = null
                            )
                        }
                    }
                }
            }

            BoosterType.HAMMER, BoosterType.COLOR_CLEAR, BoosterType.ROW_CLEAR, BoosterType.COLUMN_CLEAR -> {
                _uiState.update {
                    it.copy(
                        activeBooster = type,
                        gameState = GameState.BOOSTER_TARGETING,
                        selectedPosition = null
                    )
                }
            }
        }
    }

    private fun applyTargetedBooster(type: BoosterType, target: Position) {
        val cur = _uiState.value
        val board = cur.board.toMutableArray()
        val preview = engine.applyBooster(board, type, target, cur.level.availableColors) ?: return

        resolutionJob = viewModelScope.launch {
            if (!repository.consumeBooster(type)) {
                _uiState.update { it.copy(activeBooster = null, gameState = GameState.READY) }
                return@launch
            }
            _uiState.update { it.copy(activeBooster = null, gameState = GameState.RESOLVING) }
            runResolutionAndCascades(preview)
        }
    }

    private suspend fun runResolutionAndCascades(initialStep: ResolutionStepResult) {
        var step: ResolutionStepResult? = initialStep
        var cascadeDepth = 0
        var latestCombo = initialStep.comboCount

        while (step != null) {
            _uiState.update { it.copy(gameState = GameState.RESOLVING) }
            applyStepMetrics(step)

            if (step.newlySpawnedSpecials.isNotEmpty() || step.specialsTriggered > 0) {
                if (step.specialsTriggered > 0) soundEngine.playExplosion() else soundEngine.playSpecialCreate()
            } else {
                soundEngine.playMatch(step.comboCount)
            }

            _uiState.update { cur ->
                cur.copy(
                    board = step!!.board.toImmutableLists(),
                    score = cur.score + step!!.scoreGained,
                    comboCount = step!!.comboCount,
                    activeEffects = step!!.effects,
                    objectiveProgress = computeObjectiveProgress(cur.level, cur.score + step!!.scoreGained)
                )
            }
            delay(260L)

            // Gravity + Refill
            _uiState.update { it.copy(gameState = GameState.FALLING, activeEffects = emptyList()) }
            val (fallenBoard, diamondsDropped) = engine.applyGravityAndRefill(
                step.board,
                _uiState.value.level.availableColors
            )
            if (diamondsDropped > 0) {
                collectedDiamonds += diamondsDropped
                soundEngine.playCoin()
            }

            _uiState.update { cur ->
                cur.copy(
                    board = fallenBoard.toImmutableLists(),
                    objectiveProgress = computeObjectiveProgress(cur.level, cur.score)
                )
            }
            delay(210L)

            cascadeDepth++
            latestCombo = step.comboCount
            step = engine.resolveCascade(fallenBoard, cascadeDepth, latestCombo)
        }

        repository.recordMatchProgressOnly(
            gemsPopped = initialStep.gemsCollected.values.sum(),
            specialsCreated = initialStep.newlySpawnedSpecials.size
        )

        checkDeadlockAndEndConditions()
    }

    private suspend fun checkDeadlockAndEndConditions() {
        val cur = _uiState.value
        val allComplete = cur.objectiveProgress.all { it.isComplete }

        if (allComplete) {
            triggerWin()
            return
        }

        if (cur.movesRemaining <= 0) {
            triggerLoss("Out of moves! So close—try again or add +5 extra moves.")
            return
        }

        val timeRem = cur.timeRemainingSeconds
        if (timeRem != null && timeRem <= 0) {
            triggerLoss("Time expired before all objectives were completed!")
            return
        }

        // Deadlock detection & automatic shuffle
        _uiState.update { it.copy(gameState = GameState.CHECKING_DEADLOCK) }
        val currentBoard = cur.board.toMutableArray()
        if (engine.isDeadlocked(currentBoard)) {
            _uiState.update { it.copy(gameState = GameState.SHUFFLING, showShuffleBanner = true) }
            delay(950L)
            val reshuffled = engine.shuffleBoard(currentBoard, cur.level.availableColors)
            soundEngine.playSpecialCreate()
            _uiState.update {
                it.copy(
                    board = reshuffled.toImmutableLists(),
                    showShuffleBanner = false,
                    gameState = GameState.READY,
                    comboCount = 0
                )
            }
        } else {
            _uiState.update { it.copy(gameState = GameState.READY, comboCount = 0) }
        }
    }

    private fun applyStepMetrics(step: ResolutionStepResult) {
        step.gemsCollected.forEach { (gemType, count) ->
            collectedByColor[gemType] = (collectedByColor[gemType] ?: 0) + count
            totalGemsPoppedThisLevel += count
        }
        totalSpecialsThisLevel += step.newlySpawnedSpecials.size
        clearedIce += step.iceCleared
        clearedWood += step.woodCleared
        clearedStone += step.stoneCleared
        clearedFrozen += step.frozenCleared
        clearedLocked += step.lockedCleared
        collectedDiamonds += step.diamondsCollected
    }

    private fun computeObjectiveProgress(level: LevelConfig, currentScore: Int): List<ObjectiveProgress> =
        level.objectives.map { obj ->
            val current = when (obj.type) {
                ObjectiveType.REACH_SCORE -> currentScore
                ObjectiveType.COLLECT_GEMS -> collectedByColor[obj.targetGem] ?: 0
                ObjectiveType.CLEAR_ICE -> clearedIce
                ObjectiveType.CLEAR_WOOD -> clearedWood
                ObjectiveType.CLEAR_STONE -> clearedStone
                ObjectiveType.CLEAR_FROZEN -> clearedFrozen
                ObjectiveType.CLEAR_LOCKED -> clearedLocked
                ObjectiveType.COLLECT_DIAMONDS -> collectedDiamonds
            }
            ObjectiveProgress(obj, current.coerceAtMost(obj.targetAmount))
        }

    private fun triggerWin() {
        timerJob?.cancel()
        val cur = _uiState.value
        val moveBonus = engine.calculateRemainingMovesBonus(cur.movesRemaining)
        val finalScore = cur.score + moveBonus
        val stars = engine.calculateStars(finalScore, cur.level)
        val coins = cur.level.coinReward + (stars - 1) * 20

        soundEngine.playVictory()
        _uiState.update {
            it.copy(
                score = finalScore,
                moveBonusScore = moveBonus,
                starsEarned = stars,
                coinsEarned = coins,
                gameState = GameState.WON,
                objectiveProgress = computeObjectiveProgress(cur.level, finalScore)
            )
        }

        viewModelScope.launch {
            repository.recordLevelWin(
                levelNumber = cur.level.levelNumber,
                score = finalScore,
                stars = stars,
                coinsEarned = coins,
                xpEarned = cur.level.xpReward,
                gemsPopped = totalGemsPoppedThisLevel,
                specialsCreated = totalSpecialsThisLevel
            )
        }
    }

    private fun triggerLoss(reason: String) {
        timerJob?.cancel()
        soundEngine.playFailure()
        _uiState.update {
            it.copy(
                gameState = GameState.LOST,
                failureReason = reason
            )
        }
    }

    fun continueWithRewardedAd(activity: Activity?, onUnavailable: () -> Unit) {
        adManager.showRewardedAd(
            activity = activity,
            onRewardEarned = {
                grantContinueMoves(5)
            },
            onUnavailable = onUnavailable
        )
    }

    fun continueWithCoins(cost: Int = 150): Boolean {
        val curCoins = preferences.value.coins
        if (curCoins < cost) return false
        viewModelScope.launch {
            repository.grantAdBonusCoins(-cost)
            grantContinueMoves(5)
        }
        return true
    }

    private fun grantContinueMoves(extraMoves: Int) {
        val cur = _uiState.value
        val addedTime = if (cur.level.timeLimitSeconds != null) 30 else cur.timeRemainingSeconds
        _uiState.update {
            it.copy(
                movesRemaining = it.movesRemaining + extraMoves,
                timeRemainingSeconds = addedTime,
                gameState = GameState.READY,
                usedExtraMovesOffer = true,
                failureReason = ""
            )
        }
        if (cur.level.timeLimitSeconds != null) {
            startTimerLoop()
        }
    }

    private fun Array<Array<BoardCell>>.toImmutableLists(): List<List<BoardCell>> =
        map { row -> row.toList() }

    private fun List<List<BoardCell>>.toMutableArray(): Array<Array<BoardCell>> =
        Array(BOARD_SIZE) { r -> Array(BOARD_SIZE) { c -> this[r][c] } }

    override fun onCleared() {
        timerJob?.cancel()
        resolutionJob?.cancel()
        super.onCleared()
    }

    class Factory(
        private val repository: GameRepository,
        private val soundEngine: SoundEngine,
        private val adManager: AdManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            GameViewModel(repository, soundEngine, adManager) as T
    }
}

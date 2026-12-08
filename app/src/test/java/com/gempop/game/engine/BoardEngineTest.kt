package com.gempop.game.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import kotlin.random.Random

class BoardEngineTest {

    private lateinit var engine: BoardEngine

    @Before
    fun setup() {
        engine = BoardEngine(Random(42L))
    }

    private fun emptyStandardBoard(): Array<Array<BoardCell>> {
        val pattern = listOf(
            GemType.RUBY, GemType.SAPPHIRE, GemType.EMERALD, GemType.TOPAZ, GemType.AMETHYST
        )
        return Array(BOARD_SIZE) { r ->
            Array(BOARD_SIZE) { c ->
                BoardCell(
                    position = Position(r, c),
                    gem = Gem(engine.nextGemId(), pattern[(r * 2 + c) % pattern.size])
                )
            }
        }
    }

    @Test
    fun initialBoardHasNoMatchesAndHasLegalMove() {
        val level = LevelRepository.getLevel(1)
        val board = engine.createBoard(level)
        assertTrue("Initial board should have 0 matches", MatchDetector.findMatches(board).isEmpty())
        assertTrue("Initial board should have >= 1 possible move", engine.findPossibleMoves(board).isNotEmpty())
    }

    @Test
    fun invalidSwapIsRejected() {
        val board = emptyStandardBoard()
        assertFalse(engine.isValidSwap(board, Position(0, 0), Position(0, 1)))
        assertNull(engine.executeSwap(board, Position(0, 0), Position(0, 1)))
        // Non-adjacent swap rejected
        assertFalse(engine.isValidSwap(board, Position(0, 0), Position(2, 2)))
    }

    @Test
    fun horizontalMatchThreeClearsGemsAndScores() {
        val board = emptyStandardBoard()
        // Setup horizontal match after swapping (1,2) and (0,2): R, R at (0,0),(0,1) and R at (1,2)
        board[0][0] = board[0][0].copy(gem = Gem(100, GemType.RUBY))
        board[0][1] = board[0][1].copy(gem = Gem(101, GemType.RUBY))
        board[0][2] = board[0][2].copy(gem = Gem(102, GemType.TOPAZ))
        board[1][2] = board[1][2].copy(gem = Gem(103, GemType.RUBY))
        // Ensure (1,0),(1,1) aren't Topaz creating side matches
        board[1][0] = board[1][0].copy(gem = Gem(104, GemType.EMERALD))
        board[1][1] = board[1][1].copy(gem = Gem(105, GemType.SAPPHIRE))

        val res = engine.executeSwap(board, Position(1, 2), Position(0, 2))
        assertNotNull(res)
        assertTrue(res!!.clearedPositions.containsAll(listOf(Position(0, 0), Position(0, 1), Position(0, 2))))
        assertTrue(res.scoreGained > 0)
        assertEquals(3, res.gemsCollected[GemType.RUBY])
    }

    @Test
    fun verticalMatchFourCreatesHorizontalStripedGem() {
        val board = emptyStandardBoard()
        board[0][3] = board[0][3].copy(gem = Gem(200, GemType.SAPPHIRE))
        board[1][3] = board[1][3].copy(gem = Gem(201, GemType.SAPPHIRE))
        board[2][3] = board[2][3].copy(gem = Gem(202, GemType.TOPAZ))
        board[2][4] = board[2][4].copy(gem = Gem(203, GemType.SAPPHIRE))
        board[3][3] = board[3][3].copy(gem = Gem(204, GemType.SAPPHIRE))
        board[4][3] = board[4][3].copy(gem = Gem(205, GemType.EMERALD))

        val res = engine.executeSwap(board, Position(2, 4), Position(2, 3))
        assertNotNull(res)
        val spawned = res!!.board[2][3].gem
        assertNotNull(spawned)
        assertEquals(SpecialGemType.STRIPED_HORIZONTAL, spawned!!.special)
    }

    @Test
    fun horizontalMatchFiveCreatesColorBlastGem() {
        val board = emptyStandardBoard()
        board[3][0] = board[3][0].copy(gem = Gem(300, GemType.EMERALD))
        board[3][1] = board[3][1].copy(gem = Gem(301, GemType.EMERALD))
        board[3][2] = board[3][2].copy(gem = Gem(302, GemType.TOPAZ))
        board[2][2] = board[2][2].copy(gem = Gem(303, GemType.EMERALD))
        board[3][3] = board[3][3].copy(gem = Gem(304, GemType.EMERALD))
        board[3][4] = board[3][4].copy(gem = Gem(305, GemType.EMERALD))
        board[3][5] = board[3][5].copy(gem = Gem(306, GemType.RUBY))

        val res = engine.executeSwap(board, Position(2, 2), Position(3, 2))
        assertNotNull(res)
        val spawned = res!!.board[3][2].gem
        assertNotNull(spawned)
        assertEquals(SpecialGemType.COLOR_BLAST, spawned!!.special)
    }

    @Test
    fun tShapeAndLShapeMatchesCreateBombGem() {
        // L-shape
        val boardL = emptyStandardBoard()
        boardL[2][2] = boardL[2][2].copy(gem = Gem(400, GemType.AMETHYST))
        boardL[2][3] = boardL[2][3].copy(gem = Gem(401, GemType.AMETHYST))
        boardL[2][4] = boardL[2][4].copy(gem = Gem(402, GemType.TOPAZ))
        boardL[1][4] = boardL[1][4].copy(gem = Gem(403, GemType.AMETHYST))
        boardL[3][4] = boardL[3][4].copy(gem = Gem(404, GemType.AMETHYST))
        boardL[4][4] = boardL[4][4].copy(gem = Gem(405, GemType.AMETHYST))

        val resL = engine.executeSwap(boardL, Position(1, 4), Position(2, 4))
        assertNotNull(resL)
        assertEquals(SpecialGemType.BOMB, resL!!.board[2][4].gem?.special)

        // T-shape
        val boardT = emptyStandardBoard()
        boardT[4][1] = boardT[4][1].copy(gem = Gem(410, GemType.RUBY))
        boardT[4][2] = boardT[4][2].copy(gem = Gem(411, GemType.RUBY))
        boardT[4][3] = boardT[4][3].copy(gem = Gem(412, GemType.SAPPHIRE))
        boardT[3][3] = boardT[3][3].copy(gem = Gem(413, GemType.RUBY))
        boardT[5][3] = boardT[5][3].copy(gem = Gem(414, GemType.RUBY))
        boardT[6][3] = boardT[6][3].copy(gem = Gem(415, GemType.RUBY))

        val resT = engine.executeSwap(boardT, Position(3, 3), Position(4, 3))
        assertNotNull(resT)
        assertEquals(SpecialGemType.BOMB, resT!!.board[4][3].gem?.special)
    }

    @Test
    fun allSevenSpecialCombinationsTriggerCorrectAreas() {
        // 1. Striped + Striped -> full row + col (15 cells)
        val b1 = emptyStandardBoard()
        b1[3][3] = b1[3][3].copy(gem = Gem(500, GemType.RUBY, SpecialGemType.STRIPED_HORIZONTAL))
        b1[3][4] = b1[3][4].copy(gem = Gem(501, GemType.SAPPHIRE, SpecialGemType.STRIPED_VERTICAL))
        val r1 = engine.executeSwap(b1, Position(3, 3), Position(3, 4))!!
        assertTrue(r1.clearedPositions.contains(Position(3, 0)))
        assertTrue(r1.clearedPositions.contains(Position(0, 4)))

        // 2. Striped + Bomb -> 3 rows + 3 cols
        val b2 = emptyStandardBoard()
        b2[4][4] = b2[4][4].copy(gem = Gem(502, GemType.RUBY, SpecialGemType.STRIPED_HORIZONTAL))
        b2[4][5] = b2[4][5].copy(gem = Gem(503, GemType.EMERALD, SpecialGemType.BOMB))
        val r2 = engine.executeSwap(b2, Position(4, 4), Position(4, 5))!!
        assertTrue(r2.clearedPositions.contains(Position(3, 0)))
        assertTrue(r2.clearedPositions.contains(Position(5, 7)))
        assertTrue(r2.clearedPositions.contains(Position(0, 6)))

        // 3. Bomb + Bomb -> 5x5 blast
        val b3 = emptyStandardBoard()
        b3[4][3] = b3[4][3].copy(gem = Gem(504, GemType.TOPAZ, SpecialGemType.BOMB))
        b3[4][4] = b3[4][4].copy(gem = Gem(505, GemType.AMETHYST, SpecialGemType.BOMB))
        val r3 = engine.executeSwap(b3, Position(4, 3), Position(4, 4))!!
        assertTrue(r3.clearedPositions.contains(Position(2, 2)))
        assertTrue(r3.clearedPositions.contains(Position(6, 6)))

        // 4. Color Blast + Striped
        val b4 = emptyStandardBoard()
        b4[2][2] = b4[2][2].copy(gem = Gem(506, GemType.RUBY, SpecialGemType.COLOR_BLAST))
        b4[2][3] = b4[2][3].copy(gem = Gem(507, GemType.SAPPHIRE, SpecialGemType.STRIPED_HORIZONTAL))
        val r4 = engine.executeSwap(b4, Position(2, 2), Position(2, 3))!!
        assertTrue(r4.clearedPositions.size > 12)

        // 5. Color Blast + Bomb
        val b5 = emptyStandardBoard()
        b5[2][2] = b5[2][2].copy(gem = Gem(508, GemType.RUBY, SpecialGemType.COLOR_BLAST))
        b5[2][3] = b5[2][3].copy(gem = Gem(509, GemType.EMERALD, SpecialGemType.BOMB))
        val r5 = engine.executeSwap(b5, Position(2, 2), Position(2, 3))!!
        assertTrue(r5.clearedPositions.size > 15)

        // 6. Rainbow + Rainbow -> clears entire board (64 cells)
        val b6 = emptyStandardBoard()
        b6[3][3] = b6[3][3].copy(gem = Gem(510, GemType.DIAMOND, SpecialGemType.RAINBOW))
        b6[3][4] = b6[3][4].copy(gem = Gem(511, GemType.DIAMOND, SpecialGemType.RAINBOW))
        val r6 = engine.executeSwap(b6, Position(3, 3), Position(3, 4))!!
        assertEquals(64, r6.clearedPositions.size)

        // 7. Rainbow + Striped
        val b7 = emptyStandardBoard()
        b7[1][1] = b7[1][1].copy(gem = Gem(512, GemType.DIAMOND, SpecialGemType.RAINBOW))
        b7[1][2] = b7[1][2].copy(gem = Gem(513, GemType.TOPAZ, SpecialGemType.STRIPED_VERTICAL))
        val r7 = engine.executeSwap(b7, Position(1, 1), Position(1, 2))!!
        assertTrue(r7.clearedPositions.size > 12)
    }

    @Test
    fun gravityCollectsDiamondsAndRefillsBoard() {
        val board = emptyStandardBoard()
        board[6][2] = board[6][2].copy(
            gem = Gem(600, GemType.DIAMOND, isCollectible = true)
        )
        board[7][2] = board[7][2].copy(gem = null)

        val (afterGravity, collected) = engine.applyGravityAndRefill(board)
        assertEquals(1, collected)
        for (r in 0 until BOARD_SIZE) {
            assertNotNull("Cell ($r,2) should be refilled", afterGravity[r][2].gem)
        }
    }

    @Test
    fun deadlockDetectedAndShuffledToValidMove() {
        // Construct a board with zero valid swaps
        val pattern = listOf(
            GemType.RUBY, GemType.SAPPHIRE, GemType.EMERALD, GemType.TOPAZ, GemType.AMETHYST
        )
        val deadlocked = Array(BOARD_SIZE) { r ->
            Array(BOARD_SIZE) { c ->
                BoardCell(
                    position = Position(r, c),
                    gem = Gem(engine.nextGemId(), pattern[(r * 2 + c) % pattern.size])
                )
            }
        }
        assertTrue(engine.isDeadlocked(deadlocked))

        val shuffled = engine.shuffleBoard(deadlocked)
        assertTrue("Shuffled board must have no initial matches", MatchDetector.findMatches(shuffled).isEmpty())
        assertFalse("Shuffled board must resolve deadlock", engine.isDeadlocked(shuffled))
    }

    @Test
    fun allBoostersBehaveCorrectly() {
        val board = emptyStandardBoard()
        board[2][2] = board[2][2].copy(obstacle = ObstacleType.STONE_BLOCKER, obstacleLayers = 1, gem = null)

        // Hammer breaks stone blocker
        val hammerRes = engine.applyBooster(board, BoosterType.HAMMER, Position(2, 2))!!
        assertEquals(ObstacleType.NONE, hammerRes.board[2][2].obstacle)
        assertEquals(1, hammerRes.stoneCleared)

        // Row clear clears all 8 cells in row
        val rowRes = engine.applyBooster(emptyStandardBoard(), BoosterType.ROW_CLEAR, Position(3, 4))!!
        assertEquals(8, rowRes.clearedPositions.size)

        // Column clear clears all 8 cells in col
        val colRes = engine.applyBooster(emptyStandardBoard(), BoosterType.COLUMN_CLEAR, Position(3, 4))!!
        assertEquals(8, colRes.clearedPositions.size)

        // Color clear clears all matching color gems
        val colorRes = engine.applyBooster(emptyStandardBoard(), BoosterType.COLOR_CLEAR, Position(0, 0))!!
        assertTrue(colorRes.clearedPositions.size >= 10)

        // Shuffle preserves playability
        val shuffleRes = engine.applyBooster(emptyStandardBoard(), BoosterType.SHUFFLE)!!
        assertFalse(engine.isDeadlocked(shuffleRes.board))
    }

    @Test
    fun starCalculationAndMoveBonusAreAccurate() {
        val level = LevelRepository.getLevel(1)
        assertEquals(1, engine.calculateStars(level.starThresholds.first, level))
        assertEquals(2, engine.calculateStars(level.starThresholds.second, level))
        assertEquals(3, engine.calculateStars(level.starThresholds.third, level))
        assertEquals(600, engine.calculateRemainingMovesBonus(5))
    }
}

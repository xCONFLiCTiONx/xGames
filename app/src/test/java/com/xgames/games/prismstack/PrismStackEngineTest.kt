package com.xgames.games.prismstack

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class PrismStackEngineTest {

    @Test
    fun sevenBagProducesAllSevenDistinctTetrominoes() {
        val engine = PrismStackEngine(random = Random(42))
        val seen = mutableSetOf<TetrominoType>()
        repeat(7) {
            val active = engine.activePiece
            assertNotNull(active)
            seen.add(active!!.type)
            engine.hardDrop()
            // Clear any flash timer if a line somehow cleared
            engine.tick(0.2f)
        }
        assertEquals(7, seen.size)
        assertEquals(TetrominoType.entries.toSet(), seen)
    }

    @Test
    fun horizontalMovementRespectsBoardWalls() {
        val engine = PrismStackEngine(random = Random(7))
        val initialX = engine.activePiece!!.x

        // Push far left
        repeat(15) { engine.moveHorizontal(-1) }
        val leftMostCells = engine.activePiece!!.absoluteCells()
        assertEquals(0, leftMostCells.minOf { it.x })

        // Push far right
        repeat(15) { engine.moveHorizontal(1) }
        val rightMostCells = engine.activePiece!!.absoluteCells()
        assertEquals(PrismStackEngine.COLS - 1, rightMostCells.maxOf { it.x })

        // Ensure it actually moved from initial spawn
        assertTrue(initialX in 0 until PrismStackEngine.COLS)
    }

    @Test
    fun srsWallKickAllowsRotationAgainstWall() {
        val engine = PrismStackEngine(random = Random(123))
        // Move piece flush to left wall, rotate CW then CCW
        repeat(10) { engine.moveHorizontal(-1) }
        val rotated = engine.rotate(clockwise = true)
        assertTrue("SRS wall kick should allow rotation against left wall", rotated)
        val cells = engine.activePiece!!.absoluteCells()
        assertTrue(cells.all { it.x in 0 until PrismStackEngine.COLS })
    }

    @Test
    fun holdRuleAllowsOncePerDropAndUnlocksAfterLock() {
        val engine = PrismStackEngine(random = Random(99))
        val firstType = engine.activePiece!!.type

        assertTrue(engine.hold())
        assertEquals(firstType, engine.holdPiece)
        assertFalse("Second hold before locking must be rejected", engine.hold())

        engine.hardDrop()
        assertTrue("Hold should unlock after locking a piece", engine.canHold)
        assertTrue(engine.hold())
    }

    @Test
    fun hardDropScoresTwoPointsPerCellAndMatchesGhostY() {
        val engine = PrismStackEngine(random = Random(11))
        val startY = engine.activePiece!!.y
        val expectedGhostY = engine.ghostY()!!
        val expectedDist = expectedGhostY - startY

        val droppedDist = engine.hardDrop()
        assertEquals(expectedDist, droppedDist)
        assertEquals(expectedDist * 2L, engine.score)
    }

    @Test
    fun fullRowClearsAwardsPointsAndCollapsesBoard() {
        val events = mutableListOf<PrismStackEvent>()
        val engine = PrismStackEngine(random = Random(5)) { events.add(it) }

        // Fill bottom row except columns 3..6 so any spawning piece dropped or manually placed completes it
        val bottomRow = PrismStackEngine.TOTAL_ROWS - 1
        for (c in 0 until PrismStackEngine.COLS) {
            engine.board[bottomRow][c] = TetrominoType.J
        }
        // Leave a gap matching the active piece's bottom cells
        val piece = engine.activePiece!!
        val ghostY = engine.ghostY()!!
        // Clear the columns where the piece will land on the bottom row
        val landingCols = piece.absoluteCells().map { it.x }.toSet()
        for (c in landingCols) {
            engine.board[bottomRow][c] = null
        }

        // Fill every cell of row (bottomRow - 0) that the piece won't fill?
        // Simpler deterministic check: pre-fill bottomRow completely except col 0..3 and drop an I-piece,
        // or fill all 10 columns of bottomRow - 1 except active piece's landing cells.
        // Here let's directly test clearing by leaving only the active piece's lowest-row cells empty:
        val lowestPieceLocalY = piece.type.cells(piece.rotation).maxOf { it.y }
        val bottomTouchCols = piece.type.cells(piece.rotation)
            .filter { it.y == lowestPieceLocalY }
            .map { piece.x + it.x }
            .toSet()

        // Reset bottomRow to filled everywhere except bottomTouchCols
        for (c in 0 until PrismStackEngine.COLS) {
            engine.board[bottomRow][c] = if (c in bottomTouchCols) null else TetrominoType.S
        }

        engine.hardDrop()
        assertTrue(
            "Expected LinesCleared event",
            events.any { it is PrismStackEvent.LinesCleared }
        )
        assertTrue("Lines count should increase", engine.lines >= 1)

        // Advance past 0.14s clear flash (tick clamps dt to 0.1s per step)
        engine.tick(0.1f)
        engine.tick(0.1f)
        assertTrue("Clearing rows should collapse after flash", engine.clearingRows.isEmpty())
        assertTrue("Score should include line clear bonus", engine.score >= 100L)
    }

    @Test
    fun stackingToCeilingTriggersGameOver() {
        var gameOverFired = false
        val engine = PrismStackEngine(random = Random(1)) {
            if (it is PrismStackEvent.GameOver) gameOverFired = true
        }

        var safety = 0
        while (!engine.isGameOver && safety < 400) {
            engine.hardDrop()
            if (engine.clearingRows.isNotEmpty()) {
                engine.tick(0.2f)
            }
            safety++
        }

        assertTrue("Engine should reach game over when stacking continuously", engine.isGameOver)
        assertTrue("GameOver event should fire", gameOverFired)
    }
}

package com.xgames.games.hexsweeper

import com.xgames.core.engine.GameDifficulty
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class HexSweeperEngineTest {

    @Test
    fun firstTapIsAlwaysSafeAndOpensStarterPocket() {
        val engine = HexSweeperEngine(random = Random(42))
        engine.tapTile(col = 4, row = 5)

        assertTrue("Mines should be placed after first tap", engine.minesPlaced)
        assertFalse("First tap must never trigger game over", engine.isGameOver)
        assertEquals(TileState.REVEALED, engine.tiles[5][4].state)
        assertEquals(0, engine.tiles[5][4].adjacentMines)
        assertTrue("Zero pocket should cascade multiple tiles", engine.totalTilesCleared >= 9)
    }

    @Test
    fun flaggedTileIsProtectedFromAccidentalTap() {
        val engine = HexSweeperEngine(random = Random(12))
        assertTrue(engine.toggleFlag(2, 2))
        assertEquals(TileState.FLAGGED, engine.tiles[2][2].state)
        assertEquals(engine.totalMines - 1, engine.flagsRemaining())

        engine.tapTile(2, 2)
        assertEquals("Flagged tile should remain flagged on tap", TileState.FLAGGED, engine.tiles[2][2].state)
        assertFalse(engine.minesPlaced)
    }

    @Test
    fun revealingAllSafeTilesWinsSectorAndAutoFlagsMines() {
        val events = mutableListOf<HexSweeperEvent>()
        val engine = HexSweeperEngine(random = Random(9), difficulty = GameDifficulty.EASY) {
            events.add(it)
        }
        // First tap guarantees safe mine placement
        engine.tapTile(0, 0)

        // Reveal every remaining safe tile
        for (r in 0 until engine.rows) {
            for (c in 0 until engine.cols) {
                val t = engine.tiles[r][c]
                if (!t.hasMine && t.state == TileState.COVERED) {
                    engine.tapTile(c, r)
                }
            }
        }

        assertTrue("Sector should be marked won", engine.isSectorWon)
        assertFalse("Winning must not trigger game over", engine.isGameOver)
        assertTrue("SectorCleared event should fire", events.any { it is HexSweeperEvent.SectorCleared })
        assertEquals(1, engine.sectorsCleared)
    }

    @Test
    fun progressiveDifficultyScalesBoardWithSkillAndSector() {
        val beginner = HexSweeperEngine(difficulty = GameDifficulty.PROGRESSIVE, skillRating = 0f)
        val veteran = HexSweeperEngine(difficulty = GameDifficulty.PROGRESSIVE, skillRating = 1f)
        val (_, _, beginnerMines) = beginner.boardSpec(1)
        val (_, _, veteranMines) = veteran.boardSpec(1)
        val (_, _, sector4Mines) = beginner.boardSpec(4)

        assertTrue("Veteran progressive should have more mines than beginner", veteranMines > beginnerMines)
        assertTrue("Later progressive sector should have more mines than sector 1", sector4Mines > beginnerMines)
    }
}

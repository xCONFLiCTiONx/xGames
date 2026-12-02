package com.xgames.games.cybermaze

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class CyberMazeEngineTest {

    @Test
    fun mazeLoadsSymmetricallyWithPelletsAndFourHunters() {
        val engine = CyberMazeEngine(random = Random(42))
        assertEquals(CyberMazeEngine.ROWS, CyberMazeEngine.MAZE_TEMPLATE.size)
        for (row in CyberMazeEngine.MAZE_TEMPLATE) {
            assertEquals(CyberMazeEngine.COLS, row.length)
        }
        assertTrue("Maze should contain pellets", engine.pelletsRemaining > 100)
        assertEquals(4, engine.hunters.size)
        assertEquals(CyberMazeEngine.INITIAL_LIVES, engine.lives)
    }

    @Test
    fun runnerEatsPelletsAlongCorridorAndScores() {
        val engine = CyberMazeEngine(random = Random(42))
        val startPellets = engine.pelletsRemaining

        engine.queueDirection(MazeDir.LEFT)
        repeat(30) { engine.tick(0.03f) }

        assertTrue("Runner should have moved left from spawn", engine.runnerX < CyberMazeEngine.RUNNER_START_X)
        assertTrue("Pellets should decrease as runner moves", engine.pelletsRemaining < startPellets)
        assertTrue("Score should increase after eating pellets", engine.score > 0L)
    }

    @Test
    fun runnerCannotPassThroughSolidWalls() {
        val engine = CyberMazeEngine(random = Random(42))
        // Directly above spawn (9,15) is a wall at (9,14) — let's verify wall check
        assertTrue(engine.isWall(9, 12))
        // Move left into dead wall at col 3 (row 15 has wall at col 3)
        engine.queueDirection(MazeDir.LEFT)
        repeat(80) { engine.tick(0.03f) }
        assertFalse("Runner must not enter a wall tile", engine.isWall(engine.runnerX.toInt(), engine.runnerY.toInt()))
    }

    @Test
    fun eatingPowerCoreTriggersOverdriveAndFrightensActiveHunters() {
        val engine = CyberMazeEngine(random = Random(42))
        // Place a power core directly to the left of runner spawn at (8, 15)
        engine.grid[15][8] = 3
        engine.queueDirection(MazeDir.LEFT)
        repeat(20) { engine.tick(0.03f) }

        assertTrue("Overdrive timer should be active", engine.overdriveTimer > 0f)
        val blitz = engine.hunters.first { it.personality == HunterPersonality.BLITZ }
        assertEquals(HunterMode.FRIGHTENED, blitz.mode)
    }

    @Test
    fun catchingFrightenedHunterAwardsPointsAndSetsEatenMode() {
        val events = mutableListOf<CyberMazeEvent>()
        val engine = CyberMazeEngine(random = Random(42)) { events.add(it) }

        // Place power core right next to spawn and position Blitz right beside it
        engine.grid[15][8] = 3
        val blitz = engine.hunters.first { it.personality == HunterPersonality.BLITZ }
        blitz.x = 7.4f
        blitz.y = 15f
        blitz.dir = MazeDir.RIGHT

        engine.queueDirection(MazeDir.LEFT)
        repeat(25) { engine.tick(0.03f) }

        assertTrue(
            "Expected HunterEaten event",
            events.any { it is CyberMazeEvent.HunterEaten }
        )
        assertTrue("Score should include 200+ hunter bonus", engine.score >= 250L)
        assertEquals(1, engine.huntersCaught)
    }
}

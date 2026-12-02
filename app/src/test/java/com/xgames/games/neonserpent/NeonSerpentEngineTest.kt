package com.xgames.games.neonserpent

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class NeonSerpentEngineTest {

    @Test
    fun initialStateHasCorrectLengthAndFreeFood() {
        val engine = NeonSerpentEngine(random = Random(42))
        assertEquals(NeonSerpentEngine.INITIAL_LENGTH, engine.segments.size)
        assertFalse("Food must not spawn on serpent body", engine.food in engine.segments)
        assertFalse(engine.hasStarted)
    }

    @Test
    fun oppositeDirectionTurnIsRejected() {
        val engine = NeonSerpentEngine(random = Random(42))
        // Starts facing RIGHT, so LEFT must be rejected
        assertFalse(engine.queueDirection(SerpentDirection.LEFT))
        assertTrue(engine.queueDirection(SerpentDirection.UP))
        assertTrue(engine.hasStarted)
    }

    @Test
    fun twoStepTurnBufferExecutesRapidCornersCleanly() {
        val engine = NeonSerpentEngine(random = Random(42))
        // Facing RIGHT -> queue UP then LEFT within the same tick
        assertTrue(engine.queueDirection(SerpentDirection.UP))
        assertTrue(engine.queueDirection(SerpentDirection.LEFT))

        val startHead = engine.segments.first()
        engine.advanceStep()
        assertEquals(SerpentDirection.UP, engine.direction)
        assertEquals(GridPoint(startHead.x, startHead.y - 1), engine.segments.first())

        engine.advanceStep()
        assertEquals(SerpentDirection.LEFT, engine.direction)
        assertEquals(GridPoint(startHead.x - 1, startHead.y - 1), engine.segments.first())
    }

    @Test
    fun hittingWallTriggersGameOver() {
        var gameOver = false
        val engine = NeonSerpentEngine(cols = 10, rows = 10, random = Random(1)) {
            if (it is NeonSerpentEvent.GameOver) gameOver = true
        }
        engine.queueDirection(SerpentDirection.UP)

        var safety = 0
        while (!engine.isGameOver && safety < 25) {
            engine.advanceStep()
            safety++
        }

        assertTrue("Serpent should crash into top wall", engine.isGameOver)
        assertTrue("GameOver event should fire", gameOver)
    }

    @Test
    fun eatingFoodGrowsSerpentAndScoresPoints() {
        val events = mutableListOf<NeonSerpentEvent>()
        val engine = NeonSerpentEngine(cols = 12, rows = 12, random = Random(7)) {
            events.add(it)
        }
        val initialLen = engine.segments.size

        // Steer directly to the food deterministically
        engine.queueDirection(SerpentDirection.UP)
        // Manually step along food coordinates by navigating column then row
        var safety = 0
        while (engine.orbsEaten == 0 && !engine.isGameOver && safety < 60) {
            val head = engine.segments.first()
            val target = engine.food
            val desired = when {
                head.x < target.x && engine.direction != SerpentDirection.LEFT -> SerpentDirection.RIGHT
                head.x > target.x && engine.direction != SerpentDirection.RIGHT -> SerpentDirection.LEFT
                head.y < target.y && engine.direction != SerpentDirection.UP -> SerpentDirection.DOWN
                head.y > target.y && engine.direction != SerpentDirection.DOWN -> SerpentDirection.UP
                else -> null
            }
            if (desired != null) engine.queueDirection(desired)
            engine.advanceStep()
            safety++
        }

        assertTrue("Expected serpent to eat at least one orb", engine.orbsEaten >= 1)
        assertTrue("Expected AteOrb event", events.any { it is NeonSerpentEvent.AteOrb })
        assertTrue("Score should be >= 100", engine.score >= 100L)

        // Advance one more step so pendingGrowth materializes into segments
        engine.advanceStep()
        assertEquals(initialLen + engine.orbsEaten, engine.segments.size)
    }
}

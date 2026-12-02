package com.xgames.games.prismbreaker

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class PrismBreakerEngineTest {

    @Test
    fun initialStateHasBricksDockedBallAndThreeLives() {
        val engine = PrismBreakerEngine(random = Random(42))
        assertTrue("Stage 1 should spawn bricks", engine.bricks.isNotEmpty())
        assertEquals(PrismBreakerEngine.INITIAL_LIVES, engine.lives)
        assertTrue("Ball should start docked on paddle", engine.hasDockedBall())
        assertEquals(1, engine.stage)
    }

    @Test
    fun launchingDockedBallSendsItUpward() {
        val engine = PrismBreakerEngine(random = Random(42))
        assertTrue(engine.launchDockedBalls())
        assertFalse(engine.hasDockedBall())
        val ball = engine.balls.first()
        assertTrue("Launched ball must travel upward (vy < 0)", ball.vy < 0f)
    }

    @Test
    fun paddleClampsWithinArenaBounds() {
        val engine = PrismBreakerEngine(random = Random(42))
        engine.setPaddleCenter(-50f)
        assertTrue(engine.paddleX - engine.paddleWidth * 0.5f >= 0f)

        engine.setPaddleCenter(500f)
        assertTrue(engine.paddleX + engine.paddleWidth * 0.5f <= PrismBreakerEngine.WORLD_W)
    }

    @Test
    fun ballDestroysBrickAndAdvancesStageWhenLastBrickCleared() {
        val events = mutableListOf<PrismBreakerEvent>()
        val engine = PrismBreakerEngine(random = Random(12)) { events.add(it) }

        // Keep only one 1-HP brick directly above center and launch ball straight up into it
        val target = engine.bricks.first { it.hp == 1 }
        engine.bricks.clear()
        engine.bricks.add(target)

        engine.setPaddleCenter(target.x + target.width * 0.5f)
        engine.launchDockedBalls()
        // Aim straight up at the target brick
        engine.balls.first().vx = 0f
        engine.balls.first().vy = -12f

        repeat(60) {
            engine.tick(0.03f)
        }

        assertTrue("Expected BrickHit event", events.any { it is PrismBreakerEvent.BrickHit })
        assertTrue("Expected StageCleared event", events.any { it is PrismBreakerEvent.StageCleared })
        assertEquals(2, engine.stage)
        assertTrue("Stage 2 should rebuild bricks", engine.bricks.isNotEmpty())
        assertTrue("Score should increase after breaking brick", engine.score > 0L)
    }

    @Test
    fun drainingAllThreeLivesTriggersGameOver() {
        var gameOver = false
        val engine = PrismBreakerEngine(random = Random(5)) {
            if (it is PrismBreakerEvent.GameOver) gameOver = true
        }

        repeat(PrismBreakerEngine.INITIAL_LIVES) {
            engine.launchDockedBalls()
            val ball = engine.balls.first()
            // Send ball straight down past the drain
            ball.x = 0.5f
            ball.y = PrismBreakerEngine.WORLD_H - 0.1f
            ball.vx = 0f
            ball.vy = 10f
            engine.setPaddleCenter(PrismBreakerEngine.WORLD_W - 1.5f)
            repeat(15) { engine.tick(0.03f) }
        }

        assertEquals(0, engine.lives)
        assertTrue("Engine should reach Game Over after losing all lives", engine.isGameOver)
        assertTrue("GameOver event should fire", gameOver)
    }
}

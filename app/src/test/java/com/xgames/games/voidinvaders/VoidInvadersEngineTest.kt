package com.xgames.games.voidinvaders

import com.xgames.core.engine.GameDifficulty
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class VoidInvadersEngineTest {

    @Test
    fun initialWaveSpawnsFullFormationAndShields() {
        val engine = VoidInvadersEngine(random = Random(42))
        assertEquals(VoidInvadersEngine.FORMATION_ROWS * VoidInvadersEngine.FORMATION_COLS, engine.invaders.size)
        assertTrue("Shield bunkers should be constructed", engine.shields.isNotEmpty())
        assertEquals(VoidInvadersEngine.INITIAL_LIVES, engine.lives)
        assertEquals(1, engine.wave)
    }

    @Test
    fun playerBoltDestroysInvaderAndAwardsPoints() {
        val events = mutableListOf<VoidInvadersEvent>()
        val engine = VoidInvadersEngine(random = Random(7)) { events.add(it) }
        engine.autoFire = false
        engine.shields.clear() // Clear shields for clean direct shot test

        val target = engine.invaders.last { it.alive }
        engine.setPlayerX(target.x)
        assertTrue(engine.firePlayerBolt())

        repeat(60) { engine.tick(0.025f) }

        assertTrue("Expected InvaderDestroyed event", events.any { it is VoidInvadersEvent.InvaderDestroyed })
        assertTrue("Score should increase after destroying invader", engine.score > 0L)
        assertTrue("Total destroyed should be >= 1", engine.totalDestroyed >= 1)
    }

    @Test
    fun clearingAllInvadersAdvancesToNextWave() {
        val events = mutableListOf<VoidInvadersEvent>()
        val engine = VoidInvadersEngine(random = Random(3)) { events.add(it) }
        engine.autoFire = false
        engine.invaders.forEach { it.alive = false }

        engine.tick(0.03f)

        assertEquals(2, engine.wave)
        assertTrue("Expected WaveCleared event", events.any { it is VoidInvadersEvent.WaveCleared })
        assertEquals(VoidInvadersEngine.FORMATION_ROWS * VoidInvadersEngine.FORMATION_COLS, engine.invaders.count { it.alive })
    }

    @Test
    fun progressiveDifficultyStartsEasierThanHardAndScalesWithSkill() {
        val beginner = VoidInvadersEngine(difficulty = GameDifficulty.PROGRESSIVE, skillRating = 0f)
        val veteran = VoidInvadersEngine(difficulty = GameDifficulty.PROGRESSIVE, skillRating = 1f)
        val hard = VoidInvadersEngine(difficulty = GameDifficulty.HARD)

        assertTrue(
            "Beginner progressive march speed should be slower than veteran",
            beginner.baseMarchSpeed(1) < veteran.baseMarchSpeed(1)
        )
        assertTrue(
            "Beginner progressive march speed should be slower than Hard",
            beginner.baseMarchSpeed(1) < hard.baseMarchSpeed(1)
        )
        assertTrue(
            "Beginner progressive enemy fire interval should be more forgiving than Hard",
            beginner.enemyFireInterval(1) > hard.enemyFireInterval(1)
        )
    }
}

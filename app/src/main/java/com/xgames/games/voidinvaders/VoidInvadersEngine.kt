package com.xgames.games.voidinvaders

import androidx.compose.ui.graphics.Color
import com.xgames.core.engine.GameDifficulty
import com.xgames.core.theme.XColors
import kotlin.math.abs
import kotlin.random.Random

enum class InvaderTier(val points: Long, val color: Color, val highlight: Color) {
    COMMANDER(30L, XColors.NeonViolet, Color(0xFFE9D5FF)),
    SENTINEL(20L, XColors.NeonRose, Color(0xFFFECDD3)),
    SCOUT(10L, XColors.NeonCyan, Color(0xFFA5F3FC))
}

data class Invader(
    val id: Int,
    val row: Int,
    val col: Int,
    val tier: InvaderTier,
    var x: Float,
    var y: Float,
    var alive: Boolean = true
)

data class ShieldCell(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    var hp: Int = 2
)

data class PlasmaBolt(
    var x: Float,
    var y: Float,
    val vy: Float,
    val isPlayer: Boolean,
    val color: Color
)

data class MysterySaucer(
    var x: Float,
    val y: Float,
    val vx: Float,
    val bonusPoints: Long
)

sealed interface VoidInvadersEvent {
    data object PlayerFired : VoidInvadersEvent
    data class InvaderDestroyed(val invader: Invader, val points: Long) : VoidInvadersEvent
    data class SaucerDestroyed(val x: Float, val y: Float, val points: Long) : VoidInvadersEvent
    data class ShieldDamaged(val x: Float, val y: Float) : VoidInvadersEvent
    data class PlayerHit(val x: Float, val y: Float, val remainingLives: Int) : VoidInvadersEvent
    data class WaveCleared(val nextWave: Int) : VoidInvadersEvent
    data class GameOver(val finalScore: Long, val wave: Int, val invadersDestroyed: Int) : VoidInvadersEvent
}

/**
 * Pure 2D engine for VOID INVADERS (Classic Space Invaders reimagined).
 * Playfield space: [0..WORLD_W] x [0..WORLD_H] (10 x 16 units).
 * Uses Progressive Difficulty (starts easy, ramps gently with wave & per-game skill).
 */
class VoidInvadersEngine(
    private val random: Random = Random.Default,
    var difficulty: GameDifficulty = GameDifficulty.PROGRESSIVE,
    var skillRating: Float = 0f,
    private val onEvent: (VoidInvadersEvent) -> Unit = {}
) {
    companion object {
        const val WORLD_W = 10.0f
        const val WORLD_H = 16.0f
        const val PLAYER_Y = 14.35f
        const val PLAYER_HALF_W = 0.56f
        const val INVADER_HALF_W = 0.34f
        const val INVADER_HALF_H = 0.25f
        const val DEFENSE_LINE_Y = 13.55f
        const val INITIAL_LIVES = 3
        const val FORMATION_ROWS = 5
        const val FORMATION_COLS = 8
    }

    val invaders = mutableListOf<Invader>()
    val shields = mutableListOf<ShieldCell>()
    val bolts = mutableListOf<PlasmaBolt>()
    var saucer: MysterySaucer? = null
        private set

    var playerX: Float = WORLD_W * 0.5f
        private set
    var playerInvulnTimer: Float = 0f
        private set
    var autoFire: Boolean = true

    var score: Long = 0L
        private set
    var wave: Int = 1
        private set
    var lives: Int = INITIAL_LIVES
        private set
    var totalDestroyed: Int = 0
        private set

    var isGameOver: Boolean = false
        private set
    var isPaused: Boolean = false
        private set

    private var formationDir: Float = 1f
    private var fireCooldown: Float = 0f
    private var enemyFireTimer: Float = 1.4f
    private var saucerTimer: Float = 11f
    private var nextId = 1

    init {
        reset()
    }

    fun reset() {
        score = 0L
        wave = 1
        lives = INITIAL_LIVES
        totalDestroyed = 0
        playerX = WORLD_W * 0.5f
        playerInvulnTimer = 0f
        isGameOver = false
        isPaused = false
        fireCooldown = 0f
        saucer = null
        saucerTimer = 10f
        bolts.clear()
        buildShields()
        buildWave(wave)
    }

    fun setPaused(paused: Boolean) {
        if (!isGameOver) isPaused = paused
    }

    fun movePlayerBy(deltaWorldX: Float) {
        if (isGameOver || isPaused) return
        playerX = (playerX + deltaWorldX).coerceIn(PLAYER_HALF_W + 0.18f, WORLD_W - PLAYER_HALF_W - 0.18f)
    }

    fun setPlayerX(worldX: Float) {
        if (isGameOver || isPaused) return
        playerX = worldX.coerceIn(PLAYER_HALF_W + 0.18f, WORLD_W - PLAYER_HALF_W - 0.18f)
    }

    fun firePlayerBolt(): Boolean {
        if (isGameOver || isPaused || fireCooldown > 0f) return false
        val activePlayerBolts = bolts.count { it.isPlayer }
        if (activePlayerBolts >= 2) return false

        bolts.add(
            PlasmaBolt(
                x = playerX,
                y = PLAYER_Y - 0.42f,
                vy = -14.5f,
                isPlayer = true,
                color = XColors.AccentBright
            )
        )
        fireCooldown = playerFireCooldown()
        onEvent(VoidInvadersEvent.PlayerFired)
        return true
    }

    fun tick(dtSeconds: Float) {
        if (isGameOver || isPaused) return
        val dt = dtSeconds.coerceIn(0f, 0.05f)

        fireCooldown = (fireCooldown - dt).coerceAtLeast(0f)
        playerInvulnTimer = (playerInvulnTimer - dt).coerceAtLeast(0f)

        if (autoFire && fireCooldown <= 0f) {
            firePlayerBolt()
        }

        updateFormation(dt)
        updateSaucer(dt)
        updateEnemyFiring(dt)
        updateBolts(dt)
    }

    private fun updateFormation(dt: Float) {
        val alive = invaders.filter { it.alive }
        if (alive.isEmpty()) {
            wave++
            score += 250L
            bolts.clear()
            saucer = null
            if (wave % 2 == 1) buildShields() // Refresh shields every 2 waves
            buildWave(wave)
            onEvent(VoidInvadersEvent.WaveCleared(wave))
            return
        }

        // Classic Space Invaders acceleration as fewer invaders remain
        val destroyedRatio = 1f - (alive.size.toFloat() / (FORMATION_ROWS * FORMATION_COLS))
        val speed = baseMarchSpeed(wave) * (1f + destroyedRatio * 1.45f)

        var hitEdge = false
        for (inv in alive) {
            inv.x += formationDir * speed * dt
            if (formationDir > 0f && inv.x + INVADER_HALF_W >= WORLD_W - 0.25f) hitEdge = true
            if (formationDir < 0f && inv.x - INVADER_HALF_W <= 0.25f) hitEdge = true
        }

        if (hitEdge) {
            formationDir = -formationDir
            val dropStep = when (difficulty) {
                GameDifficulty.EASY -> 0.30f
                GameDifficulty.PROGRESSIVE -> 0.34f
                GameDifficulty.NORMAL -> 0.40f
                GameDifficulty.HARD -> 0.46f
            }
            for (inv in alive) {
                inv.y += dropStep
                // Keep strictly inside bounds after bounce
                inv.x = inv.x.coerceIn(0.26f + INVADER_HALF_W, WORLD_W - 0.26f - INVADER_HALF_W)
            }
        }

        // Check breach of defense line
        if (alive.any { it.y + INVADER_HALF_H >= DEFENSE_LINE_Y }) {
            lives = 0
            isGameOver = true
            onEvent(VoidInvadersEvent.GameOver(score, wave, totalDestroyed))
        }
    }

    private fun updateSaucer(dt: Float) {
        val current = saucer
        if (current == null) {
            saucerTimer -= dt
            if (saucerTimer <= 0f) {
                val fromLeft = random.nextBoolean()
                val bonus = listOf(150L, 200L, 250L, 300L)[random.nextInt(4)]
                saucer = MysterySaucer(
                    x = if (fromLeft) -0.6f else WORLD_W + 0.6f,
                    y = 1.05f,
                    vx = if (fromLeft) 2.5f else -2.5f,
                    bonusPoints = bonus
                )
                saucerTimer = 14f + random.nextFloat() * 6f
            }
        } else {
            current.x += current.vx * dt
            if (current.x < -1.2f || current.x > WORLD_W + 1.2f) {
                saucer = null
            }
        }
    }

    private fun updateEnemyFiring(dt: Float) {
        enemyFireTimer -= dt
        if (enemyFireTimer > 0f) return

        val maxEnemyBolts = when (difficulty) {
            GameDifficulty.EASY -> 2
            GameDifficulty.PROGRESSIVE -> if (wave <= 2 && skillRating < 0.5f) 2 else 3
            GameDifficulty.NORMAL -> 3
            GameDifficulty.HARD -> 4
        }
        val currentEnemyBolts = bolts.count { !it.isPlayer }
        if (currentEnemyBolts < maxEnemyBolts) {
            // Classic rule: only bottom-most alive invader in each column fires
            val bottomShooters = invaders
                .filter { it.alive }
                .groupBy { it.col }
                .values
                .mapNotNull { colList -> colList.maxByOrNull { it.row } }

            if (bottomShooters.isNotEmpty()) {
                val shooter = bottomShooters[random.nextInt(bottomShooters.size)]
                bolts.add(
                    PlasmaBolt(
                        x = shooter.x,
                        y = shooter.y + INVADER_HALF_H + 0.1f,
                        vy = enemyBoltSpeed(wave),
                        isPlayer = false,
                        color = shooter.tier.color
                    )
                )
            }
        }
        enemyFireTimer = enemyFireInterval(wave) * (0.75f + random.nextFloat() * 0.5f)
    }

    private fun updateBolts(dt: Float) {
        val iter = bolts.iterator()
        while (iter.hasNext()) {
            val bolt = iter.next()
            bolt.y += bolt.vy * dt

            if (bolt.y < 0f || bolt.y > WORLD_H) {
                iter.remove()
                continue
            }

            // 1. Check shield bunker hits
            val hitShield = shields.firstOrNull { s ->
                s.hp > 0 &&
                    bolt.x >= s.x && bolt.x <= s.x + s.width &&
                    bolt.y >= s.y && bolt.y <= s.y + s.height
            }
            if (hitShield != null) {
                hitShield.hp--
                onEvent(VoidInvadersEvent.ShieldDamaged(bolt.x, bolt.y))
                iter.remove()
                continue
            }

            if (bolt.isPlayer) {
                // 2. Check Mystery Saucer hit
                val s = saucer
                if (s != null && abs(bolt.x - s.x) <= 0.65f && abs(bolt.y - s.y) <= 0.34f) {
                    score += s.bonusPoints
                    onEvent(VoidInvadersEvent.SaucerDestroyed(s.x, s.y, s.bonusPoints))
                    saucer = null
                    iter.remove()
                    continue
                }

                // 3. Check Invader hit
                val hitInv = invaders.firstOrNull { inv ->
                    inv.alive &&
                        abs(bolt.x - inv.x) <= INVADER_HALF_W + 0.08f &&
                        abs(bolt.y - inv.y) <= INVADER_HALF_H + 0.12f
                }
                if (hitInv != null) {
                    hitInv.alive = false
                    totalDestroyed++
                    val pts = hitInv.tier.points * wave.coerceAtMost(3)
                    score += pts
                    onEvent(VoidInvadersEvent.InvaderDestroyed(hitInv, pts))
                    iter.remove()
                    continue
                }
            } else {
                // 4. Enemy bolt hitting player ship
                if (playerInvulnTimer <= 0f &&
                    abs(bolt.x - playerX) <= PLAYER_HALF_W * 0.85f &&
                    abs(bolt.y - PLAYER_Y) <= 0.36f
                ) {
                    iter.remove()
                    lives--
                    playerInvulnTimer = 1.8f
                    if (lives <= 0) {
                        isGameOver = true
                        onEvent(VoidInvadersEvent.GameOver(score, wave, totalDestroyed))
                    } else {
                        onEvent(VoidInvadersEvent.PlayerHit(playerX, PLAYER_Y, lives))
                    }
                    continue
                }
            }
        }
    }

    private fun buildWave(waveNum: Int) {
        invaders.clear()
        formationDir = 1f
        val startX = 1.25f
        val spacingX = 1.05f
        val startY = (2.10f + ((waveNum - 1) % 3) * 0.35f).coerceAtMost(3.1f)
        val spacingY = 0.86f

        for (r in 0 until FORMATION_ROWS) {
            val tier = when (r) {
                0 -> InvaderTier.COMMANDER
                1, 2 -> InvaderTier.SENTINEL
                else -> InvaderTier.SCOUT
            }
            for (c in 0 until FORMATION_COLS) {
                invaders.add(
                    Invader(
                        id = nextId++,
                        row = r,
                        col = c,
                        tier = tier,
                        x = startX + c * spacingX,
                        y = startY + r * spacingY,
                        alive = true
                    )
                )
            }
        }
        enemyFireTimer = enemyFireInterval(waveNum)
    }

    private fun buildShields() {
        shields.clear()
        val bunkerCenters = listOf(1.65f, 3.88f, 6.12f, 8.35f)
        val cellW = 0.28f
        val cellH = 0.24f
        val baseY = 12.15f

        for (cx in bunkerCenters) {
            val left = cx - (cellW * 5f) * 0.5f
            for (r in 0..2) {
                for (c in 0..4) {
                    // Arch cutout in bottom center & beveled top corners
                    if (r == 0 && (c == 0 || c == 4)) continue
                    if (r == 2 && c == 2) continue
                    shields.add(
                        ShieldCell(
                            x = left + c * cellW,
                            y = baseY + r * cellH,
                            width = cellW - 0.02f,
                            height = cellH - 0.02f,
                            hp = 2
                        )
                    )
                }
            }
        }
    }

    private fun playerFireCooldown(): Float = when (difficulty) {
        GameDifficulty.EASY -> 0.28f
        GameDifficulty.PROGRESSIVE -> 0.31f
        GameDifficulty.NORMAL -> 0.34f
        GameDifficulty.HARD -> 0.38f
    }

    fun baseMarchSpeed(waveNum: Int): Float = when (difficulty) {
        GameDifficulty.PROGRESSIVE ->
            (0.72f + skillRating * 0.28f + (waveNum - 1) * 0.14f).coerceAtMost(2.1f)
        GameDifficulty.EASY ->
            (0.62f + (waveNum - 1) * 0.10f).coerceAtMost(1.35f)
        GameDifficulty.NORMAL ->
            (1.00f + (waveNum - 1) * 0.18f).coerceAtMost(2.3f)
        GameDifficulty.HARD ->
            (1.32f + (waveNum - 1) * 0.22f).coerceAtMost(2.8f)
    }

    fun enemyFireInterval(waveNum: Int): Float = when (difficulty) {
        GameDifficulty.PROGRESSIVE ->
            (1.55f - skillRating * 0.30f - (waveNum - 1) * 0.11f).coerceAtLeast(0.48f)
        GameDifficulty.EASY ->
            (1.75f - (waveNum - 1) * 0.08f).coerceAtLeast(0.85f)
        GameDifficulty.NORMAL ->
            (1.15f - (waveNum - 1) * 0.10f).coerceAtLeast(0.42f)
        GameDifficulty.HARD ->
            (0.82f - (waveNum - 1) * 0.08f).coerceAtLeast(0.30f)
    }

    fun enemyBoltSpeed(waveNum: Int): Float = when (difficulty) {
        GameDifficulty.PROGRESSIVE ->
            (5.4f + skillRating * 0.9f + (waveNum - 1) * 0.35f).coerceAtMost(9.2f)
        GameDifficulty.EASY ->
            (4.8f + (waveNum - 1) * 0.25f).coerceAtMost(7.2f)
        GameDifficulty.NORMAL ->
            (6.6f + (waveNum - 1) * 0.45f).coerceAtMost(9.8f)
        GameDifficulty.HARD ->
            (8.0f + (waveNum - 1) * 0.55f).coerceAtMost(11.4f)
    }
}

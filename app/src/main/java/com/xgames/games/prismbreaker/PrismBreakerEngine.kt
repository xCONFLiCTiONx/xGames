package com.xgames.games.prismbreaker

import androidx.compose.ui.graphics.Color
import com.xgames.core.engine.GameDifficulty
import com.xgames.core.theme.XColors
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

enum class PowerUpType(val label: String, val color: Color) {
    MULTI_BALL("MULTI x3", XColors.NeonCyan),
    WIDE_PADDLE("WIDE", XColors.NeonEmerald),
    FIREBALL("PLASMA", XColors.Accent),
    EXTRA_LIFE("+1 LIFE", XColors.NeonRose)
}

data class Brick(
    val id: Int,
    val col: Int,
    val row: Int,
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    var hp: Int,
    val maxHp: Int,
    val color: Color,
    val highlightColor: Color,
    var hitFlash: Float = 0f
)

data class TrailPoint(val x: Float, val y: Float)

data class PlasmaBall(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val radius: Float = 0.22f,
    var isDocked: Boolean = false,
    val trail: ArrayDeque<TrailPoint> = ArrayDeque(14)
)

data class PowerUpCapsule(
    val type: PowerUpType,
    var x: Float,
    var y: Float,
    val vy: Float = 3.6f,
    val radius: Float = 0.30f
)

sealed interface PrismBreakerEvent {
    data object Launched : PrismBreakerEvent
    data class PaddleBounce(val x: Float, val y: Float) : PrismBreakerEvent
    data object WallBounce : PrismBreakerEvent
    data class BrickHit(val brick: Brick, val destroyed: Boolean, val points: Long, val combo: Int) : PrismBreakerEvent
    data class PowerUpCollected(val type: PowerUpType, val x: Float, val y: Float) : PrismBreakerEvent
    data class LifeLost(val remainingLives: Int, val x: Float) : PrismBreakerEvent
    data class StageCleared(val nextStage: Int) : PrismBreakerEvent
    data class GameOver(val finalScore: Long, val stage: Int, val bricksBroken: Int, val maxCombo: Int) : PrismBreakerEvent
}

/**
 * Pure, sub-stepped 2D physics engine for PRISM BREAKER (Classic Breakout reimagined).
 * Playfield coordinate space: [0..WORLD_W] x [0..WORLD_H] (10 x 16 units).
 */
class PrismBreakerEngine(
    private val random: Random = Random.Default,
    var difficulty: GameDifficulty = GameDifficulty.PROGRESSIVE,
    var skillRating: Float = 0f,
    private val onEvent: (PrismBreakerEvent) -> Unit = {}
) {
    companion object {
        const val WORLD_W = 10.0f
        const val WORLD_H = 16.0f
        const val PADDLE_Y = 14.35f
        const val PADDLE_HEIGHT = 0.36f
        const val BASE_PADDLE_W = 2.25f
        const val WIDE_PADDLE_W = 3.25f
        const val BALL_RADIUS = 0.22f
        const val INITIAL_LIVES = 3
        const val MAX_LIVES = 5
    }

    val bricks = mutableListOf<Brick>()
    val balls = mutableListOf<PlasmaBall>()
    val capsules = mutableListOf<PowerUpCapsule>()

    var paddleX: Float = WORLD_W * 0.5f
        private set
    var paddleWidth: Float = BASE_PADDLE_W
        private set
    var paddleFlash: Float = 0f
        private set

    var score: Long = 0L
        private set
    var stage: Int = 1
        private set
    var lives: Int = INITIAL_LIVES
        private set
    var bricksBroken: Int = 0
        private set
    var combo: Int = 0
        private set
    var maxCombo: Int = 0
        private set

    var wideTimer: Float = 0f
        private set
    var fireballTimer: Float = 0f
        private set

    var isGameOver: Boolean = false
        private set
    var isPaused: Boolean = false
        private set

    private var nextBrickId = 1

    init {
        reset()
    }

    fun reset() {
        score = 0L
        stage = 1
        lives = INITIAL_LIVES
        bricksBroken = 0
        combo = 0
        maxCombo = 0
        wideTimer = 0f
        fireballTimer = 0f
        paddleX = WORLD_W * 0.5f
        paddleWidth = BASE_PADDLE_W
        paddleFlash = 0f
        isGameOver = false
        isPaused = false
        capsules.clear()
        buildStage(stage)
        spawnDockedBall()
    }

    fun setPaused(paused: Boolean) {
        if (!isGameOver) isPaused = paused
    }

    fun hasDockedBall(): Boolean = balls.any { it.isDocked }

    fun setPaddleCenter(worldX: Float) {
        if (isGameOver || isPaused) return
        val half = paddleWidth * 0.5f
        paddleX = worldX.coerceIn(half + 0.12f, WORLD_W - half - 0.12f)
        for (b in balls) {
            if (b.isDocked) {
                b.x = paddleX
                b.y = PADDLE_Y - PADDLE_HEIGHT * 0.5f - b.radius - 0.04f
            }
        }
    }

    fun movePaddleBy(deltaWorldX: Float) {
        setPaddleCenter(paddleX + deltaWorldX)
    }

    fun launchDockedBalls(): Boolean {
        if (isGameOver || isPaused) return false
        var launchedAny = false
        val speed = baseBallSpeed(stage)
        for (b in balls) {
            if (b.isDocked) {
                b.isDocked = false
                // Slight angled launch so it never starts straight vertical
                val angleDeg = -90f + (random.nextFloat() * 32f - 16f)
                val rad = Math.toRadians(angleDeg.toDouble())
                b.vx = (cos(rad) * speed).toFloat()
                b.vy = (sin(rad) * speed).toFloat()
                launchedAny = true
            }
        }
        if (launchedAny) {
            onEvent(PrismBreakerEvent.Launched)
        }
        return launchedAny
    }

    fun tick(dtSeconds: Float) {
        if (isGameOver || isPaused) return
        val dt = dtSeconds.coerceIn(0f, 0.05f)

        // Timers
        paddleFlash = (paddleFlash - dt * 3.8f).coerceAtLeast(0f)
        if (wideTimer > 0f) {
            wideTimer = (wideTimer - dt).coerceAtLeast(0f)
        }
        val targetWidth = if (wideTimer > 0f) WIDE_PADDLE_W else effectiveBasePaddleWidth()
        paddleWidth += (targetWidth - paddleWidth) * (dt * 10f).coerceAtMost(1f)
        setPaddleCenter(paddleX) // Re-clamp if width expanded near wall

        if (fireballTimer > 0f) {
            fireballTimer = (fireballTimer - dt).coerceAtLeast(0f)
        }

        for (brick in bricks) {
            if (brick.hitFlash > 0f) {
                brick.hitFlash = (brick.hitFlash - dt * 4.5f).coerceAtLeast(0f)
            }
        }

        // Update falling power-up capsules
        val capIter = capsules.iterator()
        while (capIter.hasNext()) {
            val cap = capIter.next()
            cap.y += cap.vy * dt
            if (cap.y - cap.radius > WORLD_H) {
                capIter.remove()
                continue
            }
            val halfW = paddleWidth * 0.5f + cap.radius
            val hitY = abs(cap.y - PADDLE_Y) <= (PADDLE_HEIGHT * 0.5f + cap.radius)
            if (hitY && abs(cap.x - paddleX) <= halfW) {
                applyPowerUp(cap.type, cap.x, cap.y)
                capIter.remove()
            }
        }

        // Sub-step balls for rock-solid collision precision (zero tunneling)
        val subSteps = 3
        val subDt = dt / subSteps
        repeat(subSteps) {
            stepBalls(subDt)
            if (isGameOver) return
        }

        // Record trail history once per frame
        for (b in balls) {
            if (!b.isDocked) {
                b.trail.addFirst(TrailPoint(b.x, b.y))
                while (b.trail.size > 12) {
                    b.trail.removeLast()
                }
            }
        }
    }

    private fun stepBalls(dt: Float) {
        val lostBalls = mutableListOf<PlasmaBall>()
        val isFireball = fireballTimer > 0f

        for (ball in balls) {
            if (ball.isDocked) continue

            ball.x += ball.vx * dt
            ball.y += ball.vy * dt

            // Left / right walls
            if (ball.x - ball.radius < 0f) {
                ball.x = ball.radius
                ball.vx = abs(ball.vx)
                onEvent(PrismBreakerEvent.WallBounce)
            } else if (ball.x + ball.radius > WORLD_W) {
                ball.x = WORLD_W - ball.radius
                ball.vx = -abs(ball.vx)
                onEvent(PrismBreakerEvent.WallBounce)
            }

            // Top wall
            if (ball.y - ball.radius < 0f) {
                ball.y = ball.radius
                ball.vy = abs(ball.vy)
                onEvent(PrismBreakerEvent.WallBounce)
            }

            // Paddle bounce (only when moving downward)
            if (ball.vy > 0f) {
                val paddleTop = PADDLE_Y - PADDLE_HEIGHT * 0.5f
                val paddleBot = PADDLE_Y + PADDLE_HEIGHT * 0.5f
                val halfW = paddleWidth * 0.5f
                if (ball.y + ball.radius >= paddleTop &&
                    ball.y - ball.radius <= paddleBot &&
                    ball.x + ball.radius >= paddleX - halfW &&
                    ball.x - ball.radius <= paddleX + halfW
                ) {
                    ball.y = paddleTop - ball.radius
                    val hitNorm = ((ball.x - paddleX) / halfW).coerceIn(-1f, 1f)
                    // Classic Breakout skill angle: -64 deg .. +64 deg from vertical
                    val maxAngleRad = Math.toRadians(64.0)
                    val angle = hitNorm * maxAngleRad
                    val speed = hypot(ball.vx.toDouble(), ball.vy.toDouble()).toFloat()
                        .coerceIn(baseBallSpeed(stage), maxBallSpeed(stage))
                    ball.vx = (sin(angle) * speed).toFloat()
                    ball.vy = (-cos(angle) * speed).toFloat()
                    combo = 0
                    paddleFlash = 1f
                    onEvent(PrismBreakerEvent.PaddleBounce(ball.x, paddleTop))
                }
            }

            // Brick collisions (one brick per sub-step per ball for clean reflection)
            val hitBrick = findCollidingBrick(ball)
            if (hitBrick != null) {
                val pierce = isFireball && hitBrick.hp <= 1
                if (!pierce) {
                    resolveBallBrickBounce(ball, hitBrick)
                }
                damageBrick(hitBrick, isFireball)
            }

            // Bottom drain
            if (ball.y - ball.radius > WORLD_H + 0.35f) {
                lostBalls.add(ball)
            }
        }

        if (lostBalls.isNotEmpty()) {
            balls.removeAll(lostBalls.toSet())
            if (balls.isEmpty()) {
                val lastX = lostBalls.last().x.coerceIn(1f, WORLD_W - 1f)
                lives--
                combo = 0
                wideTimer = 0f
                fireballTimer = 0f
                if (lives <= 0) {
                    isGameOver = true
                    onEvent(PrismBreakerEvent.GameOver(score, stage, bricksBroken, maxCombo))
                } else {
                    onEvent(PrismBreakerEvent.LifeLost(lives, lastX))
                    spawnDockedBall()
                }
            }
        }

        // Check stage clear
        if (bricks.isEmpty() && !isGameOver) {
            stage++
            combo = 0
            capsules.clear()
            buildStage(stage)
            spawnDockedBall()
            onEvent(PrismBreakerEvent.StageCleared(stage))
        }
    }

    private fun findCollidingBrick(ball: PlasmaBall): Brick? {
        for (brick in bricks) {
            val closestX = ball.x.coerceIn(brick.x, brick.x + brick.width)
            val closestY = ball.y.coerceIn(brick.y, brick.y + brick.height)
            val dx = ball.x - closestX
            val dy = ball.y - closestY
            if (dx * dx + dy * dy <= ball.radius * ball.radius) {
                return brick
            }
        }
        return null
    }

    private fun resolveBallBrickBounce(ball: PlasmaBall, brick: Brick) {
        val overlapLeft = (ball.x + ball.radius) - brick.x
        val overlapRight = (brick.x + brick.width) - (ball.x - ball.radius)
        val overlapTop = (ball.y + ball.radius) - brick.y
        val overlapBottom = (brick.y + brick.height) - (ball.y - ball.radius)

        val minHoriz = minOf(overlapLeft, overlapRight)
        val minVert = minOf(overlapTop, overlapBottom)

        if (minHoriz < minVert) {
            ball.vx = if (overlapLeft < overlapRight) -abs(ball.vx) else abs(ball.vx)
        } else {
            ball.vy = if (overlapTop < overlapBottom) -abs(ball.vy) else abs(ball.vy)
        }

        // Gently ramp speed per brick hit up to stage cap
        val currSpd = hypot(ball.vx.toDouble(), ball.vy.toDouble()).toFloat()
        val nextSpd = (currSpd * 1.004f).coerceAtMost(maxBallSpeed(stage))
        if (currSpd > 0.01f) {
            val scale = nextSpd / currSpd
            ball.vx *= scale
            ball.vy *= scale
        }
    }

    private fun damageBrick(brick: Brick, isFireball: Boolean) {
        brick.hp -= if (isFireball) 2 else 1
        brick.hitFlash = 1f
        val destroyed = brick.hp <= 0

        combo++
        if (combo > maxCombo) maxCombo = combo

        val basePts = if (destroyed) 60L * brick.maxHp else 20L
        val multiplier = 1 + (combo / 3).coerceAtMost(6)
        val points = basePts * multiplier
        score += points

        if (destroyed) {
            bricks.remove(brick)
            bricksBroken++
            maybeSpawnCapsule(brick)
        }

        onEvent(PrismBreakerEvent.BrickHit(brick, destroyed, points, combo))
    }

    private fun maybeSpawnCapsule(brick: Brick) {
        if (capsules.size >= 3) return
        if (random.nextFloat() > 0.19f) return

        val roll = random.nextFloat()
        val type = when {
            roll < 0.38f -> PowerUpType.MULTI_BALL
            roll < 0.70f -> PowerUpType.WIDE_PADDLE
            roll < 0.92f -> PowerUpType.FIREBALL
            else -> if (lives < MAX_LIVES) PowerUpType.EXTRA_LIFE else PowerUpType.MULTI_BALL
        }
        capsules.add(
            PowerUpCapsule(
                type = type,
                x = brick.x + brick.width * 0.5f,
                y = brick.y + brick.height * 0.5f
            )
        )
    }

    private fun applyPowerUp(type: PowerUpType, x: Float, y: Float) {
        when (type) {
            PowerUpType.MULTI_BALL -> {
                val source = balls.firstOrNull { !it.isDocked } ?: balls.firstOrNull()
                if (source != null && balls.size < 6) {
                    val spd = hypot(source.vx.toDouble(), source.vy.toDouble()).toFloat()
                        .coerceAtLeast(baseBallSpeed(stage))
                    val angles = listOf(-32.0, 32.0)
                    for (deg in angles) {
                        if (balls.size >= 6) break
                        val rad = Math.toRadians(-90.0 + deg)
                        balls.add(
                            PlasmaBall(
                                x = source.x,
                                y = source.y,
                                vx = (cos(rad) * spd).toFloat(),
                                vy = (sin(rad) * spd).toFloat(),
                                isDocked = false
                            )
                        )
                    }
                }
            }
            PowerUpType.WIDE_PADDLE -> {
                wideTimer = 12.0f
            }
            PowerUpType.FIREBALL -> {
                fireballTimer = 7.5f
            }
            PowerUpType.EXTRA_LIFE -> {
                lives = (lives + 1).coerceAtMost(MAX_LIVES)
            }
        }
        score += 150L
        onEvent(PrismBreakerEvent.PowerUpCollected(type, x, y))
    }

    private fun spawnDockedBall() {
        balls.clear()
        balls.add(
            PlasmaBall(
                x = paddleX,
                y = PADDLE_Y - PADDLE_HEIGHT * 0.5f - BALL_RADIUS - 0.04f,
                vx = 0f,
                vy = 0f,
                radius = BALL_RADIUS,
                isDocked = true
            )
        )
    }

    private fun buildStage(stageNum: Int) {
        bricks.clear()
        val cols = 8
        val rows = 7
        val marginX = 0.35f
        val topY = 1.45f
        val gap = 0.12f
        val brickW = (WORLD_W - marginX * 2f - gap * (cols - 1)) / cols
        val brickH = 0.56f

        val rowPalette = listOf(
            XColors.NeonRose to Color(0xFFFECDD3),
            XColors.Accent to XColors.AccentBright,
            XColors.NeonGold to Color(0xFFFEF08A),
            XColors.NeonEmerald to Color(0xFFA7F3D0),
            XColors.NeonCyan to Color(0xFFA5F3FC),
            XColors.NeonCobalt to Color(0xFFBFDBFE),
            XColors.NeonViolet to Color(0xFFE9D5FF)
        )

        val pattern = (stageNum - 1) % 4
        val armorBonus = ((stageNum - 1) / 4).coerceAtMost(1)

        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val include = when (pattern) {
                    0 -> true // Classic Prism Wall
                    1 -> { // Diamond Vault
                        val cx = abs(c - 3.5f)
                        val cy = abs(r - 3.0f)
                        (cx + cy) <= 4.4f
                    }
                    2 -> { // Twin Cyber Towers
                        c != 3 && c != 4 || r == 0 || r == rows - 1
                    }
                    else -> { // Checkerboard Fortress
                        (r + c) % 2 == 0 || r == 0 || r == rows - 1
                    }
                }
                if (!include) continue

                val hp = when {
                    r == 0 -> (2 + armorBonus).coerceAtMost(3)
                    r == 1 && (c == 0 || c == cols - 1 || stageNum >= 2) -> (2 + armorBonus).coerceAtMost(3)
                    else -> 1 + armorBonus
                }
                val (colColor, hiColor) = rowPalette[r % rowPalette.size]
                bricks.add(
                    Brick(
                        id = nextBrickId++,
                        col = c,
                        row = r,
                        x = marginX + c * (brickW + gap),
                        y = topY + r * (brickH + gap),
                        width = brickW,
                        height = brickH,
                        hp = hp,
                        maxHp = hp,
                        color = colColor,
                        highlightColor = hiColor
                    )
                )
            }
        }
    }

    fun effectiveBasePaddleWidth(): Float = when (difficulty) {
        GameDifficulty.PROGRESSIVE -> (2.58f - skillRating * 0.28f - (stage - 1) * 0.04f).coerceIn(2.15f, 2.65f)
        GameDifficulty.EASY -> 2.75f
        GameDifficulty.NORMAL -> BASE_PADDLE_W
        GameDifficulty.HARD -> 1.92f
    }

    fun baseBallSpeed(stageNum: Int): Float = when (difficulty) {
        GameDifficulty.PROGRESSIVE ->
            (7.5f + skillRating * 1.1f + (stageNum - 1) * 0.48f).coerceAtMost(13.2f)
        GameDifficulty.EASY ->
            (7.0f + (stageNum - 1) * 0.35f).coerceAtMost(10.5f)
        GameDifficulty.NORMAL ->
            (9.2f + (stageNum - 1) * 0.65f).coerceAtMost(13.8f)
        GameDifficulty.HARD ->
            (11.0f + (stageNum - 1) * 0.75f).coerceAtMost(15.2f)
    }

    fun maxBallSpeed(stageNum: Int): Float =
        (baseBallSpeed(stageNum) + 3.2f).coerceAtMost(16.5f)
}

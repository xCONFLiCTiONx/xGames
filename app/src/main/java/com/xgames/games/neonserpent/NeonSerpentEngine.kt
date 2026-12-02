package com.xgames.games.neonserpent

import com.xgames.core.engine.GameDifficulty
import kotlin.random.Random

enum class SerpentDirection(val dx: Int, val dy: Int) {
    UP(0, -1),
    DOWN(0, 1),
    LEFT(-1, 0),
    RIGHT(1, 0);

    fun isOpposite(other: SerpentDirection): Boolean =
        dx + other.dx == 0 && dy + other.dy == 0
}

data class GridPoint(val x: Int, val y: Int)

data class BonusOrb(
    val pos: GridPoint,
    var timeRemaining: Float,
    val maxTime: Float
)

sealed interface NeonSerpentEvent {
    data class Turned(val dir: SerpentDirection) : NeonSerpentEvent
    data class AteOrb(
        val pos: GridPoint,
        val pointsAwarded: Long,
        val length: Int,
        val streak: Int,
        val isBonus: Boolean
    ) : NeonSerpentEvent

    data class BonusSpawned(val pos: GridPoint) : NeonSerpentEvent
    data class SpeedTierUp(val tier: Int) : NeonSerpentEvent
    data class GameOver(
        val crashPos: GridPoint,
        val finalScore: Long,
        val length: Int,
        val orbsEaten: Int
    ) : NeonSerpentEvent
}

/**
 * Pure, deterministic-capable classic Snake engine:
 * - Exact 18x26 grid gameplay (wall collision & self collision)
 * - 2-slot directional input queue so rapid cornering never drops inputs
 * - Sub-tick interpolation progress (0f..1f) for 120fps fluid ribbon rendering
 * - Periodic timed Golden Overdrive bonus orb for classic arcade risk-reward
 */
class NeonSerpentEngine(
    val cols: Int = DEFAULT_COLS,
    val rows: Int = DEFAULT_ROWS,
    private val random: Random = Random.Default,
    var difficulty: GameDifficulty = GameDifficulty.PROGRESSIVE,
    var skillRating: Float = 0f,
    private val onEvent: (NeonSerpentEvent) -> Unit = {}
) {
    companion object {
        const val DEFAULT_COLS = 18
        const val DEFAULT_ROWS = 26
        const val INITIAL_LENGTH = 4
        const val BONUS_SPAWN_EVERY_ORBS = 5
        const val BONUS_DURATION_SEC = 6.5f
    }

    // Current body segments: index 0 is head, last is tail
    val segments = mutableListOf<GridPoint>()

    // Previous tick segments for smooth 0f..1f interpolation
    val previousSegments = mutableListOf<GridPoint>()

    var direction: SerpentDirection = SerpentDirection.RIGHT
        private set

    // 2-step turn buffer prevents dropped rapid turns & accidental 180-degree self-collision
    private val turnQueue = ArrayDeque<SerpentDirection>()

    var food: GridPoint = GridPoint(0, 0)
        private set
    var bonusOrb: BonusOrb? = null
        private set

    var score: Long = 0L
        private set
    var orbsEaten: Int = 0
        private set
    var speedTier: Int = 1
        private set
    var streak: Int = 0
        private set
    var maxStreak: Int = 0
        private set
    var isGameOver: Boolean = false
        private set
    var isPaused: Boolean = false
        private set
    var hasStarted: Boolean = false
        private set

    // 0f..1f interpolation progress between previousSegments and segments
    var stepProgress: Float = 1f
        private set

    // Visual pulse wave traveling head->tail (0f..1f) whenever an orb is eaten
    var digestWaveProgress: Float = 1.5f
        private set

    private var stepAccum: Float = 0f
    private var pendingGrowth: Int = 0
    private var timeSinceLastEat: Float = 0f

    init {
        reset()
    }

    fun reset() {
        segments.clear()
        previousSegments.clear()
        turnQueue.clear()

        val startX = cols / 2
        val startY = rows / 2
        for (i in 0 until INITIAL_LENGTH) {
            val pt = GridPoint(startX - i, startY)
            segments.add(pt)
            previousSegments.add(pt)
        }

        direction = SerpentDirection.RIGHT
        score = 0L
        orbsEaten = 0
        speedTier = 1
        streak = 0
        maxStreak = 0
        isGameOver = false
        isPaused = false
        hasStarted = false
        stepAccum = 0f
        stepProgress = 1f
        pendingGrowth = 0
        bonusOrb = null
        timeSinceLastEat = 0f
        digestWaveProgress = 1.5f

        spawnFood()
    }

    fun setPaused(paused: Boolean) {
        if (!isGameOver) {
            isPaused = paused
        }
    }

    /**
     * Queues a directional turn (up to 2 queued turns).
     * Automatically starts the run on the first input.
     */
    fun queueDirection(nextDir: SerpentDirection): Boolean {
        if (isGameOver || isPaused) return false

        if (!hasStarted) {
            // Allow starting in any non-reverse direction (cannot immediately reverse into body)
            if (nextDir.isOpposite(direction)) return false
            hasStarted = true
        }

        val referenceDir = turnQueue.lastOrNull() ?: direction
        if (nextDir == referenceDir || nextDir.isOpposite(referenceDir)) {
            return false
        }

        if (turnQueue.size < 2) {
            turnQueue.addLast(nextDir)
            return true
        }
        return false
    }

    /**
     * Advances simulation by dtSeconds.
     */
    fun tick(dtSeconds: Float) {
        if (isGameOver || isPaused || !hasStarted) return
        val dt = dtSeconds.coerceIn(0f, 0.1f)

        timeSinceLastEat += dt
        if (timeSinceLastEat > 4.2f) {
            streak = 0
        }

        // Advance digest energy pulse down the spine
        if (digestWaveProgress < 1.3f) {
            digestWaveProgress += dt * 1.9f
        }

        // Update timed bonus orb
        bonusOrb?.let { bonus ->
            bonus.timeRemaining -= dt
            if (bonus.timeRemaining <= 0f) {
                bonusOrb = null
            }
        }

        val interval = stepIntervalSeconds(orbsEaten)
        stepAccum += dt
        while (stepAccum >= interval && !isGameOver) {
            stepAccum -= interval
            advanceStep()
        }

        stepProgress = if (isGameOver) 1f else (stepAccum / interval).coerceIn(0f, 1f)
    }

    /**
     * Executes one discrete classic grid step.
     */
    fun advanceStep() {
        if (isGameOver) return

        // Consume next queued turn if present
        if (turnQueue.isNotEmpty()) {
            val nextDir = turnQueue.removeFirst()
            if (!nextDir.isOpposite(direction)) {
                direction = nextDir
                onEvent(NeonSerpentEvent.Turned(direction))
            }
        }

        val head = segments.first()
        val nextHead = GridPoint(head.x + direction.dx, head.y + direction.dy)

        // 1. Wall collision
        if (nextHead.x < 0 || nextHead.x >= cols || nextHead.y < 0 || nextHead.y >= rows) {
            triggerGameOver(head)
            return
        }

        // 2. Self-body collision (tail vacates its cell unless currently growing)
        val bodyCheckLimit = if (pendingGrowth > 0) segments.size else segments.size - 1
        for (i in 0 until bodyCheckLimit) {
            if (segments[i] == nextHead) {
                triggerGameOver(nextHead)
                return
            }
        }

        // Snapshot previous positions for smooth interpolation
        previousSegments.clear()
        previousSegments.addAll(segments)

        // Move serpent forward
        segments.add(0, nextHead)
        if (pendingGrowth > 0) {
            pendingGrowth--
            // Keep previousSegments same length by duplicating tail for smooth growth
            previousSegments.add(previousSegments.last())
        } else {
            segments.removeAt(segments.lastIndex)
        }

        // 3. Check primary orb pickup
        if (nextHead == food) {
            orbsEaten++
            pendingGrowth++
            streak = if (timeSinceLastEat <= 4.2f) streak + 1 else 1
            if (streak > maxStreak) maxStreak = streak
            timeSinceLastEat = 0f
            digestWaveProgress = 0f

            val points = 100L + (streak - 1).coerceAtLeast(0) * 25L
            score += points

            val newTier = (orbsEaten / 6) + 1
            if (newTier > speedTier) {
                speedTier = newTier
                onEvent(NeonSerpentEvent.SpeedTierUp(newTier))
            }

            onEvent(
                NeonSerpentEvent.AteOrb(
                    pos = nextHead,
                    pointsAwarded = points,
                    length = segments.size + pendingGrowth,
                    streak = streak,
                    isBonus = false
                )
            )

            // Check victory (board completely filled!)
            if (segments.size >= cols * rows) {
                triggerGameOver(nextHead)
                return
            }

            spawnFood()

            if (orbsEaten % BONUS_SPAWN_EVERY_ORBS == 0 && bonusOrb == null) {
                spawnBonusOrb()
            }
        }

        // 4. Check bonus overdrive orb pickup
        val activeBonus = bonusOrb
        if (activeBonus != null && nextHead == activeBonus.pos) {
            bonusOrb = null
            pendingGrowth++
            streak++
            if (streak > maxStreak) maxStreak = streak
            timeSinceLastEat = 0f
            digestWaveProgress = 0f

            val speedBonus = ((activeBonus.timeRemaining / activeBonus.maxTime) * 250f).toLong()
            val points = 300L + speedBonus
            score += points

            onEvent(
                NeonSerpentEvent.AteOrb(
                    pos = nextHead,
                    pointsAwarded = points,
                    length = segments.size + pendingGrowth,
                    streak = streak,
                    isBonus = true
                )
            )
        }
    }

    private fun triggerGameOver(crashPos: GridPoint) {
        if (isGameOver) return
        isGameOver = true
        onEvent(
            NeonSerpentEvent.GameOver(
                crashPos = crashPos,
                finalScore = score,
                length = segments.size,
                orbsEaten = orbsEaten
            )
        )
    }

    private fun spawnFood() {
        val occupied = segments.toHashSet()
        bonusOrb?.let { occupied.add(it.pos) }
        val free = findFreeCell(occupied)
        if (free != null) {
            food = free
        }
    }

    private fun spawnBonusOrb() {
        val occupied = segments.toHashSet()
        occupied.add(food)
        val free = findFreeCell(occupied) ?: return
        val dur = when (difficulty) {
            GameDifficulty.PROGRESSIVE -> 8.5f - skillRating * 1.5f
            GameDifficulty.EASY -> 9.5f
            GameDifficulty.NORMAL -> BONUS_DURATION_SEC
            GameDifficulty.HARD -> 5.0f
        }
        bonusOrb = BonusOrb(
            pos = free,
            timeRemaining = dur,
            maxTime = dur
        )
        onEvent(NeonSerpentEvent.BonusSpawned(free))
    }

    private fun findFreeCell(occupied: Set<GridPoint>): GridPoint? {
        // Fast random probing first
        repeat(40) {
            val candidate = GridPoint(random.nextInt(cols), random.nextInt(rows))
            if (candidate !in occupied) return candidate
        }
        // Fallback full scan
        val candidates = ArrayList<GridPoint>()
        for (y in 0 until rows) {
            for (x in 0 until cols) {
                val p = GridPoint(x, y)
                if (p !in occupied) candidates.add(p)
            }
        }
        if (candidates.isEmpty()) return null
        return candidates[random.nextInt(candidates.size)]
    }

    /**
     * Difficulty-aware Snake speed curve: Progressive starts relaxed (188ms/cell)
     * and ramps smoothly with both orbs eaten and per-game skill rating.
     */
    fun stepIntervalSeconds(eaten: Int): Float = when (difficulty) {
        GameDifficulty.PROGRESSIVE -> {
            val base = 0.188f - skillRating * 0.028f
            (base - eaten * 0.0018f).coerceAtLeast(0.068f)
        }
        GameDifficulty.EASY -> (0.200f - eaten * 0.0014f).coerceAtLeast(0.098f)
        GameDifficulty.NORMAL -> (0.148f - eaten * 0.0022f).coerceAtLeast(0.062f)
        GameDifficulty.HARD -> (0.108f - eaten * 0.0020f).coerceAtLeast(0.052f)
    }
}

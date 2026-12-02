package com.xgames.games.cybermaze

import androidx.compose.ui.graphics.Color
import com.xgames.core.engine.GameDifficulty
import com.xgames.core.theme.XColors
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.random.Random

enum class MazeDir(val dx: Int, val dy: Int) {
    NONE(0, 0),
    UP(0, -1),
    DOWN(0, 1),
    LEFT(-1, 0),
    RIGHT(1, 0);

    fun opposite(): MazeDir = when (this) {
        UP -> DOWN
        DOWN -> UP
        LEFT -> RIGHT
        RIGHT -> LEFT
        NONE -> NONE
    }
}

enum class HunterPersonality(
    val displayName: String,
    val color: Color,
    val scatterX: Int,
    val scatterY: Int,
    val releaseDelaySec: Float
) {
    BLITZ("BLITZ", XColors.NeonRose, 17, 1, 0f),
    VECTOR("VECTOR", XColors.NeonViolet, 1, 1, 2.2f),
    PHANTOM("PHANTOM", XColors.NeonCyan, 17, 19, 4.8f),
    DRIFT("DRIFT", XColors.Accent, 1, 19, 7.5f)
}

enum class HunterMode {
    IN_CORE,
    ACTIVE,
    FRIGHTENED,
    EATEN
}

data class Hunter(
    val personality: HunterPersonality,
    var x: Float,
    var y: Float,
    var dir: MazeDir,
    var mode: HunterMode,
    var releaseTimer: Float,
    var lastDecisionTileX: Int = -1,
    var lastDecisionTileY: Int = -1
)

sealed interface CyberMazeEvent {
    data class PelletEaten(val x: Int, val y: Int, val isPowerCore: Boolean, val points: Long) : CyberMazeEvent
    data class HunterEaten(val hunter: Hunter, val points: Long, val chain: Int) : CyberMazeEvent
    data class RunnerCaught(val x: Float, val y: Float, val remainingLives: Int) : CyberMazeEvent
    data class WaveCleared(val nextWave: Int) : CyberMazeEvent
    data class GameOver(val finalScore: Long, val wave: Int, val pelletsEaten: Int, val huntersCaught: Int) : CyberMazeEvent
}

/**
 * Pure, deterministic-capable classic Pac-Maze engine:
 * - Symmetrical 19x21 arcade labyrinth with left/right warp tunnel
 * - Continuous tile-aligned movement with forgiving corner pre-turn buffering
 * - 4 distinct Hunter personalities (Blitz/Chaser, Vector/Ambusher, Phantom/Flanker, Drift/Patrol)
 * - Power Core Overdrive mode with escalating 200 -> 400 -> 800 -> 1600 Hunter catch chain
 */
class CyberMazeEngine(
    private val random: Random = Random.Default,
    var difficulty: GameDifficulty = GameDifficulty.PROGRESSIVE,
    var skillRating: Float = 0f,
    private val onEvent: (CyberMazeEvent) -> Unit = {}
) {
    companion object {
        const val COLS = 19
        const val ROWS = 21
        const val INITIAL_LIVES = 3
        const val TUNNEL_ROW = 9
        const val CORE_EXIT_X = 9
        const val CORE_EXIT_Y = 7
        const val CORE_HOME_X = 9
        const val CORE_HOME_Y = 9
        const val RUNNER_START_X = 9f
        const val RUNNER_START_Y = 15f

        // '#' = wall, '.' = energy pellet, 'o' = overdrive power core, '=' = hunter core gate, ' ' = open path
        val MAZE_TEMPLATE = listOf(
            "###################", // 0
            "#........#........#", // 1
            "#o##.###.#.###.##o#", // 2
            "#.................#", // 3
            "#.##.#.#####.#.##.#", // 4
            "#....#...#...#....#", // 5
            "####.### # ###.####", // 6
            "   #.#       #.#   ", // 7
            "####.# ##=## #.####", // 8
            "    .  #   #  .    ", // 9  (warp tunnel row)
            "####.# ##### #.####", // 10
            "   #.#       #.#   ", // 11
            "####.# ##### #.####", // 12
            "#........#........#", // 13
            "#.##.###.#.###.##.#", // 14
            "#o.#..... .....#.o#", // 15 (runner spawns at 9,15)
            "##.#.#.#####.#.#.##", // 16
            "#....#...#...#....#", // 17
            "#.######.#.######.#", // 18
            "#.................#", // 19
            "###################"  // 20
        )
    }

    // Tile state: 0 = empty, 1 = wall, 2 = pellet, 3 = power core, 4 = hunter core gate
    val grid = Array(ROWS) { IntArray(COLS) }

    var runnerX: Float = RUNNER_START_X
        private set
    var runnerY: Float = RUNNER_START_Y
        private set
    var runnerDir: MazeDir = MazeDir.LEFT
        private set
    var queuedDir: MazeDir = MazeDir.NONE
        private set
    var mouthPhase: Float = 0f
        private set

    val runnerTrail = ArrayDeque<Pair<Float, Float>>(10)
    val hunters = mutableListOf<Hunter>()

    var score: Long = 0L
        private set
    var wave: Int = 1
        private set
    var lives: Int = INITIAL_LIVES
        private set
    var pelletsRemaining: Int = 0
        private set
    var totalPelletsEaten: Int = 0
        private set
    var huntersCaught: Int = 0
        private set
    var overdriveTimer: Float = 0f
        private set
    var overdriveChain: Int = 0
        private set

    var isGameOver: Boolean = false
        private set
    var isPaused: Boolean = false
        private set
    var hasStarted: Boolean = false
        private set

    private var scatterCycleTimer: Float = 0f
    private var freezeTimer: Float = 0f

    init {
        reset()
    }

    fun reset() {
        score = 0L
        wave = 1
        lives = INITIAL_LIVES
        totalPelletsEaten = 0
        huntersCaught = 0
        isGameOver = false
        isPaused = false
        hasStarted = false
        freezeTimer = 0f
        loadWaveMaze()
        resetPositions()
    }

    fun setPaused(paused: Boolean) {
        if (!isGameOver) isPaused = paused
    }

    fun queueDirection(dir: MazeDir) {
        if (isGameOver || isPaused || dir == MazeDir.NONE) return
        if (!hasStarted) {
            hasStarted = true
            // If player starts with RIGHT or LEFT, apply immediately
            if (canRunnerEnter(RUNNER_START_X.roundToInt() + dir.dx, RUNNER_START_Y.roundToInt() + dir.dy)) {
                runnerDir = dir
            }
        }
        queuedDir = dir
        // Instant 180-degree reversal is always allowed in classic Pac-Man!
        if (dir == runnerDir.opposite()) {
            runnerDir = dir
            queuedDir = MazeDir.NONE
        }
    }

    fun isWall(col: Int, row: Int): Boolean {
        if (row !in 0 until ROWS) return true
        if (col < 0 || col >= COLS) return row != TUNNEL_ROW
        return grid[row][col] == 1
    }

    fun isGate(col: Int, row: Int): Boolean {
        if (row !in 0 until ROWS || col !in 0 until COLS) return false
        return grid[row][col] == 4
    }

    fun tick(dtSeconds: Float) {
        if (isGameOver || isPaused || !hasStarted) return
        val dt = dtSeconds.coerceIn(0f, 0.05f)

        if (freezeTimer > 0f) {
            freezeTimer = (freezeTimer - dt).coerceAtLeast(0f)
            return
        }

        scatterCycleTimer += dt
        if (overdriveTimer > 0f) {
            overdriveTimer = (overdriveTimer - dt).coerceAtLeast(0f)
            if (overdriveTimer <= 0f) {
                overdriveChain = 0
                for (h in hunters) {
                    if (h.mode == HunterMode.FRIGHTENED) {
                        h.mode = HunterMode.ACTIVE
                    }
                }
            }
        }

        updateRunner(dt)
        updateHunters(dt)
        checkCollisions()
    }

    private fun updateRunner(dt: Float) {
        val speed = runnerSpeed(wave)
        var moveDist = speed * dt

        val tileX = runnerX.roundToInt()
        val tileY = runnerY.roundToInt()
        val distToCenter = hypot((runnerX - tileX).toDouble(), (runnerY - tileY).toDouble()).toFloat()

        // Try queued turn when near tile center (forgiving corner snap!)
        if (queuedDir != MazeDir.NONE && distToCenter <= 0.28f) {
            val nextX = wrapCol(tileX + queuedDir.dx)
            val nextY = tileY + queuedDir.dy
            if (canRunnerEnter(nextX, nextY)) {
                runnerX = tileX.toFloat()
                runnerY = tileY.toFloat()
                runnerDir = queuedDir
                queuedDir = MazeDir.NONE
            }
        }

        // Move forward along runnerDir if path is clear
        if (runnerDir != MazeDir.NONE) {
            val nextTileX = wrapCol(tileX + runnerDir.dx)
            val nextTileY = tileY + runnerDir.dy
            val blockedAhead = !canRunnerEnter(nextTileX, nextTileY)

            if (blockedAhead) {
                // Stop cleanly at center of current tile
                val stepX = tileX.toFloat() - runnerX
                val stepY = tileY.toFloat() - runnerY
                val rem = hypot(stepX.toDouble(), stepY.toDouble()).toFloat()
                if (rem <= moveDist) {
                    runnerX = tileX.toFloat()
                    runnerY = tileY.toFloat()
                } else {
                    runnerX += (stepX / rem) * moveDist
                    runnerY += (stepY / rem) * moveDist
                }
            } else {
                // Keep aligned to lane axis
                if (runnerDir.dx != 0) {
                    runnerY += (tileY.toFloat() - runnerY) * 0.45f
                } else {
                    runnerX += (tileX.toFloat() - runnerX) * 0.45f
                }
                runnerX += runnerDir.dx * moveDist
                runnerY += runnerDir.dy * moveDist
                mouthPhase = (mouthPhase + dt * 13f) % (Math.PI.toFloat() * 2f)
            }
        }

        // Seamless Warp Tunnel wraparound
        if (runnerX < -0.45f) {
            runnerX = COLS - 0.55f
            runnerTrail.clear()
        } else if (runnerX > COLS - 0.55f) {
            runnerX = -0.45f
            runnerTrail.clear()
        }

        // Record short glowing trail
        runnerTrail.addFirst(runnerX to runnerY)
        while (runnerTrail.size > 9) {
            runnerTrail.removeLast()
        }

        // Eat pellet / power core at current tile
        val cx = runnerX.roundToInt().coerceIn(0, COLS - 1)
        val cy = runnerY.roundToInt().coerceIn(0, ROWS - 1)
        val cell = grid[cy][cx]
        if (cell == 2 || cell == 3) {
            grid[cy][cx] = 0
            pelletsRemaining--
            totalPelletsEaten++
            val isPower = cell == 3
            val pts = if (isPower) 50L else 10L
            score += pts

            if (isPower) {
                activateOverdrive()
            }

            onEvent(CyberMazeEvent.PelletEaten(cx, cy, isPower, pts))

            if (pelletsRemaining <= 0) {
                wave++
                score += 500L
                loadWaveMaze()
                resetPositions()
                freezeTimer = 0.65f
                onEvent(CyberMazeEvent.WaveCleared(wave))
            }
        }
    }

    private fun activateOverdrive() {
        val baseDuration = when (difficulty) {
            GameDifficulty.PROGRESSIVE -> 9.5f - skillRating * 1.4f - (wave - 1) * 0.45f
            GameDifficulty.EASY -> 10.5f - (wave - 1) * 0.30f
            GameDifficulty.NORMAL -> 7.5f - (wave - 1) * 0.45f
            GameDifficulty.HARD -> 5.2f - (wave - 1) * 0.35f
        }
        overdriveTimer = baseDuration.coerceAtLeast(3.2f)
        overdriveChain = 0
        for (h in hunters) {
            if (h.mode == HunterMode.ACTIVE) {
                h.mode = HunterMode.FRIGHTENED
                h.dir = h.dir.opposite()
                h.lastDecisionTileX = -1
                h.lastDecisionTileY = -1
            }
        }
    }

    private fun updateHunters(dt: Float) {
        val isScatter = isScatterPhase()
        val blitz = hunters.firstOrNull { it.personality == HunterPersonality.BLITZ }

        for (h in hunters) {
            if (h.mode == HunterMode.IN_CORE) {
                h.releaseTimer -= dt
                // Gentle bob inside core until released
                if (h.releaseTimer <= 0f) {
                    // Glide smoothly out of the core gate to (CORE_EXIT_X, CORE_EXIT_Y)
                    val dx = CORE_EXIT_X.toFloat() - h.x
                    val dy = CORE_EXIT_Y.toFloat() - h.y
                    val d = hypot(dx.toDouble(), dy.toDouble()).toFloat()
                    val step = 4.2f * dt
                    if (d <= step) {
                        h.x = CORE_EXIT_X.toFloat()
                        h.y = CORE_EXIT_Y.toFloat()
                        h.mode = if (overdriveTimer > 0f) HunterMode.FRIGHTENED else HunterMode.ACTIVE
                        h.dir = if (random.nextBoolean()) MazeDir.LEFT else MazeDir.RIGHT
                        h.lastDecisionTileX = -1
                        h.lastDecisionTileY = -1
                    } else {
                        h.x += (dx / d) * step
                        h.y += (dy / d) * step
                    }
                }
                continue
            }

            val spd = when (h.mode) {
                HunterMode.FRIGHTENED -> hunterSpeed(wave) * 0.58f
                HunterMode.EATEN -> hunterSpeed(wave) * 1.75f
                else -> hunterSpeed(wave)
            }

            val tx = h.x.roundToInt().coerceIn(0, COLS - 1)
            val ty = h.y.roundToInt().coerceIn(0, ROWS - 1)
            val distToCenter = hypot((h.x - tx).toDouble(), (h.y - ty).toDouble()).toFloat()

            // If EATEN eyes reached core exit, regenerate inside
            if (h.mode == HunterMode.EATEN && tx == CORE_EXIT_X && ty == CORE_EXIT_Y && distToCenter < 0.25f) {
                h.x = CORE_HOME_X.toFloat()
                h.y = CORE_HOME_Y.toFloat()
                h.mode = HunterMode.IN_CORE
                h.releaseTimer = 1.4f
                continue
            }

            // Choose next direction at tile center (once per tile)
            if (distToCenter <= 0.16f && (tx != h.lastDecisionTileX || ty != h.lastDecisionTileY)) {
                h.x = tx.toFloat()
                h.y = ty.toFloat()
                h.lastDecisionTileX = tx
                h.lastDecisionTileY = ty
                h.dir = chooseHunterDirection(h, tx, ty, isScatter, blitz)
            }

            // Advance along chosen direction
            h.x += h.dir.dx * spd * dt
            h.y += h.dir.dy * spd * dt

            // Tunnel wraparound
            if (h.x < -0.45f) {
                h.x = COLS - 0.55f
                h.lastDecisionTileX = -1
            } else if (h.x > COLS - 0.55f) {
                h.x = -0.45f
                h.lastDecisionTileX = -1
            }
        }
    }

    private fun chooseHunterDirection(
        hunter: Hunter,
        tx: Int,
        ty: Int,
        isScatter: Boolean,
        blitz: Hunter?
    ): MazeDir {
        val candidates = listOf(MazeDir.UP, MazeDir.LEFT, MazeDir.DOWN, MazeDir.RIGHT).filter { d ->
            d != hunter.dir.opposite() && canHunterEnter(wrapCol(tx + d.dx), ty + d.dy)
        }
        if (candidates.isEmpty()) {
            val rev = hunter.dir.opposite()
            return if (canHunterEnter(wrapCol(tx + rev.dx), ty + rev.dy)) rev else MazeDir.NONE
        }
        if (candidates.size == 1) return candidates.first()

        // Frightened mode: erratic pseudo-random fleeing away from runner
        if (hunter.mode == HunterMode.FRIGHTENED) {
            return candidates[random.nextInt(candidates.size)]
        }

        val (targetX, targetY) = when {
            hunter.mode == HunterMode.EATEN -> CORE_EXIT_X.toFloat() to CORE_EXIT_Y.toFloat()
            isScatter -> hunter.personality.scatterX.toFloat() to hunter.personality.scatterY.toFloat()
            else -> computeChaseTarget(hunter, blitz)
        }

        return candidates.minByOrNull { d ->
            val nx = tx + d.dx
            val ny = ty + d.dy
            val dx = nx - targetX
            val dy = ny - targetY
            dx * dx + dy * dy
        } ?: candidates.first()
    }

    private fun computeChaseTarget(hunter: Hunter, blitz: Hunter?): Pair<Float, Float> {
        return when (hunter.personality) {
            HunterPersonality.BLITZ -> runnerX to runnerY
            HunterPersonality.VECTOR -> (runnerX + runnerDir.dx * 4f) to (runnerY + runnerDir.dy * 4f)
            HunterPersonality.PHANTOM -> {
                val aheadX = runnerX + runnerDir.dx * 2f
                val aheadY = runnerY + runnerDir.dy * 2f
                val bx = blitz?.x ?: runnerX
                val by = blitz?.y ?: runnerY
                (aheadX + (aheadX - bx)) to (aheadY + (aheadY - by))
            }
            HunterPersonality.DRIFT -> {
                val dist = hypot((hunter.x - runnerX).toDouble(), (hunter.y - runnerY).toDouble())
                if (dist > 5.0) runnerX to runnerY
                else hunter.personality.scatterX.toFloat() to hunter.personality.scatterY.toFloat()
            }
        }
    }

    private fun checkCollisions() {
        for (h in hunters) {
            if (h.mode == HunterMode.IN_CORE || h.mode == HunterMode.EATEN) continue
            val dist = hypot((h.x - runnerX).toDouble(), (h.y - runnerY).toDouble())
            if (dist < 0.62) {
                if (h.mode == HunterMode.FRIGHTENED) {
                    h.mode = HunterMode.EATEN
                    h.lastDecisionTileX = -1
                    h.lastDecisionTileY = -1
                    overdriveChain++
                    huntersCaught++
                    val pts = (200L shl (overdriveChain - 1).coerceAtMost(3)) // 200, 400, 800, 1600
                    score += pts
                    freezeTimer = 0.14f
                    onEvent(CyberMazeEvent.HunterEaten(h, pts, overdriveChain))
                } else {
                    lives--
                    overdriveTimer = 0f
                    overdriveChain = 0
                    val cx = runnerX
                    val cy = runnerY
                    if (lives <= 0) {
                        isGameOver = true
                        onEvent(CyberMazeEvent.GameOver(score, wave, totalPelletsEaten, huntersCaught))
                    } else {
                        resetPositions()
                        freezeTimer = 0.75f
                        onEvent(CyberMazeEvent.RunnerCaught(cx, cy, lives))
                    }
                    return
                }
            }
        }
    }

    private fun isScatterPhase(): Boolean {
        val scatterLen = when (difficulty) {
            GameDifficulty.PROGRESSIVE -> (9.0f - (wave - 1) * 0.7f - skillRating * 1.5f).coerceAtLeast(5.0f)
            GameDifficulty.EASY -> 10.0f
            GameDifficulty.NORMAL -> 6.0f
            GameDifficulty.HARD -> 4.0f
        }
        val cycle = scatterCycleTimer % (scatterLen + 16f)
        return cycle < scatterLen
    }

    private fun canRunnerEnter(col: Int, row: Int): Boolean {
        if (row !in 0 until ROWS) return false
        if (col < 0 || col >= COLS) return row == TUNNEL_ROW
        val cell = grid[row][col]
        return cell != 1 && cell != 4
    }

    private fun canHunterEnter(col: Int, row: Int): Boolean {
        if (row !in 0 until ROWS) return false
        if (col < 0 || col >= COLS) return row == TUNNEL_ROW
        val cell = grid[row][col]
        return cell != 1 && cell != 4
    }

    private fun wrapCol(col: Int): Int = when {
        col < 0 -> COLS - 1
        col >= COLS -> 0
        else -> col
    }

    private fun loadWaveMaze() {
        pelletsRemaining = 0
        for (r in 0 until ROWS) {
            val rowStr = MAZE_TEMPLATE[r]
            for (c in 0 until COLS) {
                val ch = rowStr[c]
                grid[r][c] = when (ch) {
                    '#' -> 1
                    '.' -> {
                        pelletsRemaining++
                        2
                    }
                    'o' -> {
                        pelletsRemaining++
                        3
                    }
                    '=' -> 4
                    else -> 0
                }
            }
        }
    }

    private fun resetPositions() {
        runnerX = RUNNER_START_X
        runnerY = RUNNER_START_Y
        runnerDir = MazeDir.LEFT
        queuedDir = MazeDir.NONE
        runnerTrail.clear()
        overdriveTimer = 0f
        overdriveChain = 0
        scatterCycleTimer = 0f

        val releaseScale = when (difficulty) {
            GameDifficulty.PROGRESSIVE -> (2.0f - (wave - 1) * 0.18f - skillRating * 0.45f).coerceIn(0.85f, 2.0f)
            GameDifficulty.EASY -> 2.15f
            GameDifficulty.NORMAL -> 1.0f
            GameDifficulty.HARD -> 0.65f
        }

        hunters.clear()
        hunters.add(
            Hunter(
                personality = HunterPersonality.BLITZ,
                x = CORE_EXIT_X.toFloat(),
                y = CORE_EXIT_Y.toFloat(),
                dir = MazeDir.LEFT,
                mode = HunterMode.ACTIVE,
                releaseTimer = 0f
            )
        )
        hunters.add(
            Hunter(
                personality = HunterPersonality.VECTOR,
                x = CORE_HOME_X.toFloat(),
                y = CORE_HOME_Y.toFloat(),
                dir = MazeDir.UP,
                mode = HunterMode.IN_CORE,
                releaseTimer = HunterPersonality.VECTOR.releaseDelaySec * releaseScale
            )
        )
        hunters.add(
            Hunter(
                personality = HunterPersonality.PHANTOM,
                x = (CORE_HOME_X - 1).toFloat(),
                y = CORE_HOME_Y.toFloat(),
                dir = MazeDir.UP,
                mode = HunterMode.IN_CORE,
                releaseTimer = HunterPersonality.PHANTOM.releaseDelaySec * releaseScale
            )
        )
        hunters.add(
            Hunter(
                personality = HunterPersonality.DRIFT,
                x = (CORE_HOME_X + 1).toFloat(),
                y = CORE_HOME_Y.toFloat(),
                dir = MazeDir.UP,
                mode = HunterMode.IN_CORE,
                releaseTimer = HunterPersonality.DRIFT.releaseDelaySec * releaseScale
            )
        )
    }

    fun runnerSpeed(waveNum: Int): Float = (5.4f + (waveNum - 1) * 0.25f).coerceAtMost(7.4f)

    fun hunterSpeed(waveNum: Int): Float = when (difficulty) {
        GameDifficulty.PROGRESSIVE ->
            (3.10f + skillRating * 0.55f + (waveNum - 1) * 0.24f).coerceAtMost(6.6f)
        GameDifficulty.EASY ->
            (2.95f + (waveNum - 1) * 0.16f).coerceAtMost(4.8f)
        GameDifficulty.NORMAL ->
            (4.05f + (waveNum - 1) * 0.30f).coerceAtMost(6.8f)
        GameDifficulty.HARD ->
            (4.95f + (waveNum - 1) * 0.38f).coerceAtMost(7.5f)
    }
}

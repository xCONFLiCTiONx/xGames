package com.xgames.games.prismstack

import com.xgames.core.engine.GameDifficulty
import kotlin.math.pow
import kotlin.random.Random

data class ActivePiece(
    val type: TetrominoType,
    val x: Int,
    val y: Int,
    val rotation: Int = 0
) {
    fun absoluteCells(): List<CellOffset> =
        type.cells(rotation).map { CellOffset(x + it.x, y + it.y) }
}

sealed interface PrismStackEvent {
    data object Moved : PrismStackEvent
    data object Rotated : PrismStackEvent
    data object Held : PrismStackEvent
    data class HardDropped(
        val type: TetrominoType,
        val cellsX: List<Int>,
        val fromY: Int,
        val toY: Int
    ) : PrismStackEvent

    data class PieceLocked(val type: TetrominoType, val cells: List<CellOffset>) : PrismStackEvent
    data class LinesCleared(
        val clearedRows: List<Int>,
        val rowColors: Map<Int, List<TetrominoType>>,
        val pointsAwarded: Long,
        val isTSpin: Boolean,
        val isBackToBack: Boolean,
        val combo: Int
    ) : PrismStackEvent

    data class LevelUp(val newLevel: Int) : PrismStackEvent
    data class GameOver(val finalScore: Long, val lines: Int, val level: Int, val maxCombo: Int) : PrismStackEvent
}

/**
 * Pure, deterministic-capable classic falling-blocks engine implementing:
 * - Standard 10x20 visible board (+2 hidden buffer rows at top)
 * - 7-bag randomizer with 3-piece preview queue
 * - Hold slot (once per drop)
 * - Exact SRS wall kicks & T-Spin 3-corner detection
 * - Classic Lock Delay (500ms, max 15 move/rotate resets)
 * - Progressive level gravity curve, Back-to-Back & Combo scoring
 */
class PrismStackEngine(
    private val random: Random = Random.Default,
    var difficulty: GameDifficulty = GameDifficulty.PROGRESSIVE,
    var skillRating: Float = 0f,
    private val onEvent: (PrismStackEvent) -> Unit = {}
) {
    companion object {
        const val COLS = 10
        const val VISIBLE_ROWS = 20
        const val BUFFER_ROWS = 2
        const val TOTAL_ROWS = VISIBLE_ROWS + BUFFER_ROWS
        const val LOCK_DELAY_SEC = 0.50f
        const val MAX_LOCK_RESETS = 15
    }

    // board[row][col], row 0 is top hidden buffer, rows 2..21 are visible
    val board: Array<Array<TetrominoType?>> = Array(TOTAL_ROWS) { arrayOfNulls(COLS) }

    var activePiece: ActivePiece? = null
        private set
    var holdPiece: TetrominoType? = null
        private set
    var canHold: Boolean = true
        private set

    private val queue = ArrayDeque<TetrominoType>()

    var score: Long = 0L
        private set
    var lines: Int = 0
        private set
    var level: Int = 1
        private set
    var combo: Int = -1
        private set
    var maxCombo: Int = 0
        private set
    var backToBack: Boolean = false
        private set
    var isGameOver: Boolean = false
        private set
    var isPaused: Boolean = false
        private set

    // Visual-helpful timers
    var lockTimer: Float = 0f
        private set
    private var lockResetCount: Int = 0
    private var gravityAccum: Float = 0f
    private var lastActionWasRotation: Boolean = false

    // Line-clear flash hold (purely brief celebratory pause before rows collapse)
    var clearingRows: List<Int> = emptyList()
        private set
    var clearFlashTimer: Float = 0f
        private set

    init {
        reset()
    }

    fun reset() {
        for (r in 0 until TOTAL_ROWS) {
            for (c in 0 until COLS) {
                board[r][c] = null
            }
        }
        queue.clear()
        holdPiece = null
        canHold = true
        score = 0L
        lines = 0
        level = 1
        combo = -1
        maxCombo = 0
        backToBack = false
        isGameOver = false
        isPaused = false
        lockTimer = 0f
        lockResetCount = 0
        gravityAccum = 0f
        lastActionWasRotation = false
        clearingRows = emptyList()
        clearFlashTimer = 0f

        refillQueue()
        spawnNextPiece()
    }

    fun setPaused(paused: Boolean) {
        if (!isGameOver) {
            isPaused = paused
        }
    }

    fun nextPieces(count: Int = 3): List<TetrominoType> {
        refillQueue()
        return queue.take(count)
    }

    /**
     * Returns the lowest valid Y coordinate for the active piece (for ghost projection).
     */
    fun ghostY(): Int? {
        val piece = activePiece ?: return null
        var y = piece.y
        while (isValidPosition(piece.copy(y = y + 1))) {
            y++
        }
        return y
    }

    fun lockDelaySeconds(): Float = when (difficulty) {
        GameDifficulty.PROGRESSIVE -> (0.62f - skillRating * 0.08f - (level - 1) * 0.01f).coerceIn(0.48f, 0.64f)
        GameDifficulty.EASY -> 0.68f
        GameDifficulty.NORMAL -> LOCK_DELAY_SEC
        GameDifficulty.HARD -> 0.42f
    }

    /**
     * Normalized 0f..1f progress of lock delay when the piece is resting on a surface.
     */
    fun lockProgress(): Float {
        val piece = activePiece ?: return 0f
        if (!isOnGround(piece)) return 0f
        return (lockTimer / lockDelaySeconds()).coerceIn(0f, 1f)
    }

    /**
     * Returns highest occupied visible row index (0 = top danger, 20 = empty).
     */
    fun highestOccupiedVisibleRow(): Int {
        for (r in BUFFER_ROWS until TOTAL_ROWS) {
            if (board[r].any { it != null }) {
                return r - BUFFER_ROWS
            }
        }
        return VISIBLE_ROWS
    }

    /**
     * Advances gravity, lock delay, and brief line-clear flash animation.
     */
    fun tick(dtSeconds: Float) {
        if (isGameOver || isPaused) return
        val dt = dtSeconds.coerceIn(0f, 0.1f)

        // Handle brief line-clear flash before collapsing rows
        if (clearingRows.isNotEmpty()) {
            clearFlashTimer -= dt
            if (clearFlashTimer <= 0f) {
                collapseClearedRows()
                spawnNextPiece()
            }
            return
        }

        val piece = activePiece ?: return

        if (isOnGround(piece)) {
            lockTimer += dt
            if (lockTimer >= lockDelaySeconds()) {
                lockActivePiece()
            }
        } else {
            lockTimer = 0f
            val fallInterval = gravityIntervalSeconds(level)
            gravityAccum += dt
            while (gravityAccum >= fallInterval) {
                gravityAccum -= fallInterval
                val current = activePiece ?: break
                val moved = current.copy(y = current.y + 1)
                if (isValidPosition(moved)) {
                    activePiece = moved
                    lastActionWasRotation = false
                } else {
                    gravityAccum = 0f
                    break
                }
            }
        }
    }

    fun moveHorizontal(dx: Int): Boolean {
        if (isGameOver || isPaused || clearingRows.isNotEmpty()) return false
        val piece = activePiece ?: return false
        val moved = piece.copy(x = piece.x + dx)
        if (!isValidPosition(moved)) return false
        activePiece = moved
        lastActionWasRotation = false
        resetLockDelayIfGrounded()
        onEvent(PrismStackEvent.Moved)
        return true
    }

    fun softDrop(): Boolean {
        if (isGameOver || isPaused || clearingRows.isNotEmpty()) return false
        val piece = activePiece ?: return false
        val moved = piece.copy(y = piece.y + 1)
        if (!isValidPosition(moved)) return false
        activePiece = moved
        score += 1L
        gravityAccum = 0f
        lastActionWasRotation = false
        return true
    }

    fun hardDrop(): Int {
        if (isGameOver || isPaused || clearingRows.isNotEmpty()) return 0
        val piece = activePiece ?: return 0
        val startY = piece.y
        val targetY = ghostY() ?: return 0
        val distance = (targetY - startY).coerceAtLeast(0)
        val dropped = piece.copy(y = targetY)
        activePiece = dropped
        score += distance * 2L
        if (distance > 0) {
            lastActionWasRotation = false
        }
        val cellsX = dropped.absoluteCells().map { it.x }.distinct()
        onEvent(
            PrismStackEvent.HardDropped(
                type = dropped.type,
                cellsX = cellsX,
                fromY = startY - BUFFER_ROWS,
                toY = targetY - BUFFER_ROWS
            )
        )
        lockActivePiece()
        return distance
    }

    fun rotate(clockwise: Boolean = true): Boolean {
        if (isGameOver || isPaused || clearingRows.isNotEmpty()) return false
        val piece = activePiece ?: return false
        val fromRot = piece.rotation
        val toRot = if (clockwise) (fromRot + 1) % 4 else (fromRot + 3) % 4
        val kicks = SrsKickTable.getKicks(piece.type, fromRot, toRot)

        for (kick in kicks) {
            val candidate = piece.copy(
                x = piece.x + kick.x,
                y = piece.y + kick.y,
                rotation = toRot
            )
            if (isValidPosition(candidate)) {
                activePiece = candidate
                lastActionWasRotation = true
                resetLockDelayIfGrounded()
                onEvent(PrismStackEvent.Rotated)
                return true
            }
        }
        return false
    }

    fun hold(): Boolean {
        if (isGameOver || isPaused || clearingRows.isNotEmpty() || !canHold) return false
        val piece = activePiece ?: return false
        val previousHold = holdPiece
        holdPiece = piece.type
        canHold = false
        lockTimer = 0f
        lockResetCount = 0
        gravityAccum = 0f
        lastActionWasRotation = false

        if (previousHold == null) {
            spawnNextPiece()
        } else {
            spawnPiece(previousHold)
        }
        onEvent(PrismStackEvent.Held)
        return true
    }

    private fun resetLockDelayIfGrounded() {
        val piece = activePiece ?: return
        if (isOnGround(piece) && lockResetCount < MAX_LOCK_RESETS) {
            lockTimer = 0f
            lockResetCount++
        }
    }

    private fun isOnGround(piece: ActivePiece): Boolean =
        !isValidPosition(piece.copy(y = piece.y + 1))

    fun isValidPosition(piece: ActivePiece): Boolean {
        for (cell in piece.absoluteCells()) {
            if (cell.x < 0 || cell.x >= COLS || cell.y >= TOTAL_ROWS) return false
            if (cell.y >= 0 && board[cell.y][cell.x] != null) return false
        }
        return true
    }

    private fun lockActivePiece() {
        val piece = activePiece ?: return
        val cells = piece.absoluteCells()

        // Detect T-Spin before placing cells
        val isTSpin = detectTSpin(piece)

        var lockedAboveVisible = true
        for (cell in cells) {
            if (cell.y in 0 until TOTAL_ROWS && cell.x in 0 until COLS) {
                board[cell.y][cell.x] = piece.type
            }
            if (cell.y >= BUFFER_ROWS) {
                lockedAboveVisible = false
            }
        }

        onEvent(PrismStackEvent.PieceLocked(piece.type, cells.map { CellOffset(it.x, it.y - BUFFER_ROWS) }))

        activePiece = null
        canHold = true
        lockTimer = 0f
        lockResetCount = 0
        gravityAccum = 0f

        if (lockedAboveVisible) {
            triggerGameOver()
            return
        }

        val fullRows = (0 until TOTAL_ROWS).filter { r -> board[r].all { it != null } }
        if (fullRows.isNotEmpty()) {
            combo++
            if (combo > maxCombo) maxCombo = combo

            val rowColors = fullRows.associateWith { r ->
                board[r].mapNotNull { it }
            }

            val count = fullRows.size
            val isDifficult = count == 4 || isTSpin
            val basePoints = when {
                isTSpin && count == 1 -> 800L
                isTSpin && count == 2 -> 1200L
                isTSpin && count == 3 -> 1600L
                count == 1 -> 100L
                count == 2 -> 300L
                count == 3 -> 500L
                count >= 4 -> 800L
                else -> 0L
            }

            val b2bApplied = isDifficult && backToBack
            val b2bMultiplier = if (b2bApplied) 1.5 else 1.0
            val comboBonus = if (combo > 0) 50L * combo * level else 0L
            val awarded = (basePoints * level * b2bMultiplier).toLong() + comboBonus

            score += awarded
            lines += count
            backToBack = if (isDifficult) true else false

            val oldLevel = level
            val newLevel = (lines / 10) + 1
            if (newLevel > oldLevel) {
                level = newLevel
                onEvent(PrismStackEvent.LevelUp(newLevel))
            }

            clearingRows = fullRows
            clearFlashTimer = 0.14f

            onEvent(
                PrismStackEvent.LinesCleared(
                    clearedRows = fullRows.map { it - BUFFER_ROWS },
                    rowColors = rowColors.mapKeys { it.key - BUFFER_ROWS },
                    pointsAwarded = awarded,
                    isTSpin = isTSpin,
                    isBackToBack = b2bApplied,
                    combo = combo
                )
            )
        } else {
            combo = -1
            spawnNextPiece()
        }
    }

    private fun collapseClearedRows() {
        val toClear = clearingRows.toSet()
        clearingRows = emptyList()
        clearFlashTimer = 0f

        var writeRow = TOTAL_ROWS - 1
        for (readRow in TOTAL_ROWS - 1 downTo 0) {
            if (readRow !in toClear) {
                if (writeRow != readRow) {
                    board[writeRow] = board[readRow].copyOf()
                }
                writeRow--
            }
        }
        while (writeRow >= 0) {
            board[writeRow] = arrayOfNulls(COLS)
            writeRow--
        }
    }

    private fun detectTSpin(piece: ActivePiece): Boolean {
        if (piece.type != TetrominoType.T || !lastActionWasRotation) return false
        val cx = piece.x + 1
        val cy = piece.y + 1
        val corners = listOf(
            CellOffset(cx - 1, cy - 1),
            CellOffset(cx + 1, cy - 1),
            CellOffset(cx - 1, cy + 1),
            CellOffset(cx + 1, cy + 1)
        )
        val occupied = corners.count { c ->
            c.x < 0 || c.x >= COLS || c.y < 0 || c.y >= TOTAL_ROWS || board[c.y][c.x] != null
        }
        return occupied >= 3
    }

    private fun spawnNextPiece() {
        refillQueue()
        val next = queue.removeFirst()
        refillQueue()
        spawnPiece(next)
    }

    private fun spawnPiece(type: TetrominoType) {
        val spawnX = 3
        val spawnY = if (type == TetrominoType.I) BUFFER_ROWS - 1 else BUFFER_ROWS - 1
        val piece = ActivePiece(type = type, x = spawnX, y = spawnY, rotation = 0)
        if (!isValidPosition(piece)) {
            activePiece = piece
            triggerGameOver()
        } else {
            activePiece = piece
        }
    }

    private fun triggerGameOver() {
        if (isGameOver) return
        isGameOver = true
        onEvent(PrismStackEvent.GameOver(score, lines, level, maxCombo))
    }

    private fun refillQueue() {
        while (queue.size < 7) {
            val bag = TetrominoType.entries.toMutableList()
            bag.shuffle(random)
            queue.addAll(bag)
        }
    }

    /**
     * Difficulty-aware gravity curve: Progressive starts relaxed (1.08s) and scales smoothly
     * with both level and the player's per-game skill rating.
     */
    fun gravityIntervalSeconds(lvl: Int): Float {
        val clamped = lvl.coerceIn(1, 20)
        return when (difficulty) {
            GameDifficulty.PROGRESSIVE -> {
                val startBase = 1.08f - skillRating * 0.22f
                val seconds = (0.87 - (clamped - 1) * 0.006).pow((clamped - 1).toDouble()) * startBase
                seconds.toFloat().coerceAtLeast(0.055f)
            }
            GameDifficulty.EASY -> {
                val seconds = (0.90 - (clamped - 1) * 0.004).pow((clamped - 1).toDouble()) * 1.18
                seconds.toFloat().coerceAtLeast(0.18f)
            }
            GameDifficulty.NORMAL -> {
                val seconds = (0.85 - (clamped - 1) * 0.007).pow((clamped - 1).toDouble()) * 0.85
                seconds.toFloat().coerceAtLeast(0.045f)
            }
            GameDifficulty.HARD -> {
                val effective = (clamped + 4).coerceAtMost(20)
                val seconds = (0.83 - (effective - 1) * 0.008).pow((effective - 1).toDouble()) * 0.72
                seconds.toFloat().coerceAtLeast(0.035f)
            }
        }
    }
}

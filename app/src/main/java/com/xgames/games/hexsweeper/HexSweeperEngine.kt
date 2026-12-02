package com.xgames.games.hexsweeper

import com.xgames.core.engine.GameDifficulty
import kotlin.math.hypot
import kotlin.random.Random

enum class TileState {
    COVERED,
    REVEALED,
    FLAGGED
}

data class SweepTile(
    val row: Int,
    val col: Int,
    var hasMine: Boolean = false,
    var adjacentMines: Int = 0,
    var state: TileState = TileState.COVERED,
    var revealDelay: Float = 0f,
    var revealProgress: Float = 0f,
    var detonated: Boolean = false
)

sealed interface HexSweeperEvent {
    data class TilesRevealed(val count: Int, val originCol: Int, val originRow: Int, val isCascade: Boolean) : HexSweeperEvent
    data class FlagToggled(val col: Int, val row: Int, val flagged: Boolean) : HexSweeperEvent
    data class MineDetonated(val col: Int, val row: Int) : HexSweeperEvent
    data class SectorCleared(val sector: Int, val bonusPoints: Long, val elapsedSec: Float) : HexSweeperEvent
    data class GameOver(val finalScore: Long, val sectorsCleared: Int, val tilesCleared: Int) : HexSweeperEvent
}

/**
 * Pure classic Minesweeper engine with:
 * - Guaranteed safe first tap (opens a zero-mine starter pocket)
 * - Cascading flood-fill reveal with distance-based sonar wave animation
 * - Classic chord-reveal on numbered tiles when adjacent flags match count
 * - Progressive Difficulty scaling grid dimensions & mine count smoothly
 */
class HexSweeperEngine(
    private val random: Random = Random.Default,
    var difficulty: GameDifficulty = GameDifficulty.PROGRESSIVE,
    var skillRating: Float = 0f,
    private val onEvent: (HexSweeperEvent) -> Unit = {}
) {
    var cols: Int = 8
        private set
    var rows: Int = 10
        private set
    var totalMines: Int = 10
        private set

    var tiles: Array<Array<SweepTile>> = emptyArray()
        private set

    var minesPlaced: Boolean = false
        private set
    var flagMode: Boolean = false

    var score: Long = 0L
        private set
    var sector: Int = 1
        private set
    var sectorsCleared: Int = 0
        private set
    var totalTilesCleared: Int = 0
        private set
    var elapsedSeconds: Float = 0f
        private set

    var isSectorWon: Boolean = false
        private set
    var isGameOver: Boolean = false
        private set
    var isPaused: Boolean = false
        private set

    init {
        resetRun()
    }

    fun resetRun() {
        score = 0L
        sector = 1
        sectorsCleared = 0
        totalTilesCleared = 0
        isGameOver = false
        isPaused = false
        startSector(1)
    }

    fun advanceToNextSector() {
        sector++
        startSector(sector)
    }

    fun startSector(sectorNum: Int) {
        val (c, r, m) = boardSpec(sectorNum)
        cols = c
        rows = r
        totalMines = m
        tiles = Array(rows) { row ->
            Array(cols) { col ->
                SweepTile(row = row, col = col)
            }
        }
        minesPlaced = false
        elapsedSeconds = 0f
        isSectorWon = false
        isGameOver = false
    }

    fun setPaused(paused: Boolean) {
        if (!isGameOver) isPaused = paused
    }

    fun flagsRemaining(): Int {
        var flagged = 0
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                if (tiles[r][c].state == TileState.FLAGGED) flagged++
            }
        }
        return totalMines - flagged
    }

    fun tick(dtSeconds: Float) {
        if (isPaused) return
        val dt = dtSeconds.coerceIn(0f, 0.05f)

        if (minesPlaced && !isGameOver && !isSectorWon) {
            elapsedSeconds += dt
        }

        // Advance sonar reveal cascade animations
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val t = tiles[r][c]
                if (t.state == TileState.REVEALED && t.revealProgress < 1f) {
                    if (t.revealDelay > 0f) {
                        t.revealDelay = (t.revealDelay - dt).coerceAtLeast(0f)
                    } else {
                        t.revealProgress = (t.revealProgress + dt * 6.5f).coerceAtMost(1f)
                    }
                }
            }
        }
    }

    fun tapTile(col: Int, row: Int) {
        if (isGameOver || isPaused || isSectorWon) return
        if (row !in 0 until rows || col !in 0 until cols) return

        val tile = tiles[row][col]
        if (flagMode && tile.state != TileState.REVEALED) {
            toggleFlag(col, row)
            return
        }

        when (tile.state) {
            TileState.FLAGGED -> return // Protect flagged tiles from accidental taps
            TileState.REVEALED -> {
                // Classic chord reveal if adjacent flag count equals adjacentMines
                if (tile.adjacentMines > 0) {
                    chordReveal(col, row)
                }
            }
            TileState.COVERED -> {
                if (!minesPlaced) {
                    placeMinesAvoiding(col, row)
                    minesPlaced = true
                }
                revealFrom(col, row)
            }
        }
    }

    fun toggleFlag(col: Int, row: Int): Boolean {
        if (isGameOver || isPaused || isSectorWon) return false
        if (row !in 0 until rows || col !in 0 until cols) return false
        val tile = tiles[row][col]
        if (tile.state == TileState.REVEALED) return false

        val nowFlagged = tile.state != TileState.FLAGGED
        tile.state = if (nowFlagged) TileState.FLAGGED else TileState.COVERED
        onEvent(HexSweeperEvent.FlagToggled(col, row, nowFlagged))
        return true
    }

    private fun chordReveal(col: Int, row: Int) {
        val center = tiles[row][col]
        val neighbors = neighborsOf(col, row)
        val adjacentFlags = neighbors.count { it.state == TileState.FLAGGED }
        if (adjacentFlags != center.adjacentMines) return

        val toOpen = neighbors.filter { it.state == TileState.COVERED }
        if (toOpen.isEmpty()) return

        for (n in toOpen) {
            if (isGameOver || isSectorWon) break
            revealFrom(n.col, n.row)
        }
    }

    private fun revealFrom(startCol: Int, startRow: Int) {
        val start = tiles[startRow][startCol]
        if (start.state != TileState.COVERED) return

        if (start.hasMine) {
            start.state = TileState.REVEALED
            start.revealProgress = 1f
            start.detonated = true
            revealAllMines()
            isGameOver = true
            onEvent(HexSweeperEvent.MineDetonated(startCol, startRow))
            onEvent(HexSweeperEvent.GameOver(score, sectorsCleared, totalTilesCleared))
            return
        }

        // BFS flood fill for classic zero-adjacent cascades
        val queue = ArrayDeque<SweepTile>()
        start.state = TileState.REVEALED
        start.revealDelay = 0f
        start.revealProgress = 0.05f
        queue.addLast(start)

        var newlyRevealed = 0
        while (queue.isNotEmpty()) {
            val curr = queue.removeFirst()
            newlyRevealed++
            if (curr.adjacentMines == 0) {
                for (n in neighborsOf(curr.col, curr.row)) {
                    if (n.state == TileState.COVERED && !n.hasMine) {
                        n.state = TileState.REVEALED
                        val dist = hypot((n.col - startCol).toDouble(), (n.row - startRow).toDouble()).toFloat()
                        n.revealDelay = (dist * 0.028f).coerceAtMost(0.32f)
                        n.revealProgress = 0.01f
                        queue.addLast(n)
                    }
                }
            }
        }

        totalTilesCleared += newlyRevealed
        score += newlyRevealed * 15L
        onEvent(
            HexSweeperEvent.TilesRevealed(
                count = newlyRevealed,
                originCol = startCol,
                originRow = startRow,
                isCascade = newlyRevealed >= 4
            )
        )

        checkVictory()
    }

    private fun checkVictory() {
        var remainingSafe = 0
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val t = tiles[r][c]
                if (!t.hasMine && t.state != TileState.REVEALED) {
                    remainingSafe++
                }
            }
        }
        if (remainingSafe == 0) {
            // Auto-flag all remaining mines on victory
            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    val t = tiles[r][c]
                    if (t.hasMine) t.state = TileState.FLAGGED
                }
            }
            isSectorWon = true
            sectorsCleared++
            val speedBonus = (300L - (elapsedSeconds * 3f).toLong()).coerceAtLeast(50L)
            val sectorBonus = 250L * sector + speedBonus
            score += sectorBonus
            onEvent(HexSweeperEvent.SectorCleared(sector, sectorBonus, elapsedSeconds))
        }
    }

    private fun revealAllMines() {
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val t = tiles[r][c]
                if (t.hasMine) {
                    t.state = TileState.REVEALED
                    t.revealDelay = 0f
                    t.revealProgress = 1f
                }
            }
        }
    }

    private fun placeMinesAvoiding(safeCol: Int, safeRow: Int) {
        val candidates = ArrayList<Pair<Int, Int>>()
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                // Exclude tapped tile + its 8 immediate neighbors for a clean opening pocket
                if (kotlin.math.abs(r - safeRow) <= 1 && kotlin.math.abs(c - safeCol) <= 1) continue
                candidates.add(r to c)
            }
        }
        candidates.shuffle(random)
        val count = totalMines.coerceAtMost(candidates.size)
        for (i in 0 until count) {
            val (r, c) = candidates[i]
            tiles[r][c].hasMine = true
        }
        totalMines = count

        // Precompute classic 8-neighbor mine counts
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                tiles[r][c].adjacentMines = neighborsOf(c, r).count { it.hasMine }
            }
        }
    }

    private fun neighborsOf(col: Int, row: Int): List<SweepTile> {
        val list = ArrayList<SweepTile>(8)
        for (dr in -1..1) {
            for (dc in -1..1) {
                if (dr == 0 && dc == 0) continue
                val nr = row + dr
                val nc = col + dc
                if (nr in 0 until rows && nc in 0 until cols) {
                    list.add(tiles[nr][nc])
                }
            }
        }
        return list
    }

    /**
     * Difficulty-aware board dimensions (cols, rows, mines):
     * Progressive starts super approachable (8x10, 10 mines) and scales gently with sector & skill.
     */
    fun boardSpec(sectorNum: Int): Triple<Int, Int, Int> = when (difficulty) {
        GameDifficulty.EASY -> Triple(8, 10, 10)
        GameDifficulty.NORMAL -> Triple(9, 12, 18)
        GameDifficulty.HARD -> Triple(10, 14, 30)
        GameDifficulty.PROGRESSIVE -> {
            val progIndex = (sectorNum - 1) + (skillRating * 3f).toInt()
            when {
                progIndex <= 0 -> Triple(8, 10, 10)
                progIndex == 1 -> Triple(8, 11, 13)
                progIndex == 2 -> Triple(9, 12, 17)
                progIndex == 3 -> Triple(9, 13, 21)
                else -> Triple(10, 14, (24 + (progIndex - 4) * 2).coerceAtMost(32))
            }
        }
    }
}

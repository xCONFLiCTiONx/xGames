package com.xgames.games.prismstack

import androidx.compose.ui.graphics.Color
import com.xgames.core.theme.XColors

data class CellOffset(val x: Int, val y: Int)

enum class TetrominoType(
    val color: Color,
    val highlightColor: Color,
    val coreColor: Color,
    val states: List<List<CellOffset>>
) {
    I(
        color = XColors.NeonCyan,
        highlightColor = Color(0xFFA5F3FC),
        coreColor = Color(0xFF0E7490),
        states = listOf(
            listOf(CellOffset(0, 1), CellOffset(1, 1), CellOffset(2, 1), CellOffset(3, 1)),
            listOf(CellOffset(2, 0), CellOffset(2, 1), CellOffset(2, 2), CellOffset(2, 3)),
            listOf(CellOffset(0, 2), CellOffset(1, 2), CellOffset(2, 2), CellOffset(3, 2)),
            listOf(CellOffset(1, 0), CellOffset(1, 1), CellOffset(1, 2), CellOffset(1, 3))
        )
    ),
    O(
        color = XColors.NeonGold,
        highlightColor = Color(0xFFFEF08A),
        coreColor = Color(0xFFB45309),
        states = listOf(
            listOf(CellOffset(1, 0), CellOffset(2, 0), CellOffset(1, 1), CellOffset(2, 1)),
            listOf(CellOffset(1, 0), CellOffset(2, 0), CellOffset(1, 1), CellOffset(2, 1)),
            listOf(CellOffset(1, 0), CellOffset(2, 0), CellOffset(1, 1), CellOffset(2, 1)),
            listOf(CellOffset(1, 0), CellOffset(2, 0), CellOffset(1, 1), CellOffset(2, 1))
        )
    ),
    T(
        color = XColors.NeonViolet,
        highlightColor = Color(0xFFE9D5FF),
        coreColor = Color(0xFF6B21A8),
        states = listOf(
            listOf(CellOffset(1, 0), CellOffset(0, 1), CellOffset(1, 1), CellOffset(2, 1)),
            listOf(CellOffset(1, 0), CellOffset(1, 1), CellOffset(2, 1), CellOffset(1, 2)),
            listOf(CellOffset(0, 1), CellOffset(1, 1), CellOffset(2, 1), CellOffset(1, 2)),
            listOf(CellOffset(1, 0), CellOffset(0, 1), CellOffset(1, 1), CellOffset(1, 2))
        )
    ),
    S(
        color = XColors.NeonEmerald,
        highlightColor = Color(0xFFA7F3D0),
        coreColor = Color(0xFF047857),
        states = listOf(
            listOf(CellOffset(1, 0), CellOffset(2, 0), CellOffset(0, 1), CellOffset(1, 1)),
            listOf(CellOffset(1, 0), CellOffset(1, 1), CellOffset(2, 1), CellOffset(2, 2)),
            listOf(CellOffset(1, 1), CellOffset(2, 1), CellOffset(0, 2), CellOffset(1, 2)),
            listOf(CellOffset(0, 0), CellOffset(0, 1), CellOffset(1, 1), CellOffset(1, 2))
        )
    ),
    Z(
        color = XColors.NeonRose,
        highlightColor = Color(0xFFFECDD3),
        coreColor = Color(0xFFBE123C),
        states = listOf(
            listOf(CellOffset(0, 0), CellOffset(1, 0), CellOffset(1, 1), CellOffset(2, 1)),
            listOf(CellOffset(2, 0), CellOffset(1, 1), CellOffset(2, 1), CellOffset(1, 2)),
            listOf(CellOffset(0, 1), CellOffset(1, 1), CellOffset(1, 2), CellOffset(2, 2)),
            listOf(CellOffset(1, 0), CellOffset(0, 1), CellOffset(1, 1), CellOffset(0, 2))
        )
    ),
    J(
        color = XColors.NeonCobalt,
        highlightColor = Color(0xFFBFDBFE),
        coreColor = Color(0xFF1D4ED8),
        states = listOf(
            listOf(CellOffset(0, 0), CellOffset(0, 1), CellOffset(1, 1), CellOffset(2, 1)),
            listOf(CellOffset(1, 0), CellOffset(2, 0), CellOffset(1, 1), CellOffset(1, 2)),
            listOf(CellOffset(0, 1), CellOffset(1, 1), CellOffset(2, 1), CellOffset(2, 2)),
            listOf(CellOffset(1, 0), CellOffset(1, 1), CellOffset(0, 2), CellOffset(1, 2))
        )
    ),
    L(
        color = XColors.Accent,
        highlightColor = XColors.AccentBright,
        coreColor = Color(0xFF9A3412),
        states = listOf(
            listOf(CellOffset(2, 0), CellOffset(0, 1), CellOffset(1, 1), CellOffset(2, 1)),
            listOf(CellOffset(1, 0), CellOffset(1, 1), CellOffset(1, 2), CellOffset(2, 2)),
            listOf(CellOffset(0, 1), CellOffset(1, 1), CellOffset(2, 1), CellOffset(0, 2)),
            listOf(CellOffset(0, 0), CellOffset(1, 0), CellOffset(1, 1), CellOffset(1, 2))
        )
    );

    fun cells(rotation: Int): List<CellOffset> = states[((rotation % 4) + 4) % 4]
}

/**
 * Standard Super Rotation System (SRS) wall-kick tables (screen Y-down coordinates).
 */
object SrsKickTable {
    // JLSTZ kicks (dx, dy where +dy is downward)
    private val jlstzKicks: Map<Pair<Int, Int>, List<CellOffset>> = mapOf(
        (0 to 1) to listOf(CellOffset(0, 0), CellOffset(-1, 0), CellOffset(-1, -1), CellOffset(0, 2), CellOffset(-1, 2)),
        (1 to 0) to listOf(CellOffset(0, 0), CellOffset(1, 0), CellOffset(1, 1), CellOffset(0, -2), CellOffset(1, -2)),
        (1 to 2) to listOf(CellOffset(0, 0), CellOffset(1, 0), CellOffset(1, 1), CellOffset(0, -2), CellOffset(1, -2)),
        (2 to 1) to listOf(CellOffset(0, 0), CellOffset(-1, 0), CellOffset(-1, -1), CellOffset(0, 2), CellOffset(-1, 2)),
        (2 to 3) to listOf(CellOffset(0, 0), CellOffset(1, 0), CellOffset(1, -1), CellOffset(0, 2), CellOffset(1, 2)),
        (3 to 2) to listOf(CellOffset(0, 0), CellOffset(-1, 0), CellOffset(-1, 1), CellOffset(0, -2), CellOffset(-1, -2)),
        (3 to 0) to listOf(CellOffset(0, 0), CellOffset(-1, 0), CellOffset(-1, 1), CellOffset(0, -2), CellOffset(-1, -2)),
        (0 to 3) to listOf(CellOffset(0, 0), CellOffset(1, 0), CellOffset(1, -1), CellOffset(0, 2), CellOffset(1, 2))
    )

    // I-piece kicks
    private val iKicks: Map<Pair<Int, Int>, List<CellOffset>> = mapOf(
        (0 to 1) to listOf(CellOffset(0, 0), CellOffset(-2, 0), CellOffset(1, 0), CellOffset(-2, 1), CellOffset(1, -2)),
        (1 to 0) to listOf(CellOffset(0, 0), CellOffset(2, 0), CellOffset(-1, 0), CellOffset(2, -1), CellOffset(-1, 2)),
        (1 to 2) to listOf(CellOffset(0, 0), CellOffset(-1, 0), CellOffset(2, 0), CellOffset(-1, -2), CellOffset(2, 1)),
        (2 to 1) to listOf(CellOffset(0, 0), CellOffset(1, 0), CellOffset(-2, 0), CellOffset(1, 2), CellOffset(-2, -1)),
        (2 to 3) to listOf(CellOffset(0, 0), CellOffset(2, 0), CellOffset(-1, 0), CellOffset(2, -1), CellOffset(-1, 2)),
        (3 to 2) to listOf(CellOffset(0, 0), CellOffset(-2, 0), CellOffset(1, 0), CellOffset(-2, 1), CellOffset(1, -2)),
        (3 to 0) to listOf(CellOffset(0, 0), CellOffset(1, 0), CellOffset(-2, 0), CellOffset(1, 2), CellOffset(-2, -1)),
        (0 to 3) to listOf(CellOffset(0, 0), CellOffset(-1, 0), CellOffset(2, 0), CellOffset(-1, -2), CellOffset(2, 1))
    )

    fun getKicks(type: TetrominoType, fromRotation: Int, toRotation: Int): List<CellOffset> {
        if (type == TetrominoType.O) return listOf(CellOffset(0, 0))
        val table = if (type == TetrominoType.I) iKicks else jlstzKicks
        return table[fromRotation to toRotation] ?: listOf(CellOffset(0, 0))
    }
}

package com.xgames.core.engine

/**
 * Difficulty modes available across all xGames titles.
 * Default is [PROGRESSIVE]: starts easy and ramps smoothly with both in-run progress
 * and the player's learned per-game skill rating.
 */
enum class GameDifficulty(
    val storageKey: String,
    val label: String,
    val shortLabel: String,
    val description: String
) {
    PROGRESSIVE(
        storageKey = "progressive",
        label = "Progressive",
        shortLabel = "PROG",
        description = "Starts easy & adapts smoothly to your skill per game (Default)."
    ),
    EASY(
        storageKey = "easy",
        label = "Easy",
        shortLabel = "EASY",
        description = "Relaxed pace, generous timers, and forgiving speed caps."
    ),
    NORMAL(
        storageKey = "normal",
        label = "Normal",
        shortLabel = "NORM",
        description = "Classic balanced arcade speed from the start."
    ),
    HARD(
        storageKey = "hard",
        label = "Hard",
        shortLabel = "HARD",
        description = "Fast, relentless arcade challenge right out of the gate."
    );

    companion object {
        fun fromKey(key: String?): GameDifficulty =
            entries.firstOrNull { it.storageKey == key } ?: PROGRESSIVE
    }
}

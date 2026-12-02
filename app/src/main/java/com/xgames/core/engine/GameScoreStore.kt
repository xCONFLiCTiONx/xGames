package com.xgames.core.engine

import android.content.Context
import android.content.SharedPreferences

/**
 * Local persistent storage for per-game high scores, stats, and global player settings.
 */
class GameScoreStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("xgames_store", Context.MODE_PRIVATE)

    var soundEnabled: Boolean
        get() = prefs.getBoolean(KEY_SOUND_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_SOUND_ENABLED, value).apply()

    var hapticsEnabled: Boolean
        get() = prefs.getBoolean(KEY_HAPTICS_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_HAPTICS_ENABLED, value).apply()

    var showArcadeControls: Boolean
        get() = prefs.getBoolean(KEY_ARCADE_CONTROLS, true)
        set(value) = prefs.edit().putBoolean(KEY_ARCADE_CONTROLS, value).apply()

    var difficulty: GameDifficulty
        get() = GameDifficulty.fromKey(prefs.getString(KEY_DIFFICULTY, GameDifficulty.PROGRESSIVE.storageKey))
        set(value) = prefs.edit().putString(KEY_DIFFICULTY, value.storageKey).apply()

    /**
     * Per-game adaptive skill rating in [0.0f..1.0f].
     * Starts at 0.0f (easy beginner pace) and grows smoothly as the player achieves higher runs.
     */
    fun getSkillRating(gameId: String): Float =
        prefs.getFloat("skill_rating_$gameId", 0f).coerceIn(0f, 1f)

    /**
     * Updates the player's per-game skill rating gently using an exponential moving average
     * biased upward on strong runs, so progressive difficulty ramps smoothly without sudden spikes.
     */
    fun recordSkillRun(gameId: String, normalizedPerformance: Float) {
        val perf = normalizedPerformance.coerceIn(0f, 1f)
        val current = getSkillRating(gameId)
        val alpha = if (perf > current) 0.22f else 0.08f
        val updated = (current + (perf - current) * alpha).coerceIn(0f, 1f)
        prefs.edit().putFloat("skill_rating_$gameId", updated).apply()
    }

    fun resetAllSkillRatings(gameIds: List<String>) {
        val editor = prefs.edit()
        gameIds.forEach { editor.putFloat("skill_rating_$it", 0f) }
        editor.apply()
    }

    fun getHighScore(gameId: String): Long =
        prefs.getLong("high_score_$gameId", 0L)

    fun recordScore(gameId: String, score: Long): Boolean {
        val currentBest = getHighScore(gameId)
        val totalPlays = getPlayCount(gameId) + 1
        val editor = prefs.edit()
            .putInt("play_count_$gameId", totalPlays)
        val isNewRecord = score > currentBest
        if (isNewRecord) {
            editor.putLong("high_score_$gameId", score)
        }
        editor.apply()
        return isNewRecord
    }

    fun getPlayCount(gameId: String): Int =
        prefs.getInt("play_count_$gameId", 0)

    fun getBestLines(gameId: String): Int =
        prefs.getInt("best_lines_$gameId", 0)

    fun recordBestLines(gameId: String, lines: Int) {
        if (lines > getBestLines(gameId)) {
            prefs.edit().putInt("best_lines_$gameId", lines).apply()
        }
    }

    fun getTotalPlays(gameIds: List<String>): Int =
        gameIds.sumOf { getPlayCount(it) }

    companion object {
        private const val KEY_SOUND_ENABLED = "pref_sound_enabled"
        private const val KEY_HAPTICS_ENABLED = "pref_haptics_enabled"
        private const val KEY_ARCADE_CONTROLS = "pref_arcade_controls"
        private const val KEY_DIFFICULTY = "pref_difficulty"
    }
}

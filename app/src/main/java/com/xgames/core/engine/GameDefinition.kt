package com.xgames.core.engine

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Shared runtime services passed into every game in the xGames collection.
 */
data class GameHostContext(
    val scoreStore: GameScoreStore,
    val audio: SynthAudioEngine,
    val haptics: HapticsHelper,
    val onExitToHub: () -> Unit
)

enum class GameIconType {
    PRISM_STACK,
    NEON_SERPENT,
    PRISM_BREAKER,
    CYBER_MAZE,
    VOID_INVADERS,
    HEX_SWEEPER
}

/**
 * Plugin descriptor for a game inside xGames.
 * To add a new game to xGames:
 * 1. Create its package under `com.xgames.games.<gamename>`
 * 2. Register a [GameDefinition] entry in `GameRegistry.games`
 */
data class GameDefinition(
    val id: String,
    val title: String,
    val classicInspiration: String,
    val tagline: String,
    val accentColor: Color,
    val secondaryColor: Color,
    val badge: String,
    val iconType: GameIconType,
    val isPlayable: Boolean,
    val screen: (@Composable (GameHostContext) -> Unit)? = null
)

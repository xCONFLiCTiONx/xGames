package com.xgames.registry

import com.xgames.core.engine.GameDefinition
import com.xgames.core.engine.GameIconType
import com.xgames.core.theme.XColors
import com.xgames.games.cybermaze.CyberMazeScreen
import com.xgames.games.hexsweeper.HexSweeperScreen
import com.xgames.games.neonserpent.NeonSerpentScreen
import com.xgames.games.prismbreaker.PrismBreakerScreen
import com.xgames.games.prismstack.PrismStackScreen
import com.xgames.games.voidinvaders.VoidInvadersScreen

/**
 * Central plugin registry for all games in the xGames collection.
 *
 * Adding a new game later is a 2-step process:
 *  1. Implement the game inside `com.xgames.games.<yourgame>`
 *  2. Flip `isPlayable = true` and attach its `screen` composable (or add a new [GameDefinition]) here.
 */
object GameRegistry {
    val games: List<GameDefinition> = listOf(
        GameDefinition(
            id = "prism_stack",
            title = "PRISM STACK",
            classicInspiration = "Classic Falling Blocks",
            tagline = "Exact SRS & 7-bag gameplay inside a luminous obsidian crystal chamber with plasma trails, shockwaves & synth harmonics.",
            accentColor = XColors.Accent,
            secondaryColor = XColors.NeonCyan,
            badge = "PLAYABLE · #01",
            iconType = GameIconType.PRISM_STACK,
            isPlayable = true,
            screen = { host -> PrismStackScreen(host = host) }
        ),
        GameDefinition(
            id = "neon_serpent",
            title = "NEON SERPENT",
            classicInspiration = "Classic Snake",
            tagline = "Exact grid-based Snake reimagined as a 120fps bioluminescent plasma ribbon with magnetic pulse orbs, digest waves & overdrive bonuses.",
            accentColor = XColors.NeonEmerald,
            secondaryColor = XColors.NeonCyan,
            badge = "PLAYABLE · #02",
            iconType = GameIconType.NEON_SERPENT,
            isPlayable = true,
            screen = { host -> NeonSerpentScreen(host = host) }
        ),
        GameDefinition(
            id = "prism_breaker",
            title = "PRISM BREAKER",
            classicInspiration = "Classic Breakout",
            tagline = "Exact Breakout deflection physics with fracturing crystal bricks, volumetric plasma comets, multi-ball, wide paddle & plasma overdrive.",
            accentColor = XColors.NeonCyan,
            secondaryColor = XColors.Accent,
            badge = "PLAYABLE · #03",
            iconType = GameIconType.PRISM_BREAKER,
            isPlayable = true,
            screen = { host -> PrismBreakerScreen(host = host) }
        ),
        GameDefinition(
            id = "cyber_maze",
            title = "CYBER MAZE",
            classicInspiration = "Classic Maze Chase",
            tagline = "Exact Pac-Maze gameplay inside a laser-etched obsidian labyrinth with 4 distinct Hunter AIs, warp tunnels & Overdrive power surges.",
            accentColor = XColors.NeonGold,
            secondaryColor = XColors.NeonViolet,
            badge = "PLAYABLE · #04",
            iconType = GameIconType.CYBER_MAZE,
            isPlayable = true,
            screen = { host -> CyberMazeScreen(host = host) }
        ),
        GameDefinition(
            id = "void_invaders",
            title = "VOID INVADERS",
            classicInspiration = "Classic Space Invaders",
            tagline = "Exact Space Invaders formation warfare reimagined with geometric neon fleets, destructible holographic shields & twin-ion interceptors.",
            accentColor = XColors.NeonViolet,
            secondaryColor = XColors.NeonRose,
            badge = "PLAYABLE · #05",
            iconType = GameIconType.VOID_INVADERS,
            isPlayable = true,
            screen = { host -> VoidInvadersScreen(host = host) }
        ),
        GameDefinition(
            id = "hex_sweeper",
            title = "HEX SWEEPER",
            classicInspiration = "Classic Minesweeper",
            tagline = "Exact Minesweeper logic with guaranteed safe first-tap pockets, sonar cascade reveals, chord-sweeping & laser flag beacons.",
            accentColor = XColors.NeonRose,
            secondaryColor = XColors.AccentBright,
            badge = "PLAYABLE · #06",
            iconType = GameIconType.HEX_SWEEPER,
            isPlayable = true,
            screen = { host -> HexSweeperScreen(host = host) }
        )
    )

    fun findById(id: String): GameDefinition? = games.firstOrNull { it.id == id }
}

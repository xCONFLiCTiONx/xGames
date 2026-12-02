# xGames

**Classic gameplay. Completely reimagined.**

`xGames` is a modular Android arcade collection built with Kotlin and Jetpack Compose. Every game preserves the exact, timeless mechanics of a classic game while elevating the visuals, feel, lighting, particles, procedural synth audio, and haptics into a modern dark-obsidian experience.

## Collection

| # | Title | Classic Inspiration | Status |
|---|---|---|---|
| 01 | **PRISM STACK** | Classic Falling Blocks (Tetris) | **Playable** |
| 02 | **NEON SERPENT** | Classic Snake | **Playable** |
| 03 | **PRISM BREAKER** | Classic Breakout | **Playable** |
| 04 | **CYBER MAZE** | Classic Maze Chase | **Playable** |
| 05 | **VOID INVADERS** | Classic Space Invaders | **Playable** |
| 06 | **HEX SWEEPER** | Classic Minesweeper | **Playable** |

### #01 — PRISM STACK
- **Exact Classic Gameplay**: 10×20 playfield, 7-bag fair randomizer, Super Rotation System (SRS) wall kicks, T-Spin detection, Hold piece, Next 3 preview, Ghost piece, 500ms Lock Delay, Back-to-Back & Combo scoring, and a 20-level speed curve.
- **Reimagined Craft**: Multi-layered luminous crystal blocks, obsidian chamber with reactive piece-tinted ambient glow, hard-drop plasma beams, crystal shatter physics particles, shockwave rings, danger-zone pulse, procedural `AudioTrack` synth sound effects, and tuned Android haptics.
- **Dual Controls**: Intuitive direct touch gestures (tap to rotate, drag to slide/soft-drop, flick down to hard-drop, swipe up to hold) plus an optional tactile arcade pad with DAS/ARR press-and-hold auto-repeat.

## Modular Architecture (Adding New Games)

```
app/src/main/java/com/xgames/
├── core/
│   ├── theme/        # Obsidian + Warm Orange design tokens
│   ├── engine/       # GameDefinition, GameScoreStore, SynthAudioEngine, HapticsHelper, VisualFxEngine
│   └── ui/           # Shared top bar, stat pills, pause & game-over overlays
├── registry/
│   └── GameRegistry.kt   # Single plug-in catalog for all games
├── hub/
│   └── ArcadeHubScreen.kt
└── games/
    └── prismstack/       # Self-contained game package
```

To add a new game:
1. Create a package under `com.xgames.games.<gamename>/` with its pure engine, Canvas renderer, and screen composable.
2. Register it (or enable its vault entry) in `com.xgames.registry.GameRegistry`.

## Building

Run the Release build script (runs unit tests + builds the minified Release APK):

```powershell
.\.build.ps1
```

To build, install, and launch directly on a connected Android device or emulator via `adb`:

```powershell
.\.build.ps1 -Run
```

Additional flags: `-Install`, `-Launch`, `-NoBuild`, `-Device <serial>`, `-Configuration Debug`.

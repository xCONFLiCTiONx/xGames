# xGames

**xGames is a modular, ad-free offline Android arcade collection that reimagines six timeless classic games with luminous dark-obsidian visuals, particle physics, procedural synth audio, and tuned haptics.**

Built natively with Kotlin and Jetpack Compose, xGames preserves the exact mechanics that made the originals legendary—like Super Rotation System wall kicks, 7-bag randomization, and true maze-hunter AI—while elevating every frame with custom Canvas lighting, shockwaves, and responsive touch + arcade controls.

---

## Why xGames?

- **Mobile classic-game clones are ruined by ads and trackers** — most store versions bury simple arcade gameplay under interstitial popups, energy timers, and analytics SDKs.
- **Sloppy physics break muscle memory** — cheap remakes drop authentic rules like SRS wall kicks, lock delay, or guaranteed safe first taps.
- **Static flat UIs feel lifeless on modern screens** — classic games deserve crisp high-refresh visuals, reactive glow, and tactile feedback.
- **xGames delivers pure arcade craft offline** — six complete playable classics in one lightweight Kotlin/Compose app with zero ads, zero network permissions, and a plug-in architecture built for expansion.

---

## Key Features

- **Six Complete Playable Classics** — Jump straight into **PRISM STACK** (Falling Blocks), **NEON SERPENT** (Snake), **PRISM BREAKER** (Breakout), **CYBER MAZE** (Maze Chase), **VOID INVADERS** (Space Invaders), and **HEX SWEEPER** (Minesweeper) from a unified Arcade Hub.
- **Authentic Classic Mechanics** — Every title honors the original ruleset, including PRISM STACK's 10×20 playfield, 7-bag fair randomizer, SRS wall kicks, T-Spin detection, Hold/Next 3/Ghost pieces, 500ms Lock Delay, and 20-level speed curve, plus HEX SWEEPER's guaranteed safe first-tap pockets and chord-sweeping.
- **Luminous Obsidian Visuals & Particle FX** — Custom Jetpack Compose Canvas rendering with crystal blocks, bioluminescent plasma trails, fracturing bricks, shockwave rings, danger-zone pulses, and reactive ambient chamber lighting.
- **Procedural Synth Audio & Tuned Haptics** — Real-time `AudioTrack` synthesized sound effects and Android haptic feedback generated directly in code with zero bloated audio asset packs.
- **Dual Touch & Arcade Pad Controls** — Play with intuitive direct gestures (tap, drag, flick, swipe) or switch to an optional tactile arcade pad with DAS/ARR press-and-hold auto-repeat.
- **Modular Plug-In Game Registry** — Shared core theme, score store, difficulty settings, synth audio, haptics, and visual FX engines make adding new games a clean two-step process.

---

## Collection

| # | Title | Classic Inspiration | Highlights |
|---|---|---|---|
| 01 | **PRISM STACK** | Falling Blocks (Tetris) | 10×20 board, SRS wall kicks, 7-bag randomizer, T-Spins, Hold, Ghost piece, 500ms Lock Delay & crystal shatter FX |
| 02 | **NEON SERPENT** | Snake | 120fps bioluminescent plasma ribbon, magnetic pulse orbs, digest waves & overdrive bonuses |
| 03 | **PRISM BREAKER** | Breakout | Classic deflection physics, fracturing crystal bricks, volumetric plasma comets, multi-ball & wide paddle |
| 04 | **CYBER MAZE** | Maze Chase (Pac-Maze) | Laser-etched obsidian labyrinth, 4 distinct Hunter AIs, warp tunnels & Overdrive power surges |
| 05 | **VOID INVADERS** | Space Invaders | Geometric neon formation fleets, destructible holographic shields & twin-ion interceptors |
| 06 | **HEX SWEEPER** | Minesweeper | Guaranteed safe first-tap pockets, sonar cascade reveals, chord-sweeping & laser flag beacons |

---

## How It Works

1. **Pick Any Classic from the Arcade Hub** — Browse all six playable titles with your persisted local high scores and difficulty presets.
2. **Play with Precision Controls** — Use direct touch gestures or the optional tactile arcade pad with press-and-hold auto-repeat.
3. **Feel Every Move** — Reactive Canvas particle bursts, procedural synth harmonics, and crisp haptics respond instantaneously to combos, clears, and near-misses.
4. **Extend the Vault Effortlessly** — Drop a new self-contained package under `com.xgames.games.<gamename>` and register it in `GameRegistry.kt`.

---

## Privacy & Security

- **100% Offline Gameplay** — Runs completely on-device with no internet connection, no account sign-in, and no cloud sync required.
- **Zero Ads & Zero Telemetry** — No ad SDKs, no tracking beacons, and no in-app purchases.
- **Local Score Storage** — High scores and preferences stay strictly in local device storage via `GameScoreStore`.
- **Lean Native Footprint** — Pure Kotlin, Jetpack Compose, and procedural audio/FX keep the minified Release APK compact and fast.

---

## How It Compares

| Capability | Typical Mobile Arcade Apps | xGames |
|---|---|---|
| **Ads & Monetization** | Interstitial ads, loot boxes & paywalls | 100% ad-free, offline, zero trackers |
| **Gameplay Fidelity** | Simplified clones missing core mechanics | Exact SRS/7-bag, Hunter AIs, safe first-tap & authentic physics |
| **Visuals & Audio** | Generic assets or heavy downloads | Dark-obsidian Canvas lighting, particles & procedural synth audio |
| **Extensibility** | Monolithic single-game apps | Modular `GameRegistry` plug-in architecture |

---

## Modular Architecture

```text
app/src/main/java/com/xgames/
├── core/
│   ├── theme/        # Obsidian + Warm Orange design tokens
│   ├── engine/       # GameDefinition, GameDifficulty, GameScoreStore, SynthAudioEngine, HapticsHelper, VisualFxEngine
│   └── ui/           # Shared top bar, stat pills, pause & game-over overlays
├── registry/
│   └── GameRegistry.kt   # Single plug-in catalog for all games
├── hub/
│   └── ArcadeHubScreen.kt
└── games/
    ├── prismstack/
    ├── neonserpent/
    ├── prismbreaker/
    ├── cybermaze/
    ├── voidinvaders/
    └── hexsweeper/
```

---

## Building & Running

Run the Release build script from the repository root (runs unit tests and builds the minified Release APK):

```powershell
.\.build.ps1
```

Build, install, and launch directly on a connected Android device or emulator via `adb`:

```powershell
.\.build.ps1 -Run
```

Additional flags: `-Install`, `-Launch`, `-NoBuild`, `-Device <serial>`, `-Configuration Debug`.

---

## Play xGames

- **Play on itch.io:** https://xconflictionx.itch.io/xgames
- **Official web version:** https://xgames.xconflictionx.cc/
- **Source code:** https://github.com/xCONFLiCTiONx/xGames

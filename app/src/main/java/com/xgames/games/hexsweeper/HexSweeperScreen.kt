package com.xgames.games.hexsweeper

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.xgames.core.engine.GameHostContext
import com.xgames.core.engine.VisualFxEngine
import com.xgames.core.theme.XColors
import com.xgames.core.ui.XGameOverOverlay
import com.xgames.core.ui.XGameTopBar
import com.xgames.core.ui.XPauseOverlay
import com.xgames.core.ui.XPrimaryButton
import com.xgames.core.ui.XStatPill

private const val GAME_ID = "hex_sweeper"

@Composable
fun HexSweeperScreen(host: GameHostContext) {
    val fx = remember { VisualFxEngine() }

    var soundEnabled by remember { mutableStateOf(host.scoreStore.soundEnabled) }
    var hapticsEnabled by remember { mutableStateOf(host.scoreStore.hapticsEnabled) }
    var showArcadeControls by remember { mutableStateOf(host.scoreStore.showArcadeControls) }
    var difficulty by remember { mutableStateOf(host.scoreStore.difficulty) }
    var flagMode by remember { mutableStateOf(false) }
    var highScore by remember { mutableLongStateOf(host.scoreStore.getHighScore(GAME_ID)) }
    var isNewRecord by remember { mutableStateOf(false) }

    var frameTick by remember { mutableLongStateOf(0L) }
    var elapsedVisual by remember { mutableFloatStateOf(0f) }

    val engine = remember {
        HexSweeperEngine(
            difficulty = host.scoreStore.difficulty,
            skillRating = host.scoreStore.getSkillRating(GAME_ID)
        ) { event ->
            when (event) {
                is HexSweeperEvent.TilesRevealed -> {
                    if (event.isCascade) {
                        host.audio.playLineClear(2, 1)
                        host.haptics.rotate()
                        fx.emitShockwave(
                            x = event.originCol + 0.5f,
                            y = event.originRow + 0.5f,
                            maxRadius = 4.2f,
                            color = XColors.NeonCyan
                        )
                    } else {
                        host.audio.playMove()
                        host.haptics.tick()
                    }
                    fx.emitBurst(
                        x = event.originCol + 0.5f,
                        y = event.originRow + 0.5f,
                        color = XColors.NeonCyan,
                        count = if (event.isCascade) 12 else 5,
                        speed = 4.5f,
                        sizeRange = 0.05f..0.12f,
                        gravity = 4f
                    )
                }
                is HexSweeperEvent.FlagToggled -> {
                    host.audio.playHold()
                    host.haptics.rotate()
                    fx.emitBurst(
                        x = event.col + 0.5f,
                        y = event.row + 0.5f,
                        color = XColors.Accent,
                        count = 6,
                        speed = 3.5f,
                        sizeRange = 0.05f..0.10f,
                        gravity = 3f
                    )
                }
                is HexSweeperEvent.MineDetonated -> {
                    host.audio.playHardDrop()
                    host.haptics.gameOver()
                    fx.triggerShake(1.4f)
                    fx.triggerFlash(XColors.Danger, 0.30f)
                    fx.emitShockwave(event.col + 0.5f, event.row + 0.5f, maxRadius = 5.5f, color = XColors.Danger)
                    fx.emitBurst(event.col + 0.5f, event.row + 0.5f, color = XColors.NeonRose, count = 28, speed = 10f)
                }
                is HexSweeperEvent.SectorCleared -> {
                    host.audio.playLevelUp()
                    host.haptics.lineClear(4)
                    fx.triggerFlash(XColors.NeonEmerald, 0.24f)
                    fx.emitShockwave(4.5f, 5.5f, maxRadius = 7.0f, color = XColors.NeonEmerald)
                    fx.emitCallout(
                        text = "SECTOR ${event.sector} CLEAR!",
                        subtext = "+${event.bonusPoints} PTS",
                        x = 4.5f,
                        y = 5.0f,
                        color = XColors.NeonEmerald
                    )
                    // Record progressive skill & high score immediately on sector clear too!
                    isNewRecord = host.scoreStore.recordScore(GAME_ID, scoreAfterClear(event.bonusPoints))
                    host.scoreStore.recordBestLines(GAME_ID, event.sector)
                    host.scoreStore.recordSkillRun(GAME_ID, (event.sector / 4f).coerceIn(0f, 1f))
                    highScore = host.scoreStore.getHighScore(GAME_ID)
                }
                is HexSweeperEvent.GameOver -> {
                    host.audio.playGameOver()
                    isNewRecord = host.scoreStore.recordScore(GAME_ID, event.finalScore)
                    host.scoreStore.recordBestLines(GAME_ID, event.sectorsCleared)
                    host.scoreStore.recordSkillRun(
                        GAME_ID,
                        (event.sectorsCleared / 4f + event.tilesCleared / 220f).coerceIn(0f, 1f)
                    )
                    highScore = host.scoreStore.getHighScore(GAME_ID)
                }
            }
        }
    }

    // Keep highScore live when sector clears
    LaunchedEffect(engine.score) {
        if (engine.score > highScore && engine.isSectorWon) {
            host.scoreStore.recordScore(GAME_ID, engine.score)
            highScore = host.scoreStore.getHighScore(GAME_ID)
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE && !engine.isGameOver && !engine.isSectorWon && engine.minesPlaced) {
                engine.setPaused(true)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    elapsedVisual += dt
                    engine.tick(dt)
                    fx.update(dt)
                    frameTick++
                }
                lastNanos = now
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(XColors.Background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            XGameTopBar(
                title = "HEX SWEEPER",
                subtitle = "Classic Minesweeper · Reimagined",
                accentColor = XColors.NeonRose,
                isPaused = engine.isPaused,
                soundEnabled = soundEnabled,
                onBack = host.onExitToHub,
                onTogglePause = { engine.setPaused(!engine.isPaused) },
                onToggleSound = {
                    soundEnabled = !soundEnabled
                    host.scoreStore.soundEnabled = soundEnabled
                }
            )

            // Live HUD Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                XStatPill("SCORE", engine.score.toString(), XColors.NeonRose, Modifier.weight(1.25f))
                XStatPill("MINES", engine.flagsRemaining().toString(), XColors.Accent, Modifier.weight(0.95f))
                XStatPill("SECTOR", engine.sector.toString(), XColors.NeonCyan, Modifier.weight(0.85f))
                XStatPill("TIME", "${engine.elapsedSeconds.toInt()}s", XColors.NeonEmerald, Modifier.weight(0.85f))
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Illuminated Obsidian Tile Matrix
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 14.dp)
            ) {
                HexSweeperBoardCanvas(
                    engine = engine,
                    fx = fx,
                    frameTick = frameTick,
                    elapsedSeconds = elapsedVisual,
                    onTapCell = { c, r -> engine.tapTile(c, r) },
                    onLongPressCell = { c, r -> engine.toggleFlag(c, r) },
                    modifier = Modifier.fillMaxSize()
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Bottom Control Bar: Sector Advance Banner OR Sweep/Flag Mode Toggle
            if (engine.isSectorWon) {
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    XPrimaryButton(
                        label = "ENTER SECTOR ${engine.sector + 1}",
                        icon = Icons.Rounded.PlayArrow,
                        accentColor = XColors.NeonEmerald,
                        onClick = {
                            fx.clear()
                            engine.advanceToNextSector()
                        }
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ModeToggleButton(
                        label = "SWEEP",
                        sublabel = "TAP TO REVEAL",
                        icon = Icons.Rounded.Radar,
                        active = !flagMode,
                        accent = XColors.NeonCyan,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            flagMode = false
                            engine.flagMode = false
                            host.haptics.tick()
                        }
                    )
                    ModeToggleButton(
                        label = "FLAG",
                        sublabel = "OR LONG-PRESS",
                        icon = Icons.Rounded.Flag,
                        active = flagMode,
                        accent = XColors.Accent,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            flagMode = true
                            engine.flagMode = true
                            host.haptics.tick()
                        }
                    )
                }
            }
        }

        if (engine.isPaused && !engine.isGameOver) {
            XPauseOverlay(
                gameTitle = "HEX SWEEPER",
                accentColor = XColors.NeonRose,
                soundEnabled = soundEnabled,
                hapticsEnabled = hapticsEnabled,
                showArcadeControls = showArcadeControls,
                difficulty = difficulty,
                onSelectDifficulty = {
                    difficulty = it
                    host.scoreStore.difficulty = it
                    engine.difficulty = it
                },
                onResume = { engine.setPaused(false) },
                onRestart = {
                    isNewRecord = false
                    fx.clear()
                    engine.resetRun()
                },
                onToggleSound = {
                    soundEnabled = !soundEnabled
                    host.scoreStore.soundEnabled = soundEnabled
                },
                onToggleHaptics = {
                    hapticsEnabled = !hapticsEnabled
                    host.scoreStore.hapticsEnabled = hapticsEnabled
                },
                onToggleArcadeControls = {
                    showArcadeControls = !showArcadeControls
                    host.scoreStore.showArcadeControls = showArcadeControls
                },
                onExit = host.onExitToHub
            )
        }

        if (engine.isGameOver) {
            XGameOverOverlay(
                gameTitle = "HEX SWEEPER",
                score = engine.score,
                highScore = highScore,
                isNewRecord = isNewRecord,
                stats = listOf(
                    "SECTORS" to engine.sectorsCleared.toString(),
                    "TILES" to engine.totalTilesCleared.toString(),
                    "MODE" to difficulty.shortLabel
                ),
                accentColor = XColors.NeonRose,
                onPlayAgain = {
                    isNewRecord = false
                    fx.clear()
                    engine.resetRun()
                },
                onExit = host.onExitToHub
            )
        }
    }
}

private fun scoreAfterClear(bonus: Long): Long = bonus

@Composable
private fun ModeToggleButton(
    label: String,
    sublabel: String,
    icon: ImageVector,
    active: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val bg = if (active) accent.copy(alpha = 0.18f) else XColors.Surface
    val border = if (active) accent else XColors.Border
    val fg = if (active) accent else XColors.TextMuted

    Row(
        modifier = modifier
            .height(54.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(bg)
            .border(1.5.dp, border, RoundedCornerShape(13.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = fg,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column {
            Text(
                text = label,
                color = if (active) XColors.TextPrimary else XColors.TextMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.sp
            )
            Text(
                text = sublabel,
                color = if (active) accent else XColors.TextSubtle,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp
            )
        }
    }
}

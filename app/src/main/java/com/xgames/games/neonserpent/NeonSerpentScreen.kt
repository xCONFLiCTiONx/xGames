package com.xgames.games.neonserpent

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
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
import androidx.compose.ui.input.pointer.pointerInput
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
import com.xgames.core.ui.XStatPill
import kotlin.math.abs

private const val GAME_ID = "neon_serpent"

@Composable
fun NeonSerpentScreen(host: GameHostContext) {
    val fx = remember { VisualFxEngine() }

    var soundEnabled by remember { mutableStateOf(host.scoreStore.soundEnabled) }
    var hapticsEnabled by remember { mutableStateOf(host.scoreStore.hapticsEnabled) }
    var showArcadeControls by remember { mutableStateOf(host.scoreStore.showArcadeControls) }
    var difficulty by remember { mutableStateOf(host.scoreStore.difficulty) }
    var highScore by remember { mutableLongStateOf(host.scoreStore.getHighScore(GAME_ID)) }
    var isNewRecord by remember { mutableStateOf(false) }

    var frameTick by remember { mutableLongStateOf(0L) }
    var elapsedSeconds by remember { mutableFloatStateOf(0f) }

    val engine = remember {
        NeonSerpentEngine(
            difficulty = host.scoreStore.difficulty,
            skillRating = host.scoreStore.getSkillRating(GAME_ID)
        ) { event ->
            when (event) {
                is NeonSerpentEvent.Turned -> {
                    host.audio.playMove()
                    host.haptics.tick()
                }
                is NeonSerpentEvent.AteOrb -> {
                    if (event.isBonus) {
                        host.audio.playLineClear(4, event.streak)
                        host.haptics.lineClear(4)
                        fx.triggerShake(0.9f)
                        fx.triggerFlash(XColors.NeonGold, 0.22f)
                        fx.emitBurst(
                            x = event.pos.x + 0.5f,
                            y = event.pos.y + 0.5f,
                            color = XColors.NeonGold,
                            count = 26,
                            speed = 11f
                        )
                        fx.emitShockwave(
                            x = event.pos.x + 0.5f,
                            y = event.pos.y + 0.5f,
                            maxRadius = 6.2f,
                            color = XColors.NeonGold
                        )
                        fx.emitCallout(
                            text = "OVERDRIVE!",
                            subtext = "+${event.pointsAwarded}",
                            x = (event.pos.x + 0.5f).coerceIn(4f, 14f),
                            y = (event.pos.y + 0.5f).coerceIn(3f, 22f),
                            color = XColors.NeonGold
                        )
                    } else {
                        host.audio.playLineClear(1, event.streak)
                        host.haptics.rotate()
                        fx.emitBurst(
                            x = event.pos.x + 0.5f,
                            y = event.pos.y + 0.5f,
                            color = XColors.Accent,
                            count = 16,
                            speed = 8.5f
                        )
                        fx.emitShockwave(
                            x = event.pos.x + 0.5f,
                            y = event.pos.y + 0.5f,
                            maxRadius = 3.8f,
                            color = XColors.NeonEmerald
                        )
                        val title = if (event.streak >= 3) "STREAK x${event.streak}" else "+${event.pointsAwarded}"
                        val sub = if (event.streak >= 3) "+${event.pointsAwarded}" else null
                        fx.emitCallout(
                            text = title,
                            subtext = sub,
                            x = (event.pos.x + 0.5f).coerceIn(3.5f, 14.5f),
                            y = (event.pos.y + 0.5f).coerceIn(3f, 22f),
                            color = if (event.streak >= 3) XColors.NeonEmerald else XColors.AccentBright
                        )
                    }
                }
                is NeonSerpentEvent.BonusSpawned -> {
                    host.audio.playHold()
                    fx.emitShockwave(
                        x = event.pos.x + 0.5f,
                        y = event.pos.y + 0.5f,
                        maxRadius = 4.2f,
                        color = XColors.NeonGold
                    )
                }
                is NeonSerpentEvent.SpeedTierUp -> {
                    host.audio.playLevelUp()
                    fx.emitCallout(
                        text = "SPEED TIER ${event.tier}",
                        subtext = "VELOCITY UP",
                        x = NeonSerpentEngine.DEFAULT_COLS * 0.5f,
                        y = 5.5f,
                        color = XColors.NeonCyan
                    )
                }
                is NeonSerpentEvent.GameOver -> {
                    host.audio.playGameOver()
                    host.haptics.gameOver()
                    fx.triggerShake(1.4f)
                    fx.triggerFlash(XColors.Danger, 0.30f)
                    fx.emitBurst(
                        x = event.crashPos.x + 0.5f,
                        y = event.crashPos.y + 0.5f,
                        color = XColors.Danger,
                        count = 32,
                        speed = 12f
                    )
                    fx.emitShockwave(
                        x = event.crashPos.x + 0.5f,
                        y = event.crashPos.y + 0.5f,
                        maxRadius = 7.0f,
                        color = XColors.Danger
                    )
                    isNewRecord = host.scoreStore.recordScore(GAME_ID, event.finalScore)
                    host.scoreStore.recordBestLines(GAME_ID, event.length)
                    host.scoreStore.recordSkillRun(GAME_ID, (event.orbsEaten / 35f).coerceIn(0f, 1f))
                    highScore = host.scoreStore.getHighScore(GAME_ID)
                }
            }
        }
    }

    // Auto-pause when backgrounded
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE && !engine.isGameOver && engine.hasStarted) {
                engine.setPaused(true)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // 60/120fps render & simulation loop
    LaunchedEffect(Unit) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    elapsedSeconds += dt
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
                title = "NEON SERPENT",
                subtitle = "Classic Snake · Reimagined",
                accentColor = XColors.NeonEmerald,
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
                XStatPill("SCORE", engine.score.toString(), XColors.NeonEmerald, Modifier.weight(1.3f))
                XStatPill("BEST", maxOf(highScore, engine.score).toString(), XColors.AccentBright, Modifier.weight(1.2f))
                XStatPill("LENGTH", engine.segments.size.toString(), XColors.NeonCyan, Modifier.weight(0.9f))
                XStatPill("SPEED", "x${engine.speedTier}", XColors.Accent, Modifier.weight(0.75f))
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Main Arena with responsive low-latency swipe gestures (supports chained turns!)
            var dragAccumX by remember { mutableFloatStateOf(0f) }
            var dragAccumY by remember { mutableFloatStateOf(0f) }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 12.dp)
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = {
                                dragAccumX = 0f
                                dragAccumY = 0f
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                dragAccumX += dragAmount.x
                                dragAccumY += dragAmount.y
                                val threshold = 28f
                                if (abs(dragAccumX) >= threshold || abs(dragAccumY) >= threshold) {
                                    val dir = if (abs(dragAccumX) > abs(dragAccumY)) {
                                        if (dragAccumX > 0f) SerpentDirection.RIGHT else SerpentDirection.LEFT
                                    } else {
                                        if (dragAccumY > 0f) SerpentDirection.DOWN else SerpentDirection.UP
                                    }
                                    engine.queueDirection(dir)
                                    // Reset accumulator so player can immediately chain a second turn
                                    dragAccumX = 0f
                                    dragAccumY = 0f
                                }
                            }
                        )
                    }
            ) {
                NeonSerpentBoardCanvas(
                    engine = engine,
                    fx = fx,
                    frameTick = frameTick,
                    elapsedSeconds = elapsedSeconds,
                    modifier = Modifier.fillMaxSize()
                )

                // Launch hint pill before first swipe/tap
                if (!engine.hasStarted && !engine.isGameOver) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 26.dp)
                            .clip(CircleShape)
                            .background(Color(0xD6121214))
                            .border(1.dp, XColors.NeonEmerald.copy(alpha = 0.65f), CircleShape)
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "SWIPE ANYWHERE OR USE D-PAD TO LAUNCH",
                            color = XColors.NeonEmerald,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.3.sp
                        )
                    }
                }
            }

            // Optional Tactile D-Pad
            if (showArcadeControls) {
                Spacer(modifier = Modifier.height(8.dp))
                SerpentDPad(
                    onDirection = { engine.queueDirection(it) }
                )
            } else {
                Text(
                    text = "SWIPE ANYWHERE TO STEER · COLLECT GOLDEN OVERDRIVE ORBS",
                    color = XColors.TextSubtle,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.1.sp,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(vertical = 10.dp)
                )
            }
        }

        // Pause Overlay
        if (engine.isPaused && !engine.isGameOver) {
            XPauseOverlay(
                gameTitle = "NEON SERPENT",
                accentColor = XColors.NeonEmerald,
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
                    engine.reset()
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

        // Game Over Overlay
        if (engine.isGameOver) {
            XGameOverOverlay(
                gameTitle = "NEON SERPENT",
                score = engine.score,
                highScore = highScore,
                isNewRecord = isNewRecord,
                stats = listOf(
                    "LENGTH" to engine.segments.size.toString(),
                    "ORBS" to engine.orbsEaten.toString(),
                    "STREAK" to if (engine.maxStreak >= 2) "x${engine.maxStreak}" else "—"
                ),
                accentColor = XColors.NeonEmerald,
                onPlayAgain = {
                    isNewRecord = false
                    fx.clear()
                    engine.reset()
                },
                onExit = host.onExitToHub
            )
        }
    }
}

@Composable
private fun SerpentDPad(onDirection: (SerpentDirection) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        DPadKey(
            icon = Icons.Rounded.KeyboardArrowUp,
            description = "Up",
            modifier = Modifier
                .width(110.dp)
                .height(46.dp),
            onPress = { onDirection(SerpentDirection.UP) }
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
        ) {
            DPadKey(
                icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                description = "Left",
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                onPress = { onDirection(SerpentDirection.LEFT) }
            )
            DPadKey(
                icon = Icons.Rounded.KeyboardArrowDown,
                description = "Down",
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                onPress = { onDirection(SerpentDirection.DOWN) }
            )
            DPadKey(
                icon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                description = "Right",
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                onPress = { onDirection(SerpentDirection.RIGHT) }
            )
        }
    }
}

@Composable
private fun DPadKey(
    icon: ImageVector,
    description: String,
    modifier: Modifier = Modifier,
    onPress: () -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    val bg = if (pressed) XColors.NeonEmerald.copy(alpha = 0.22f) else XColors.SurfaceRaised
    val border = if (pressed) XColors.NeonEmerald else XColors.Border
    val tint = if (pressed) XColors.NeonEmerald else XColors.TextPrimary

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(13.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(13.dp))
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    onPress()
                    waitForUpOrCancellation()
                    pressed = false
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = tint,
            modifier = Modifier.size(28.dp)
        )
    }
}

package com.xgames.games.cybermaze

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
import androidx.compose.ui.text.font.FontFamily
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
import kotlin.math.ceil

private const val GAME_ID = "cyber_maze"

@Composable
fun CyberMazeScreen(host: GameHostContext) {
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
        CyberMazeEngine(
            difficulty = host.scoreStore.difficulty,
            skillRating = host.scoreStore.getSkillRating(GAME_ID)
        ) { event ->
            when (event) {
                is CyberMazeEvent.PelletEaten -> {
                    if (event.isPowerCore) {
                        host.audio.playLineClear(3, 1)
                        host.haptics.lineClear(2)
                        fx.triggerShake(0.6f)
                        fx.triggerFlash(XColors.NeonViolet, 0.20f)
                        fx.emitShockwave(event.x + 0.5f, event.y + 0.5f, maxRadius = 5.2f, color = XColors.NeonGold)
                        fx.emitBurst(event.x + 0.5f, event.y + 0.5f, color = XColors.NeonGold, count = 20, speed = 9f)
                        fx.emitCallout(
                            text = "OVERDRIVE!",
                            subtext = "HUNT THE HUNTERS",
                            x = CyberMazeEngine.COLS * 0.5f,
                            y = 6.5f,
                            color = XColors.NeonGold
                        )
                    } else {
                        host.audio.playMove()
                        fx.emitBurst(
                            x = event.x + 0.5f,
                            y = event.y + 0.5f,
                            color = XColors.AccentBright,
                            count = 3,
                            speed = 3.2f,
                            sizeRange = 0.05f..0.11f,
                            gravity = 2f
                        )
                    }
                }
                is CyberMazeEvent.HunterEaten -> {
                    host.audio.playLineClear(4, event.chain)
                    host.haptics.lineClear(3)
                    fx.triggerShake(0.85f)
                    fx.triggerFlash(XColors.NeonCyan, 0.18f)
                    fx.emitShockwave(event.hunter.x + 0.5f, event.hunter.y + 0.5f, maxRadius = 4.6f, color = XColors.NeonCyan)
                    fx.emitBurst(event.hunter.x + 0.5f, event.hunter.y + 0.5f, color = event.hunter.personality.color, count = 24, speed = 10f)
                    fx.emitCallout(
                        text = "+${event.points}",
                        subtext = "${event.hunter.personality.displayName} PURGED",
                        x = (event.hunter.x + 0.5f).coerceIn(4f, 15f),
                        y = (event.hunter.y + 0.5f).coerceIn(3f, 18f),
                        color = XColors.NeonCyan
                    )
                }
                is CyberMazeEvent.RunnerCaught -> {
                    host.audio.playHardDrop()
                    host.haptics.hardDrop()
                    fx.triggerShake(1.3f)
                    fx.triggerFlash(XColors.Danger, 0.28f)
                    fx.emitBurst(event.x + 0.5f, event.y + 0.5f, color = XColors.NeonGold, count = 26, speed = 10f)
                    fx.emitCallout(
                        text = "${event.remainingLives} ${if (event.remainingLives == 1) "LIFE" else "LIVES"} LEFT",
                        subtext = "RECALIBRATING",
                        x = CyberMazeEngine.COLS * 0.5f,
                        y = 10.5f,
                        color = XColors.Danger
                    )
                }
                is CyberMazeEvent.WaveCleared -> {
                    host.audio.playLevelUp()
                    host.haptics.lineClear(4)
                    fx.triggerFlash(XColors.NeonGold, 0.24f)
                    fx.emitShockwave(CyberMazeEngine.COLS * 0.5f, CyberMazeEngine.ROWS * 0.5f, maxRadius = 8f, color = XColors.NeonGold)
                    fx.emitCallout(
                        text = "WAVE ${event.nextWave}",
                        subtext = "GRID RESTORED +500",
                        x = CyberMazeEngine.COLS * 0.5f,
                        y = 10.5f,
                        color = XColors.NeonGold
                    )
                }
                is CyberMazeEvent.GameOver -> {
                    host.audio.playGameOver()
                    host.haptics.gameOver()
                    fx.triggerShake(1.5f)
                    fx.triggerFlash(XColors.Danger, 0.32f)
                    isNewRecord = host.scoreStore.recordScore(GAME_ID, event.finalScore)
                    host.scoreStore.recordBestLines(GAME_ID, event.wave)
                    host.scoreStore.recordSkillRun(GAME_ID, ((event.wave - 1) / 4f + event.pelletsEaten / 260f).coerceIn(0f, 1f))
                    highScore = host.scoreStore.getHighScore(GAME_ID)
                }
            }
        }
    }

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
                title = "CYBER MAZE",
                subtitle = "Classic Maze Chase · Reimagined",
                accentColor = XColors.NeonGold,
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
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                XStatPill("SCORE", engine.score.toString(), XColors.NeonGold, Modifier.weight(1.3f))
                XStatPill("BEST", maxOf(highScore, engine.score).toString(), XColors.AccentBright, Modifier.weight(1.15f))
                XStatPill("WAVE", engine.wave.toString(), XColors.NeonCobalt, Modifier.weight(0.75f))
                MazeLivesPill(lives = engine.lives, modifier = Modifier.weight(0.9f))
            }

            if (engine.overdriveTimer > 0f) {
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .clip(CircleShape)
                        .background(XColors.NeonViolet.copy(alpha = 0.20f))
                        .border(1.dp, XColors.NeonGold.copy(alpha = 0.7f), CircleShape)
                        .padding(horizontal = 12.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "OVERDRIVE · ${ceil(engine.overdriveTimer).toInt()}s",
                        color = XColors.NeonGold,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.2.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Interactive Maze Canvas with low-latency swipe steering
            var dragX by remember { mutableFloatStateOf(0f) }
            var dragY by remember { mutableFloatStateOf(0f) }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 10.dp)
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = {
                                dragX = 0f
                                dragY = 0f
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                dragX += dragAmount.x
                                dragY += dragAmount.y
                                val threshold = 26f
                                if (abs(dragX) >= threshold || abs(dragY) >= threshold) {
                                    val dir = if (abs(dragX) > abs(dragY)) {
                                        if (dragX > 0f) MazeDir.RIGHT else MazeDir.LEFT
                                    } else {
                                        if (dragY > 0f) MazeDir.DOWN else MazeDir.UP
                                    }
                                    engine.queueDirection(dir)
                                    dragX = 0f
                                    dragY = 0f
                                }
                            }
                        )
                    }
            ) {
                CyberMazeBoardCanvas(
                    engine = engine,
                    fx = fx,
                    frameTick = frameTick,
                    elapsedSeconds = elapsedSeconds,
                    modifier = Modifier.fillMaxSize()
                )

                if (!engine.hasStarted && !engine.isGameOver) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 22.dp)
                            .clip(CircleShape)
                            .background(Color(0xD8121214))
                            .border(1.dp, XColors.NeonGold.copy(alpha = 0.65f), CircleShape)
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "SWIPE OR USE D-PAD TO ENTER MAZE",
                            color = XColors.NeonGold,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.3.sp
                        )
                    }
                }
            }

            if (showArcadeControls) {
                Spacer(modifier = Modifier.height(6.dp))
                MazeDPad(onDirection = { engine.queueDirection(it) })
            } else {
                Text(
                    text = "SWIPE EARLY TO PRE-QUEUE CORNERS · GRAB POWER CORES",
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

        if (engine.isPaused && !engine.isGameOver) {
            XPauseOverlay(
                gameTitle = "CYBER MAZE",
                accentColor = XColors.NeonGold,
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

        if (engine.isGameOver) {
            XGameOverOverlay(
                gameTitle = "CYBER MAZE",
                score = engine.score,
                highScore = highScore,
                isNewRecord = isNewRecord,
                stats = listOf(
                    "WAVE" to engine.wave.toString(),
                    "PELLETS" to engine.totalPelletsEaten.toString(),
                    "HUNTERS" to engine.huntersCaught.toString()
                ),
                accentColor = XColors.NeonGold,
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
private fun MazeLivesPill(lives: Int, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(XColors.Surface)
            .border(1.dp, XColors.Border, RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "LIVES",
            color = XColors.NeonRose,
            fontSize = 8.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.2.sp
        )
        Spacer(modifier = Modifier.height(5.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            repeat(lives.coerceIn(0, 5)) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(XColors.NeonGold)
                )
            }
            if (lives <= 0) {
                Text("0", color = XColors.TextSubtle, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
            }
        }
    }
}

@Composable
private fun MazeDPad(onDirection: (MazeDir) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        MazeKey(
            icon = Icons.Rounded.KeyboardArrowUp,
            description = "Up",
            modifier = Modifier
                .width(110.dp)
                .height(44.dp),
            onPress = { onDirection(MazeDir.UP) }
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
        ) {
            MazeKey(
                icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                description = "Left",
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp),
                onPress = { onDirection(MazeDir.LEFT) }
            )
            MazeKey(
                icon = Icons.Rounded.KeyboardArrowDown,
                description = "Down",
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp),
                onPress = { onDirection(MazeDir.DOWN) }
            )
            MazeKey(
                icon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                description = "Right",
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp),
                onPress = { onDirection(MazeDir.RIGHT) }
            )
        }
    }
}

@Composable
private fun MazeKey(
    icon: ImageVector,
    description: String,
    modifier: Modifier = Modifier,
    onPress: () -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    val bg = if (pressed) XColors.NeonGold.copy(alpha = 0.22f) else XColors.SurfaceRaised
    val border = if (pressed) XColors.NeonGold else XColors.Border
    val tint = if (pressed) XColors.NeonGold else XColors.TextPrimary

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

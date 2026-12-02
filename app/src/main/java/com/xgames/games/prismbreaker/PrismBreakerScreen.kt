package com.xgames.games.prismbreaker

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import kotlin.math.ceil

private const val GAME_ID = "prism_breaker"

@Composable
fun PrismBreakerScreen(host: GameHostContext) {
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
        PrismBreakerEngine(
            difficulty = host.scoreStore.difficulty,
            skillRating = host.scoreStore.getSkillRating(GAME_ID)
        ) { event ->
            when (event) {
                is PrismBreakerEvent.Launched -> {
                    host.audio.playRotate()
                    host.haptics.rotate()
                }
                is PrismBreakerEvent.PaddleBounce -> {
                    host.audio.playSoftLock()
                    host.haptics.tick()
                    fx.emitBurst(
                        x = event.x,
                        y = event.y,
                        color = XColors.NeonCyan,
                        count = 8,
                        speed = 4.2f,
                        sizeRange = 0.05f..0.13f,
                        gravity = 8f
                    )
                }
                is PrismBreakerEvent.WallBounce -> {
                    host.audio.playMove()
                }
                is PrismBreakerEvent.BrickHit -> {
                    val b = event.brick
                    val cx = b.x + b.width * 0.5f
                    val cy = b.y + b.height * 0.5f
                    if (event.destroyed) {
                        host.audio.playLineClear(if (event.combo >= 6) 2 else 1, event.combo.coerceAtMost(8))
                        host.haptics.rotate()
                        fx.emitBurst(
                            x = cx,
                            y = cy,
                            color = b.color,
                            count = 16,
                            speed = 7.2f,
                            sizeRange = 0.06f..0.18f,
                            gravity = 13f
                        )
                        if (event.combo >= 4 && event.combo % 3 == 0) {
                            fx.emitShockwave(cx, cy, maxRadius = 2.6f, color = b.color, duration = 0.34f)
                            fx.emitCallout(
                                text = "COMBO x${event.combo}",
                                subtext = "+${event.points}",
                                x = cx.coerceIn(2.4f, 7.6f),
                                y = cy.coerceIn(2.2f, 12f),
                                color = b.color
                            )
                        }
                    } else {
                        host.audio.playHold()
                        host.haptics.tick()
                        fx.emitBurst(
                            x = cx,
                            y = cy,
                            color = b.highlightColor,
                            count = 7,
                            speed = 4.5f,
                            sizeRange = 0.05f..0.11f,
                            gravity = 10f
                        )
                    }
                }
                is PrismBreakerEvent.PowerUpCollected -> {
                    host.audio.playLineClear(4, 2)
                    host.haptics.lineClear(2)
                    fx.emitShockwave(event.x, event.y, maxRadius = 3.6f, color = event.type.color)
                    fx.triggerFlash(event.type.color, 0.16f)
                    fx.emitCallout(
                        text = event.type.label,
                        subtext = "+150",
                        x = event.x.coerceIn(2.5f, 7.5f),
                        y = (event.y - 1.2f).coerceIn(3f, 13f),
                        color = event.type.color
                    )
                }
                is PrismBreakerEvent.LifeLost -> {
                    host.audio.playHardDrop()
                    host.haptics.hardDrop()
                    fx.triggerShake(1.1f)
                    fx.triggerFlash(XColors.Danger, 0.25f)
                    fx.emitCallout(
                        text = "${event.remainingLives} ${if (event.remainingLives == 1) "LIFE" else "LIVES"} LEFT",
                        subtext = "TAP TO LAUNCH",
                        x = PrismBreakerEngine.WORLD_W * 0.5f,
                        y = 9.5f,
                        color = XColors.Danger
                    )
                }
                is PrismBreakerEvent.StageCleared -> {
                    host.audio.playLevelUp()
                    host.haptics.lineClear(4)
                    fx.triggerFlash(XColors.NeonCyan, 0.24f)
                    fx.emitShockwave(5f, 6f, maxRadius = 6.5f, color = XColors.NeonCyan)
                    fx.emitCallout(
                        text = "STAGE ${event.nextStage}",
                        subtext = "PRISM WALL REBUILT",
                        x = PrismBreakerEngine.WORLD_W * 0.5f,
                        y = 8.5f,
                        color = XColors.NeonCyan
                    )
                }
                is PrismBreakerEvent.GameOver -> {
                    host.audio.playGameOver()
                    host.haptics.gameOver()
                    fx.triggerShake(1.4f)
                    fx.triggerFlash(XColors.Danger, 0.30f)
                    isNewRecord = host.scoreStore.recordScore(GAME_ID, event.finalScore)
                    host.scoreStore.recordBestLines(GAME_ID, event.stage)
                    host.scoreStore.recordSkillRun(GAME_ID, ((event.stage - 1) / 5f + event.bricksBroken / 180f).coerceIn(0f, 1f))
                    highScore = host.scoreStore.getHighScore(GAME_ID)
                }
            }
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE && !engine.isGameOver && !engine.hasDockedBall()) {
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
                title = "PRISM BREAKER",
                subtitle = "Classic Breakout · Reimagined",
                accentColor = XColors.NeonCyan,
                isPaused = engine.isPaused,
                soundEnabled = soundEnabled,
                onBack = host.onExitToHub,
                onTogglePause = { engine.setPaused(!engine.isPaused) },
                onToggleSound = {
                    soundEnabled = !soundEnabled
                    host.scoreStore.soundEnabled = soundEnabled
                }
            )

            // HUD Strip: Score | Best | Stage | Lives Orbs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                XStatPill("SCORE", engine.score.toString(), XColors.NeonCyan, Modifier.weight(1.3f))
                XStatPill("BEST", maxOf(highScore, engine.score).toString(), XColors.AccentBright, Modifier.weight(1.15f))
                XStatPill("STAGE", engine.stage.toString(), XColors.Accent, Modifier.weight(0.75f))
                LivesOrbPill(lives = engine.lives, modifier = Modifier.weight(0.95f))
            }

            // Active Power-Up Pills (shown only while active)
            if (engine.wideTimer > 0f || engine.fireballTimer > 0f) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                ) {
                    if (engine.wideTimer > 0f) {
                        ActivePowerBadge(
                            text = "WIDE ${ceil(engine.wideTimer).toInt()}s",
                            color = XColors.NeonEmerald
                        )
                    }
                    if (engine.fireballTimer > 0f) {
                        ActivePowerBadge(
                            text = "PLASMA ${ceil(engine.fireballTimer).toInt()}s",
                            color = XColors.Accent
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Main Interactive Arena + Ergonomic Bottom Thumb Track
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 10.dp)
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = {
                                if (engine.hasDockedBall()) {
                                    engine.launchDockedBalls()
                                }
                            }
                        )
                    }
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures { change, dragAmount ->
                            change.consume()
                            val worldDelta = (dragAmount / size.width.coerceAtLeast(1)) * PrismBreakerEngine.WORLD_W * 1.18f
                            engine.movePaddleBy(worldDelta)
                        }
                    }
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    PrismBreakerBoardCanvas(
                        engine = engine,
                        fx = fx,
                        frameTick = frameTick,
                        elapsedSeconds = elapsedSeconds,
                        modifier = Modifier.fillMaxSize()
                    )

                    if (engine.hasDockedBall() && !engine.isGameOver && !engine.isPaused) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(top = 120.dp)
                                .clip(CircleShape)
                                .background(Color(0xD6121214))
                                .border(1.dp, XColors.NeonCyan.copy(alpha = 0.65f), CircleShape)
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = "TAP TO LAUNCH · DRAG TO STEER",
                                color = XColors.NeonCyan,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.3.sp
                            )
                        }
                    }
                }

                // Dedicated ergonomic thumb glide zone below the chamber so thumb never covers the paddle
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                        .height(52.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(XColors.Surface)
                        .border(1.dp, XColors.Border, RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (engine.hasDockedBall()) "TAP HERE TO LAUNCH PLASMA ORB" else "◄   SLIDE THUMB TO STEER PADDLE   ►",
                        color = if (engine.hasDockedBall()) XColors.NeonCyan else XColors.TextSubtle,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.4.sp
                    )
                }
            }
        }

        // Pause Overlay
        if (engine.isPaused && !engine.isGameOver) {
            XPauseOverlay(
                gameTitle = "PRISM BREAKER",
                accentColor = XColors.NeonCyan,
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
                gameTitle = "PRISM BREAKER",
                score = engine.score,
                highScore = highScore,
                isNewRecord = isNewRecord,
                stats = listOf(
                    "STAGE" to engine.stage.toString(),
                    "BRICKS" to engine.bricksBroken.toString(),
                    "MAX COMBO" to if (engine.maxCombo >= 2) "x${engine.maxCombo}" else "—"
                ),
                accentColor = XColors.NeonCyan,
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
private fun LivesOrbPill(lives: Int, modifier: Modifier = Modifier) {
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
        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val dots = lives.coerceAtLeast(0).coerceAtMost(5)
            repeat(dots) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(XColors.NeonCyan)
                        .border(1.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                )
            }
            if (dots == 0) {
                Text(
                    text = "0",
                    color = XColors.TextSubtle,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}

@Composable
private fun ActivePowerBadge(text: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(color.copy(alpha = 0.16f))
            .border(1.dp, color.copy(alpha = 0.65f), CircleShape)
            .padding(horizontal = 10.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            color = color,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Black,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 1.sp
        )
    }
}

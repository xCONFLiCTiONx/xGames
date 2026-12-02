package com.xgames.games.voidinvaders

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

private const val GAME_ID = "void_invaders"

@Composable
fun VoidInvadersScreen(host: GameHostContext) {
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
        VoidInvadersEngine(
            difficulty = host.scoreStore.difficulty,
            skillRating = host.scoreStore.getSkillRating(GAME_ID)
        ) { event ->
            when (event) {
                is VoidInvadersEvent.PlayerFired -> {
                    host.audio.playMove()
                }
                is VoidInvadersEvent.InvaderDestroyed -> {
                    host.audio.playRotate()
                    host.haptics.tick()
                    fx.emitBurst(
                        x = event.invader.x,
                        y = event.invader.y,
                        color = event.invader.tier.color,
                        count = 14,
                        speed = 6.5f,
                        sizeRange = 0.06f..0.16f,
                        gravity = 4f
                    )
                }
                is VoidInvadersEvent.SaucerDestroyed -> {
                    host.audio.playLineClear(4, 2)
                    host.haptics.lineClear(3)
                    fx.triggerShake(0.95f)
                    fx.triggerFlash(XColors.NeonRose, 0.22f)
                    fx.emitShockwave(event.x, event.y, maxRadius = 3.8f, color = XColors.NeonRose)
                    fx.emitBurst(event.x, event.y, color = XColors.NeonRose, count = 24, speed = 9f, gravity = 3f)
                    fx.emitCallout(
                        text = "+${event.points}",
                        subtext = "COMMAND SAUCER",
                        x = event.x.coerceIn(2.6f, 7.4f),
                        y = 2.4f,
                        color = XColors.NeonRose
                    )
                }
                is VoidInvadersEvent.ShieldDamaged -> {
                    fx.emitBurst(
                        x = event.x,
                        y = event.y,
                        color = XColors.NeonEmerald,
                        count = 5,
                        speed = 3.6f,
                        sizeRange = 0.04f..0.10f,
                        gravity = 6f
                    )
                }
                is VoidInvadersEvent.PlayerHit -> {
                    host.audio.playHardDrop()
                    host.haptics.hardDrop()
                    fx.triggerShake(1.3f)
                    fx.triggerFlash(XColors.Danger, 0.28f)
                    fx.emitBurst(event.x, event.y, color = XColors.Accent, count = 22, speed = 8.5f, gravity = 4f)
                    fx.emitCallout(
                        text = "HULL HIT!",
                        subtext = "${event.remainingLives} ${if (event.remainingLives == 1) "SHIP" else "SHIPS"} LEFT",
                        x = VoidInvadersEngine.WORLD_W * 0.5f,
                        y = 9.5f,
                        color = XColors.Danger
                    )
                }
                is VoidInvadersEvent.WaveCleared -> {
                    host.audio.playLevelUp()
                    host.haptics.lineClear(4)
                    fx.triggerFlash(XColors.NeonViolet, 0.22f)
                    fx.emitShockwave(5f, 6f, maxRadius = 6.2f, color = XColors.NeonViolet)
                    fx.emitCallout(
                        text = "WAVE ${event.nextWave}",
                        subtext = "FLEET INCOMING +250",
                        x = VoidInvadersEngine.WORLD_W * 0.5f,
                        y = 7.5f,
                        color = XColors.NeonViolet
                    )
                }
                is VoidInvadersEvent.GameOver -> {
                    host.audio.playGameOver()
                    host.haptics.gameOver()
                    fx.triggerShake(1.5f)
                    fx.triggerFlash(XColors.Danger, 0.32f)
                    isNewRecord = host.scoreStore.recordScore(GAME_ID, event.finalScore)
                    host.scoreStore.recordBestLines(GAME_ID, event.wave)
                    host.scoreStore.recordSkillRun(GAME_ID, ((event.wave - 1) / 5f + event.invadersDestroyed / 160f).coerceIn(0f, 1f))
                    highScore = host.scoreStore.getHighScore(GAME_ID)
                }
            }
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE && !engine.isGameOver) {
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
                title = "VOID INVADERS",
                subtitle = "Classic Space Invaders · Reimagined",
                accentColor = XColors.NeonViolet,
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
                XStatPill("SCORE", engine.score.toString(), XColors.NeonViolet, Modifier.weight(1.3f))
                XStatPill("BEST", maxOf(highScore, engine.score).toString(), XColors.AccentBright, Modifier.weight(1.15f))
                XStatPill("WAVE", engine.wave.toString(), XColors.NeonCyan, Modifier.weight(0.75f))
                ShipsLivesPill(lives = engine.lives, modifier = Modifier.weight(0.95f))
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Main Arena + Ergonomic Thumb Glide Track
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 10.dp)
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = { engine.firePlayerBolt() }
                        )
                    }
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures { change, dragAmount ->
                            change.consume()
                            val worldDelta = (dragAmount / size.width.coerceAtLeast(1)) * VoidInvadersEngine.WORLD_W * 1.18f
                            engine.movePlayerBy(worldDelta)
                        }
                    }
            ) {
                VoidInvadersBoardCanvas(
                    engine = engine,
                    fx = fx,
                    frameTick = frameTick,
                    elapsedSeconds = elapsedSeconds,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )

                // Dedicated thumb glide rail below the arena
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
                        text = "◄   SLIDE TO STEER INTERCEPTOR · AUTO-FIRE ACTIVE   ►",
                        color = XColors.TextSubtle,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp
                    )
                }
            }
        }

        if (engine.isPaused && !engine.isGameOver) {
            XPauseOverlay(
                gameTitle = "VOID INVADERS",
                accentColor = XColors.NeonViolet,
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
                gameTitle = "VOID INVADERS",
                score = engine.score,
                highScore = highScore,
                isNewRecord = isNewRecord,
                stats = listOf(
                    "WAVE" to engine.wave.toString(),
                    "DRONES" to engine.totalDestroyed.toString(),
                    "MODE" to difficulty.shortLabel
                ),
                accentColor = XColors.NeonViolet,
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
private fun ShipsLivesPill(lives: Int, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(XColors.Surface)
            .border(1.dp, XColors.Border, RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "SHIPS",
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
                        .background(XColors.Accent)
                        .border(1.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                )
            }
            if (lives <= 0) {
                Text("0", color = XColors.TextSubtle, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
            }
        }
    }
}

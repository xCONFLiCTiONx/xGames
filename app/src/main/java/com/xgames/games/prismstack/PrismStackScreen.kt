package com.xgames.games.prismstack

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.automirrored.rounded.RotateLeft
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardDoubleArrowDown
import androidx.compose.material.icons.rounded.SwapHoriz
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.xgames.core.engine.GameHostContext
import com.xgames.core.engine.VisualFxEngine
import com.xgames.core.theme.XColors
import com.xgames.core.ui.XGameOverOverlay
import com.xgames.core.ui.XGameTopBar
import com.xgames.core.ui.XPauseOverlay
import com.xgames.core.ui.XStatPill
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

private const val GAME_ID = "prism_stack"

@Composable
fun PrismStackScreen(host: GameHostContext) {
    val fx = remember { VisualFxEngine() }

    var soundEnabled by remember { mutableStateOf(host.scoreStore.soundEnabled) }
    var hapticsEnabled by remember { mutableStateOf(host.scoreStore.hapticsEnabled) }
    var showArcadeControls by remember { mutableStateOf(host.scoreStore.showArcadeControls) }
    var difficulty by remember { mutableStateOf(host.scoreStore.difficulty) }
    var highScore by remember { mutableLongStateOf(host.scoreStore.getHighScore(GAME_ID)) }
    var isNewRecord by remember { mutableStateOf(false) }

    // Frame & HUD sync states
    var frameTick by remember { mutableLongStateOf(0L) }
    var elapsedSeconds by remember { mutableFloatStateOf(0f) }

    val engine = remember {
        PrismStackEngine(
            difficulty = host.scoreStore.difficulty,
            skillRating = host.scoreStore.getSkillRating(GAME_ID)
        ) { event ->
            when (event) {
                is PrismStackEvent.Moved -> {
                    host.audio.playMove()
                    host.haptics.tick()
                }
                is PrismStackEvent.Rotated -> {
                    host.audio.playRotate()
                    host.haptics.rotate()
                }
                is PrismStackEvent.Held -> {
                    host.audio.playHold()
                    host.haptics.tick()
                }
                is PrismStackEvent.HardDropped -> {
                    host.audio.playHardDrop()
                    host.haptics.hardDrop()
                    fx.emitDropBeam(
                        cellsX = event.cellsX,
                        fromY = event.fromY.toFloat(),
                        toY = event.toY.toFloat(),
                        color = event.type.color
                    )
                    fx.triggerShake(0.65f)
                    val cx = event.cellsX.average().toFloat() + 0.5f
                    fx.emitBurst(
                        x = cx,
                        y = (event.toY + 1).toFloat(),
                        color = event.type.color,
                        count = 16,
                        speed = 6.5f
                    )
                }
                is PrismStackEvent.PieceLocked -> {
                    host.audio.playSoftLock()
                    host.haptics.lock()
                    event.cells.forEach { c ->
                        if (c.y >= 0) {
                            fx.emitBurst(
                                x = c.x + 0.5f,
                                y = c.y + 0.5f,
                                color = event.type.color,
                                count = 3,
                                speed = 3.2f
                            )
                        }
                    }
                }
                is PrismStackEvent.LinesCleared -> {
                    val count = event.clearedRows.size
                    host.audio.playLineClear(count, event.combo)
                    host.haptics.lineClear(count)

                    // Shatter every cleared block into glowing crystal particles
                    event.clearedRows.forEach { row ->
                        val colors = event.rowColors[row].orEmpty()
                        for (col in 0 until PrismStackEngine.COLS) {
                            val blockColor = colors.getOrNull(col)?.color ?: XColors.Accent
                            fx.emitBurst(
                                x = col + 0.5f,
                                y = row + 0.5f,
                                color = blockColor,
                                count = if (count >= 4) 6 else 4,
                                speed = if (count >= 4) 11f else 7.5f
                            )
                        }
                    }

                    val midRow = event.clearedRows.average().toFloat() + 0.5f
                    val calloutColor = when {
                        event.isTSpin -> XColors.NeonViolet
                        count >= 4 -> XColors.NeonCyan
                        count == 3 -> XColors.AccentBright
                        else -> XColors.Accent
                    }

                    fx.emitShockwave(
                        x = PrismStackEngine.COLS * 0.5f,
                        y = midRow,
                        maxRadius = if (count >= 4) 7.5f else 5.0f,
                        color = calloutColor
                    )
                    fx.triggerShake(if (count >= 4) 1.35f else 0.75f)
                    fx.triggerFlash(calloutColor, if (count >= 4) 0.24f else 0.12f)

                    val headline = when {
                        event.isTSpin && count == 1 -> "T-SPIN SINGLE!"
                        event.isTSpin && count == 2 -> "T-SPIN DOUBLE!"
                        event.isTSpin && count >= 3 -> "T-SPIN TRIPLE!"
                        count >= 4 -> "QUAD PRISM!"
                        count == 3 -> "TRIPLE!"
                        count == 2 -> "DOUBLE!"
                        else -> "CLEAR"
                    }
                    val sub = buildList {
                        if (event.isBackToBack) add("B2B")
                        if (event.combo >= 1) add("COMBO x${event.combo + 1}")
                        add("+${event.pointsAwarded}")
                    }.joinToString(" · ")

                    fx.emitCallout(
                        text = headline,
                        subtext = sub,
                        x = PrismStackEngine.COLS * 0.5f,
                        y = midRow.coerceIn(3f, 16f),
                        color = calloutColor
                    )
                }
                is PrismStackEvent.LevelUp -> {
                    host.audio.playLevelUp()
                    fx.emitCallout(
                        text = "LEVEL ${event.newLevel}",
                        subtext = "SPEED BOOST",
                        x = PrismStackEngine.COLS * 0.5f,
                        y = 5f,
                        color = XColors.Success
                    )
                }
                is PrismStackEvent.GameOver -> {
                    host.audio.playGameOver()
                    host.haptics.gameOver()
                    fx.triggerShake(1.2f)
                    fx.triggerFlash(XColors.Danger, 0.28f)
                    isNewRecord = host.scoreStore.recordScore(GAME_ID, event.finalScore)
                    host.scoreStore.recordBestLines(GAME_ID, event.lines)
                    host.scoreStore.recordSkillRun(GAME_ID, (event.lines / 60f).coerceIn(0f, 1f))
                    highScore = host.scoreStore.getHighScore(GAME_ID)
                }
            }
        }
    }

    // Auto-pause if app goes to background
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

    // 60/120fps frame loop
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
            // Top bar
            XGameTopBar(
                title = "PRISM STACK",
                subtitle = "Classic Falling Blocks · Reimagined",
                accentColor = XColors.Accent,
                isPaused = engine.isPaused,
                soundEnabled = soundEnabled,
                onBack = host.onExitToHub,
                onTogglePause = { engine.setPaused(!engine.isPaused) },
                onToggleSound = {
                    soundEnabled = !soundEnabled
                    host.scoreStore.soundEnabled = soundEnabled
                }
            )

            // Live HUD Stats Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                XStatPill("SCORE", engine.score.toString(), XColors.Accent, Modifier.weight(1.35f))
                XStatPill("BEST", maxOf(highScore, engine.score).toString(), XColors.AccentBright, Modifier.weight(1.2f))
                XStatPill("LVL", engine.level.toString(), XColors.NeonCyan, Modifier.weight(0.75f))
                XStatPill("LINES", engine.lines.toString(), XColors.NeonEmerald, Modifier.weight(0.85f))
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Arena Row: HOLD | 10x20 BOARD | NEXT 3
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top
            ) {
                // Left Pod: HOLD (tappable) + Combo indicator
                Column(
                    modifier = Modifier.width(64.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    SidePiecePod(
                        label = "HOLD",
                        accent = if (engine.canHold) XColors.Accent else XColors.TextSubtle,
                        onClick = { engine.hold() }
                    ) {
                        MiniTetrominoPreview(
                            type = engine.holdPiece,
                            dimmed = !engine.canHold,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                        )
                    }

                    if (engine.combo >= 1 || engine.backToBack) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(XColors.AccentContainer)
                                .border(1.dp, XColors.Accent.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                                .padding(vertical = 6.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            if (engine.combo >= 1) {
                                Text(
                                    text = "x${engine.combo + 1}",
                                    color = XColors.AccentBright,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Black,
                                    fontFamily = FontFamily.Monospace
                                )
                                Text(
                                    text = "COMBO",
                                    color = XColors.Accent,
                                    fontSize = 7.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                )
                            }
                            if (engine.backToBack) {
                                Text(
                                    text = "B2B",
                                    color = XColors.NeonCyan,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 1.sp
                                )
                            }
                        }
                    }
                }

                // Center Playfield with intuitive Touch Gestures
                var accumDragX by remember { mutableFloatStateOf(0f) }
                var accumDragY by remember { mutableFloatStateOf(0f) }
                var hardDropFiredInGesture by remember { mutableStateOf(false) }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onTap = { engine.rotate(clockwise = true) }
                            )
                        }
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = {
                                    accumDragX = 0f
                                    accumDragY = 0f
                                    hardDropFiredInGesture = false
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    if (hardDropFiredInGesture) return@detectDragGestures

                                    accumDragX += dragAmount.x
                                    accumDragY += dragAmount.y

                                    val cellThresholdX = (size.width / 10f).coerceAtLeast(28f) * 0.85f
                                    val cellThresholdY = (size.height / 20f).coerceAtLeast(24f) * 0.9f

                                    // Fast downward flick -> Hard Drop
                                    if (dragAmount.y > 42f && abs(dragAmount.y) > abs(dragAmount.x) * 1.8f) {
                                        engine.hardDrop()
                                        hardDropFiredInGesture = true
                                        return@detectDragGestures
                                    }

                                    // Upward swipe -> Hold piece
                                    if (accumDragY < -cellThresholdY * 2.4f && abs(accumDragY) > abs(accumDragX) * 1.6f) {
                                        engine.hold()
                                        hardDropFiredInGesture = true
                                        return@detectDragGestures
                                    }

                                    // Smooth horizontal dragging
                                    while (accumDragX >= cellThresholdX) {
                                        engine.moveHorizontal(1)
                                        accumDragX -= cellThresholdX
                                    }
                                    while (accumDragX <= -cellThresholdX) {
                                        engine.moveHorizontal(-1)
                                        accumDragX += cellThresholdX
                                    }

                                    // Smooth vertical soft-drop dragging
                                    while (accumDragY >= cellThresholdY) {
                                        engine.softDrop()
                                        accumDragY -= cellThresholdY
                                    }
                                }
                            )
                        }
                ) {
                    PrismStackBoardCanvas(
                        engine = engine,
                        fx = fx,
                        frameTick = frameTick,
                        elapsedSeconds = elapsedSeconds,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Right Pod: NEXT 3 Queue
                val nextList = engine.nextPieces(3)
                Column(
                    modifier = Modifier.width(64.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    SidePiecePod(label = "NEXT", accent = XColors.NeonCyan) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            nextList.forEachIndexed { idx, tetromino ->
                                MiniTetrominoPreview(
                                    type = tetromino,
                                    dimmed = idx > 0 && false,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(if (idx == 0) 44.dp else 36.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Bottom Tactile Arcade Controls (or subtle gesture hint bar)
            if (showArcadeControls) {
                Spacer(modifier = Modifier.height(8.dp))
                ArcadeControlDeck(
                    onLeft = { engine.moveHorizontal(-1) },
                    onRight = { engine.moveHorizontal(1) },
                    onSoftDrop = { engine.softDrop() },
                    onHardDrop = { engine.hardDrop() },
                    onRotateCcw = { engine.rotate(clockwise = false) },
                    onRotateCw = { engine.rotate(clockwise = true) },
                    onHold = { engine.hold() }
                )
            } else {
                Text(
                    text = "TAP ROTATE · DRAG SLIDE · FLICK DOWN DROP · SWIPE UP HOLD",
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
                gameTitle = "PRISM STACK",
                accentColor = XColors.Accent,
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
                gameTitle = "PRISM STACK",
                score = engine.score,
                highScore = highScore,
                isNewRecord = isNewRecord,
                stats = listOf(
                    "LINES" to engine.lines.toString(),
                    "LEVEL" to engine.level.toString(),
                    "MAX COMBO" to if (engine.maxCombo >= 1) "x${engine.maxCombo + 1}" else "—"
                ),
                accentColor = XColors.Accent,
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
private fun SidePiecePod(
    label: String,
    accent: Color,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(XColors.Surface)
            .border(1.dp, XColors.Border, RoundedCornerShape(12.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 6.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            color = accent,
            fontSize = 8.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.3.sp
        )
        Spacer(modifier = Modifier.height(6.dp))
        content()
    }
}

@Composable
private fun ArcadeControlDeck(
    onLeft: () -> Unit,
    onRight: () -> Unit,
    onSoftDrop: () -> Unit,
    onHardDrop: () -> Unit,
    onRotateCcw: () -> Unit,
    onRotateCw: () -> Unit,
    onHold: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Row 1: Rotate CCW | HOLD | HARD DROP | Rotate CW
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TactilePadButton(
                icon = Icons.AutoMirrored.Rounded.RotateLeft,
                label = "CCW",
                repeatable = false,
                modifier = Modifier.weight(1f),
                onAction = onRotateCcw
            )
            TactilePadButton(
                icon = Icons.Rounded.SwapHoriz,
                label = "HOLD",
                repeatable = false,
                modifier = Modifier.weight(0.9f),
                onAction = onHold
            )
            // Prominent Orange Hard-Drop Slam Button
            Box(
                modifier = Modifier
                    .weight(1.35f)
                    .height(50.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(XColors.Accent, XColors.AccentBright)
                        )
                    )
                    .clickable(onClick = onHardDrop),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardDoubleArrowDown,
                        contentDescription = "Hard Drop",
                        tint = XColors.Background,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "DROP",
                        color = XColors.Background,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.1.sp
                    )
                }
            }
            TactilePadButton(
                icon = Icons.AutoMirrored.Rounded.RotateRight,
                label = "CW",
                repeatable = false,
                modifier = Modifier.weight(1f),
                onAction = onRotateCw
            )
        }

        // Row 2: LEFT | SOFT DROP | RIGHT (all with smooth DAS/ARR press-and-hold!)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TactilePadButton(
                icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                label = "LEFT",
                repeatable = true,
                repeatDelayMs = 135L,
                repeatIntervalMs = 46L,
                modifier = Modifier.weight(1.25f),
                onAction = onLeft
            )
            TactilePadButton(
                icon = Icons.Rounded.KeyboardArrowDown,
                label = "DOWN",
                repeatable = true,
                repeatDelayMs = 60L,
                repeatIntervalMs = 38L,
                modifier = Modifier.weight(1f),
                onAction = onSoftDrop
            )
            TactilePadButton(
                icon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                label = "RIGHT",
                repeatable = true,
                repeatDelayMs = 135L,
                repeatIntervalMs = 46L,
                modifier = Modifier.weight(1.25f),
                onAction = onRight
            )
        }
    }
}

@Composable
private fun TactilePadButton(
    icon: ImageVector,
    label: String,
    repeatable: Boolean,
    repeatDelayMs: Long = 140L,
    repeatIntervalMs: Long = 50L,
    modifier: Modifier = Modifier,
    onAction: () -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val bg = if (pressed) XColors.AccentContainer else XColors.SurfaceRaised
    val border = if (pressed) XColors.Accent else XColors.Border
    val tint = if (pressed) XColors.AccentBright else XColors.TextPrimary

    Box(
        modifier = modifier
            .height(50.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(13.dp))
            .pointerInput(repeatable) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    onAction()
                    var repeatJob: Job? = null
                    if (repeatable) {
                        repeatJob = scope.launch {
                            delay(repeatDelayMs)
                            while (true) {
                                onAction()
                                delay(repeatIntervalMs)
                            }
                        }
                    }
                    waitForUpOrCancellation()
                    repeatJob?.cancel()
                    pressed = false
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = label,
                color = if (pressed) XColors.AccentBright else XColors.TextSubtle,
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
        }
    }
}

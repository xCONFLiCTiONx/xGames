package com.xgames.hub

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xgames.core.engine.GameDefinition
import com.xgames.core.engine.GameDifficulty
import com.xgames.core.engine.GameIconType
import com.xgames.core.engine.GameScoreStore
import com.xgames.core.theme.XColors
import com.xgames.core.ui.XDifficultySelector
import com.xgames.core.ui.XIconPillButton
import com.xgames.core.ui.XPrimaryButton
import com.xgames.core.ui.XSecondaryButton
import com.xgames.registry.GameRegistry
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ArcadeHubScreen(
    scoreStore: GameScoreStore,
    onLaunchGame: (GameDefinition) -> Unit
) {
    var soundEnabled by remember { mutableStateOf(scoreStore.soundEnabled) }
    var hapticsEnabled by remember { mutableStateOf(scoreStore.hapticsEnabled) }
    var showArcadeControls by remember { mutableStateOf(scoreStore.showArcadeControls) }
    var difficulty by remember { mutableStateOf(scoreStore.difficulty) }
    var showSettings by remember { mutableStateOf(false) }
    var skillRefreshNonce by remember { mutableStateOf(0) }

    val playableGames = remember { GameRegistry.games.filter { it.isPlayable } }
    val vaultGames = remember { GameRegistry.games.filter { !it.isPlayable } }

    val infiniteTransition = rememberInfiniteTransition(label = "hubGlow")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(XColors.Background)
    ) {
        // Subtle ambient obsidian aurora glow
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        XColors.Accent.copy(alpha = 0.10f + pulse * 0.05f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.82f, size.height * 0.08f),
                    radius = size.width * 0.85f
                ),
                radius = size.width * 0.85f,
                center = Offset(size.width * 0.82f, size.height * 0.08f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        XColors.NeonCyan.copy(alpha = 0.06f + (1f - pulse) * 0.03f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.15f, size.height * 0.42f),
                    radius = size.width * 0.65f
                ),
                radius = size.width * 0.65f,
                center = Offset(size.width * 0.15f, size.height * 0.42f)
            )
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                HubHeader(
                    playableCount = playableGames.size,
                    totalCount = GameRegistry.games.size,
                    difficulty = difficulty,
                    soundEnabled = soundEnabled,
                    onToggleSound = {
                        soundEnabled = !soundEnabled
                        scoreStore.soundEnabled = soundEnabled
                    },
                    onOpenSettings = { showSettings = true }
                )
            }

            item {
                SectionLabel("NOW PLAYING · REIMAGINED CLASSICS")
            }

            items(playableGames.size) { idx ->
                val game = playableGames[idx]
                FeaturedGameCard(
                    game = game,
                    highScore = scoreStore.getHighScore(game.id),
                    bestLines = scoreStore.getBestLines(game.id),
                    playCount = scoreStore.getPlayCount(game.id),
                    pulse = pulse,
                    onPlay = { onLaunchGame(game) }
                )
            }

            if (vaultGames.isNotEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(4.dp))
                    SectionLabel("UPCOMING VAULT · BUILT TO EXPAND")
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        vaultGames.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                pair.forEach { game ->
                                    VaultGameCard(
                                        game = game,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (pair.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(8.dp))
                HubFooter(totalPlays = scoreStore.getTotalPlays(GameRegistry.games.map { it.id }))
            }
        }

        if (showSettings) {
            HubSettingsOverlay(
                difficulty = difficulty,
                soundEnabled = soundEnabled,
                hapticsEnabled = hapticsEnabled,
                showArcadeControls = showArcadeControls,
                playableGames = playableGames,
                scoreStore = scoreStore,
                refreshNonce = skillRefreshNonce,
                onSelectDifficulty = {
                    difficulty = it
                    scoreStore.difficulty = it
                },
                onToggleSound = {
                    soundEnabled = !soundEnabled
                    scoreStore.soundEnabled = soundEnabled
                },
                onToggleHaptics = {
                    hapticsEnabled = !hapticsEnabled
                    scoreStore.hapticsEnabled = hapticsEnabled
                },
                onToggleArcadeControls = {
                    showArcadeControls = !showArcadeControls
                    scoreStore.showArcadeControls = showArcadeControls
                },
                onResetSkills = {
                    scoreStore.resetAllSkillRatings(GameRegistry.games.map { it.id })
                    skillRefreshNonce++
                },
                onDismiss = { showSettings = false }
            )
        }
    }
}

@Composable
private fun HubSettingsOverlay(
    difficulty: GameDifficulty,
    soundEnabled: Boolean,
    hapticsEnabled: Boolean,
    showArcadeControls: Boolean,
    playableGames: List<GameDefinition>,
    scoreStore: GameScoreStore,
    refreshNonce: Int,
    onSelectDifficulty: (GameDifficulty) -> Unit,
    onToggleSound: () -> Unit,
    onToggleHaptics: () -> Unit,
    onToggleArcadeControls: () -> Unit,
    onResetSkills: () -> Unit,
    onDismiss: () -> Unit
) {
    @Suppress("UNUSED_VARIABLE")
    val nonce = refreshNonce

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xDE0A0A0D))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .clip(RoundedCornerShape(20.dp))
                .background(XColors.Surface)
                .border(1.dp, XColors.Accent.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                .clickable(enabled = true, onClick = {})
                .padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "XGAMES SETTINGS",
                        color = XColors.Accent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.6.sp
                    )
                    Text(
                        text = "Difficulty & Controls",
                        color = XColors.TextPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Black
                    )
                }
                XIconPillButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "Close Settings",
                    onClick = onDismiss
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "DIFFICULTY MODE",
                color = XColors.Accent,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.4.sp
            )
            Spacer(modifier = Modifier.height(8.dp))
            XDifficultySelector(
                selected = difficulty,
                accentColor = XColors.Accent,
                onSelect = onSelectDifficulty
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Per-game adaptive skill meters
            if (difficulty == GameDifficulty.PROGRESSIVE) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(XColors.Background)
                        .border(1.dp, XColors.Border, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "ADAPTIVE SKILL PER GAME",
                        color = XColors.TextMuted,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp
                    )
                    playableGames.forEach { g ->
                        val skill = scoreStore.getSkillRating(g.id)
                        val tier = (skill * 4f).toInt() + 1
                        val pct = (skill * 100f).toInt()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = g.title,
                                color = XColors.TextPrimary,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "TIER $tier · $pct%",
                                color = g.accentColor,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SettingsTogglePill(
                    label = if (soundEnabled) "SFX: ON" else "SFX: OFF",
                    active = soundEnabled,
                    modifier = Modifier.weight(1f),
                    onClick = onToggleSound
                )
                SettingsTogglePill(
                    label = if (hapticsEnabled) "HAPTICS: ON" else "HAPTICS: OFF",
                    active = hapticsEnabled,
                    modifier = Modifier.weight(1f),
                    onClick = onToggleHaptics
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            SettingsTogglePill(
                label = if (showArcadeControls) "ON-SCREEN PAD: VISIBLE" else "ON-SCREEN PAD: GESTURES ONLY",
                active = showArcadeControls,
                modifier = Modifier.fillMaxWidth(),
                onClick = onToggleArcadeControls
            )

            if (difficulty == GameDifficulty.PROGRESSIVE) {
                Spacer(modifier = Modifier.height(10.dp))
                XSecondaryButton(
                    label = "RESET SKILL ADAPTATION",
                    icon = Icons.Rounded.Refresh,
                    onClick = onResetSkills
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            XPrimaryButton(
                label = "DONE",
                icon = null,
                accentColor = XColors.Accent,
                onClick = onDismiss
            )
        }
    }
}

@Composable
private fun SettingsTogglePill(
    label: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val bg = if (active) XColors.AccentContainer else XColors.Background
    val border = if (active) XColors.Accent.copy(alpha = 0.55f) else XColors.Border
    val fg = if (active) XColors.AccentBright else XColors.TextMuted

    Box(
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = fg,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp
        )
    }
}

@Composable
private fun HubHeader(
    playableCount: Int,
    totalCount: Int,
    difficulty: GameDifficulty,
    soundEnabled: Boolean,
    onToggleSound: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Brand Badge
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(
                    Brush.linearGradient(
                        listOf(XColors.AccentContainer, XColors.SurfaceRaised)
                    )
                )
                .border(1.dp, XColors.Accent.copy(alpha = 0.65f), RoundedCornerShape(13.dp)),
            contentAlignment = Alignment.Center
        ) {
            GameArtworkIcon(
                type = GameIconType.PRISM_STACK,
                accent = XColors.Accent,
                secondary = XColors.NeonCyan,
                modifier = Modifier.size(28.dp)
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "xGames",
                    color = XColors.TextPrimary,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-0.5).sp
                )
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(XColors.AccentContainer)
                        .border(1.dp, XColors.Accent.copy(alpha = 0.5f), CircleShape)
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "$playableCount/$totalCount",
                        color = XColors.AccentBright,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
            Text(
                text = "CLASSIC GAMEPLAY · ${difficulty.label.uppercase()} MODE",
                color = XColors.Accent,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.4.sp
            )
        }

        XIconPillButton(
            icon = if (soundEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
            contentDescription = "Sound",
            active = soundEnabled,
            onClick = onToggleSound
        )
        Spacer(modifier = Modifier.width(8.dp))
        XIconPillButton(
            icon = Icons.Rounded.Settings,
            contentDescription = "Settings",
            active = true,
            onClick = onOpenSettings
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        color = XColors.Accent,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.6.sp
    )
}

@Composable
private fun FeaturedGameCard(
    game: GameDefinition,
    highScore: Long,
    bestLines: Int,
    playCount: Int,
    pulse: Float,
    onPlay: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.verticalGradient(
                    listOf(XColors.SurfaceRaised, XColors.Surface)
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(
                        game.accentColor.copy(alpha = 0.7f),
                        XColors.Border,
                        game.secondaryColor.copy(alpha = 0.45f)
                    )
                ),
                shape = RoundedCornerShape(20.dp)
            )
            .clickable(onClick = onPlay)
            .padding(18.dp)
    ) {
        // Hero Banner Art
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(152.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(XColors.BackgroundDeep)
                .border(1.dp, XColors.Border, RoundedCornerShape(14.dp))
        ) {
            when (game.iconType) {
                GameIconType.NEON_SERPENT -> SerpentHeroArtwork(pulse = pulse, modifier = Modifier.fillMaxSize())
                GameIconType.PRISM_BREAKER -> BreakerHeroArtwork(pulse = pulse, modifier = Modifier.fillMaxSize())
                GameIconType.CYBER_MAZE -> MazeHeroArtwork(pulse = pulse, modifier = Modifier.fillMaxSize())
                GameIconType.VOID_INVADERS -> InvadersHeroArtwork(pulse = pulse, modifier = Modifier.fillMaxSize())
                GameIconType.HEX_SWEEPER -> SweeperHeroArtwork(pulse = pulse, modifier = Modifier.fillMaxSize())
                else -> PrismHeroArtwork(pulse = pulse, modifier = Modifier.fillMaxSize())
            }

            // Top-left live badge
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
                    .clip(CircleShape)
                    .background(Color(0xCC121214))
                    .border(1.dp, game.accentColor.copy(alpha = 0.6f), CircleShape)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(XColors.Success)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = game.badge,
                    color = XColors.TextPrimary,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp
                )
            }

            // Bottom-left inspiration pill
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xCC121214))
                    .border(1.dp, XColors.Border, RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "REIMAGINES: ${game.classicInspiration.uppercase()}",
                    color = XColors.TextMuted,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = game.title,
            color = XColors.TextPrimary,
            fontSize = 24.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 0.6.sp
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = game.tagline,
            color = XColors.TextMuted,
            fontSize = 13.sp,
            lineHeight = 19.sp
        )

        Spacer(modifier = Modifier.height(14.dp))

        // Quick stats row
        val secondaryMetricLabel = when (game.id) {
            "neon_serpent" -> "BEST LENGTH"
            "prism_breaker" -> "BEST STAGE"
            "cyber_maze", "void_invaders" -> "BEST WAVE"
            "hex_sweeper" -> "BEST SECTOR"
            else -> "BEST LINES"
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MiniStatBadge("HIGH SCORE", highScore.toString(), game.accentColor, Modifier.weight(1f))
            MiniStatBadge(secondaryMetricLabel, bestLines.toString(), game.secondaryColor, Modifier.weight(1f))
            MiniStatBadge("RUNS", playCount.toString(), XColors.TextMuted, Modifier.weight(0.75f))
        }

        Spacer(modifier = Modifier.height(16.dp))

        XPrimaryButton(
            label = "PLAY ${game.title}",
            icon = Icons.Rounded.PlayArrow,
            accentColor = game.accentColor,
            onClick = onPlay
        )
    }
}

@Composable
private fun MiniStatBadge(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(XColors.Background)
            .border(1.dp, XColors.Border, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp)
    ) {
        Text(
            text = label,
            color = accent,
            fontSize = 8.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.1.sp
        )
        Text(
            text = value,
            color = XColors.TextPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Black,
            fontFamily = FontFamily.Monospace
        )
    }
}

@Composable
private fun VaultGameCard(
    game: GameDefinition,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(XColors.Surface)
            .border(1.dp, XColors.Border, RoundedCornerShape(16.dp))
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(game.accentColor.copy(alpha = 0.12f))
                    .border(1.dp, game.accentColor.copy(alpha = 0.35f), RoundedCornerShape(11.dp)),
                contentAlignment = Alignment.Center
            ) {
                GameArtworkIcon(
                    type = game.iconType,
                    accent = game.accentColor,
                    secondary = game.secondaryColor,
                    modifier = Modifier.size(22.dp)
                )
            }

            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(XColors.Background)
                    .border(1.dp, XColors.Border, CircleShape)
                    .padding(horizontal = 7.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = XColors.TextSubtle,
                    modifier = Modifier.size(10.dp)
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = game.badge,
                    color = XColors.TextSubtle,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.9.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = game.title,
            color = XColors.TextPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = game.classicInspiration,
            color = game.accentColor,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(5.dp))
        Text(
            text = game.tagline,
            color = XColors.TextSubtle,
            fontSize = 11.sp,
            lineHeight = 15.sp,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun HubFooter(totalPlays: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(XColors.DrawerSurface)
            .border(1.dp, XColors.Border, RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "XGAMES ENGINE v1.0 · MODULAR ARCADE",
            color = XColors.TextSubtle,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.1.sp
        )
        Text(
            text = "$totalPlays RUNS",
            color = XColors.Accent,
            fontSize = 10.sp,
            fontWeight = FontWeight.Black,
            fontFamily = FontFamily.Monospace
        )
    }
}

@Composable
private fun SweeperHeroArtwork(pulse: Float, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // 5x3 Illuminated Obsidian Tile Preview Grid
        val cols = 6
        val rows = 3
        val cell = 30.dp.toPx()
        val gap = 6.dp.toPx()
        val gridW = cols * cell + (cols - 1) * gap
        val gridH = rows * cell + (rows - 1) * gap
        val ox = (w - gridW) * 0.5f
        val oy = (h - gridH) * 0.5f

        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val tx = ox + c * (cell + gap)
                val ty = oy + r * (cell + gap)
                val isFlag = (r == 1 && c == 4) || (r == 0 && c == 2)
                val isRevealed = (r == 1 && c in 1..3) || (r == 2 && c in 2..3)
                val cr = CornerRadius(6.dp.toPx(), 6.dp.toPx())

                when {
                    isFlag -> {
                        drawRoundRect(XColors.AccentContainer, Offset(tx, ty), Size(cell, cell), cr)
                        drawRoundRect(
                            XColors.Accent.copy(alpha = 0.7f + pulse * 0.3f),
                            Offset(tx, ty),
                            Size(cell, cell),
                            cr,
                            style = Stroke(width = 1.6.dp.toPx())
                        )
                        val flag = Path().apply {
                            moveTo(tx + cell * 0.38f, ty + cell * 0.24f)
                            lineTo(tx + cell * 0.72f, ty + cell * 0.42f)
                            lineTo(tx + cell * 0.38f, ty + cell * 0.58f)
                            close()
                        }
                        drawPath(flag, color = XColors.Accent)
                    }
                    isRevealed -> {
                        drawRoundRect(Color(0xFF0E0E13), Offset(tx, ty), Size(cell, cell), cr)
                        drawRoundRect(XColors.NeonCyan.copy(alpha = 0.35f), Offset(tx, ty), Size(cell, cell), cr, style = Stroke(1.dp.toPx()))
                        drawCircle(
                            color = if (c == 3) XColors.NeonEmerald else XColors.NeonCyan,
                            radius = 3.5.dp.toPx(),
                            center = Offset(tx + cell * 0.5f, ty + cell * 0.5f)
                        )
                    }
                    else -> {
                        drawRoundRect(Color(0xFF22222B), Offset(tx, ty), Size(cell, cell), cr)
                        drawRoundRect(XColors.Border, Offset(tx, ty), Size(cell, cell), cr, style = Stroke(1.dp.toPx()))
                    }
                }
            }
        }

        // Expanding Sonar Radar Pulse Ring
        val sonarR = (26f + pulse * 48f).dp.toPx()
        drawCircle(
            color = XColors.NeonRose.copy(alpha = (1f - pulse) * 0.55f),
            radius = sonarR,
            center = Offset(w * 0.46f, h * 0.52f),
            style = Stroke(width = 2.dp.toPx())
        )
    }
}

@Composable
private fun InvadersHeroArtwork(pulse: Float, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Subtle nebula bloom
        drawCircle(
            brush = Brush.radialGradient(
                listOf(XColors.NeonViolet.copy(alpha = 0.24f), Color.Transparent),
                center = Offset(w * 0.5f, h * 0.34f),
                radius = w * 0.55f
            ),
            radius = w * 0.55f,
            center = Offset(w * 0.5f, h * 0.34f)
        )

        // Formation of 5 geometric neon drones hovering
        val driftX = (pulse - 0.5f) * 18.dp.toPx()
        val colors = listOf(XColors.NeonViolet, XColors.NeonRose, XColors.NeonCyan)
        for (row in 0..1) {
            val cy = 30.dp.toPx() + row * 28.dp.toPx()
            for (c in 0..4) {
                val cx = w * (0.20f + c * 0.15f) + driftX
                val col = colors[(row + c) % colors.size]
                val s = 10.dp.toPx()
                val drone = Path().apply {
                    moveTo(cx, cy - s * 0.7f)
                    lineTo(cx + s, cy + s * 0.35f)
                    lineTo(cx, cy + s * 0.15f)
                    lineTo(cx - s, cy + s * 0.35f)
                    close()
                }
                drawPath(drone, color = col)
                drawCircle(Color.White, radius = 2.dp.toPx(), center = Offset(cx, cy))
            }
        }

        // Glowing plasma bolt firing upward
        val shipX = w * 0.5f - driftX * 0.6f
        val shipY = h - 24.dp.toPx()
        val boltY = h * (0.64f - pulse * 0.22f)
        drawLine(
            color = XColors.Accent.copy(alpha = 0.45f),
            start = Offset(shipX, boltY),
            end = Offset(shipX, boltY + 18.dp.toPx()),
            strokeWidth = 6.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawLine(
            color = Color.White,
            start = Offset(shipX, boltY),
            end = Offset(shipX, boltY + 12.dp.toPx()),
            strokeWidth = 2.2.dp.toPx(),
            cap = StrokeCap.Round
        )

        // Obsidian Interceptor Ship at bottom
        val ship = Path().apply {
            moveTo(shipX, shipY - 14.dp.toPx())
            lineTo(shipX + 16.dp.toPx(), shipY + 10.dp.toPx())
            lineTo(shipX, shipY + 4.dp.toPx())
            lineTo(shipX - 16.dp.toPx(), shipY + 10.dp.toPx())
            close()
        }
        drawPath(ship, color = XColors.Accent)
        drawCircle(XColors.NeonCyan, radius = 3.dp.toPx(), center = Offset(shipX, shipY - 2.dp.toPx()))
    }
}

@Composable
private fun MazeHeroArtwork(pulse: Float, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Laser-etched corridor walls top & bottom
        val corrTop = h * 0.28f
        val corrBot = h * 0.72f
        val wallCol = XColors.NeonCobalt
        drawLine(wallCol.copy(alpha = 0.25f), Offset(0f, corrTop), Offset(w, corrTop), strokeWidth = 8.dp.toPx())
        drawLine(wallCol.copy(alpha = 0.90f), Offset(0f, corrTop), Offset(w, corrTop), strokeWidth = 2.dp.toPx())
        drawLine(wallCol.copy(alpha = 0.25f), Offset(0f, corrBot), Offset(w, corrBot), strokeWidth = 8.dp.toPx())
        drawLine(wallCol.copy(alpha = 0.90f), Offset(0f, corrBot), Offset(w, corrBot), strokeWidth = 2.dp.toPx())

        val midY = h * 0.50f

        // Energy pellets ahead of the runner
        for (i in 0..4) {
            val px = w * (0.56f + i * 0.09f)
            val isPower = i == 4
            if (isPower) {
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(XColors.NeonGold.copy(alpha = 0.55f), Color.Transparent),
                        center = Offset(px, midY),
                        radius = 22.dp.toPx()
                    ),
                    radius = 22.dp.toPx(),
                    center = Offset(px, midY)
                )
                drawCircle(XColors.NeonGold, radius = (7f + pulse * 2f).dp.toPx(), center = Offset(px, midY))
                drawCircle(Color.White, radius = 3.5.dp.toPx(), center = Offset(px, midY))
            } else {
                drawCircle(XColors.Accent.copy(alpha = 0.30f), radius = 6.dp.toPx(), center = Offset(px, midY))
                drawCircle(XColors.AccentBright, radius = 3.dp.toPx(), center = Offset(px, midY))
            }
        }

        // Plasma-Arc Runner gliding right
        val rx = w * (0.42f + (pulse - 0.5f) * 0.05f)
        val rr = 17.dp.toPx()
        drawCircle(
            brush = Brush.radialGradient(
                listOf(XColors.NeonGold.copy(alpha = 0.50f), Color.Transparent),
                center = Offset(rx, midY),
                radius = rr * 2.1f
            ),
            radius = rr * 2.1f,
            center = Offset(rx, midY)
        )
        val mouth = 14f + pulse * 24f
        drawArc(
            color = XColors.NeonGold,
            startAngle = mouth,
            sweepAngle = 360f - mouth * 2f,
            useCenter = true,
            topLeft = Offset(rx - rr, midY - rr),
            size = Size(rr * 2f, rr * 2f)
        )

        // Spectral Neon Hunter pursuing behind
        val hx = w * (0.20f + (pulse - 0.5f) * 0.04f)
        val hr = 15.dp.toPx()
        drawCircle(
            brush = Brush.radialGradient(
                listOf(XColors.NeonRose.copy(alpha = 0.42f), Color.Transparent),
                center = Offset(hx, midY),
                radius = hr * 2.0f
            ),
            radius = hr * 2.0f,
            center = Offset(hx, midY)
        )
        val hunterPath = Path().apply {
            moveTo(hx - hr, midY)
            cubicTo(hx - hr, midY - hr * 1.2f, hx + hr, midY - hr * 1.2f, hx + hr, midY)
            lineTo(hx + hr, midY + hr)
            lineTo(hx + hr * 0.45f, midY + hr * 0.72f)
            lineTo(hx, midY + hr)
            lineTo(hx - hr * 0.45f, midY + hr * 0.72f)
            lineTo(hx - hr, midY + hr)
            close()
        }
        drawPath(hunterPath, color = XColors.NeonRose)
        drawCircle(Color.White, radius = 3.5.dp.toPx(), center = Offset(hx - 4.dp.toPx(), midY - 2.dp.toPx()))
        drawCircle(Color.White, radius = 3.5.dp.toPx(), center = Offset(hx + 5.dp.toPx(), midY - 2.dp.toPx()))
        drawCircle(XColors.BackgroundDeep, radius = 1.8.dp.toPx(), center = Offset(hx - 2.5.dp.toPx(), midY - 2.dp.toPx()))
        drawCircle(XColors.BackgroundDeep, radius = 1.8.dp.toPx(), center = Offset(hx + 6.5.dp.toPx(), midY - 2.dp.toPx()))
    }
}

@Composable
private fun BreakerHeroArtwork(pulse: Float, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Subtle grid dots
        val step = 20.dp.toPx()
        var gx = step
        while (gx < w) {
            var gy = step
            while (gy < h) {
                drawCircle(
                    color = XColors.Border.copy(alpha = 0.40f),
                    radius = 1.2.dp.toPx(),
                    center = Offset(gx, gy)
                )
                gy += step
            }
            gx += step
        }

        // Row of glowing faceted crystal bricks
        val cols = 6
        val brickGap = 6.dp.toPx()
        val marginX = 24.dp.toPx()
        val bw = (w - marginX * 2 - brickGap * (cols - 1)) / cols
        val bh = 16.dp.toPx()
        val palette = listOf(XColors.NeonRose, XColors.Accent, XColors.NeonGold, XColors.NeonEmerald, XColors.NeonCyan, XColors.NeonViolet)

        for (row in 0..1) {
            val by = 22.dp.toPx() + row * (bh + 6.dp.toPx())
            for (c in 0 until cols) {
                // Leave a shattered gap on row 1 col 3
                if (row == 1 && c == 3) continue
                val bx = marginX + c * (bw + brickGap)
                val col = palette[(c + row) % palette.size]
                drawRoundRect(
                    color = col.copy(alpha = 0.24f),
                    topLeft = Offset(bx - 1.dp.toPx(), by - 1.dp.toPx()),
                    size = Size(bw + 2.dp.toPx(), bh + 2.dp.toPx()),
                    cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                )
                drawRoundRect(
                    brush = Brush.linearGradient(listOf(col, col.copy(alpha = 0.55f)), Offset(bx, by), Offset(bx + bw, by + bh)),
                    topLeft = Offset(bx, by),
                    size = Size(bw, bh),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.45f),
                    topLeft = Offset(bx + 3.dp.toPx(), by + 2.dp.toPx()),
                    size = Size(bw - 6.dp.toPx(), bh * 0.28f),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                )
            }
        }

        // Plasma ball with diagonal comet trail bouncing upward
        val ballX = w * (0.48f + (pulse - 0.5f) * 0.16f)
        val ballY = h * (0.56f - (pulse - 0.5f) * 0.14f)
        val tailStart = Offset(ballX - 42.dp.toPx(), ballY + 34.dp.toPx())
        drawLine(
            brush = Brush.linearGradient(
                listOf(Color.Transparent, XColors.NeonCyan.copy(alpha = 0.65f)),
                start = tailStart,
                end = Offset(ballX, ballY)
            ),
            start = tailStart,
            end = Offset(ballX, ballY),
            strokeWidth = 9.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawCircle(
            brush = Brush.radialGradient(
                listOf(XColors.NeonCyan.copy(alpha = 0.65f), Color.Transparent),
                center = Offset(ballX, ballY),
                radius = 24.dp.toPx()
            ),
            radius = 24.dp.toPx(),
            center = Offset(ballX, ballY)
        )
        drawCircle(XColors.NeonCyan, radius = 7.dp.toPx(), center = Offset(ballX, ballY))
        drawCircle(Color.White, radius = 3.8.dp.toPx(), center = Offset(ballX, ballY))

        // Glowing Energy-Core Paddle at bottom
        val pw = 92.dp.toPx()
        val ph = 13.dp.toPx()
        val px = w * 0.5f - pw * 0.5f + (pulse - 0.5f) * 24.dp.toPx()
        val py = h - 24.dp.toPx()
        drawRoundRect(
            color = XColors.NeonCyan.copy(alpha = 0.28f),
            topLeft = Offset(px - 3.dp.toPx(), py - 3.dp.toPx()),
            size = Size(pw + 6.dp.toPx(), ph + 6.dp.toPx()),
            cornerRadius = CornerRadius(ph, ph)
        )
        drawRoundRect(
            color = XColors.SurfaceRaised,
            topLeft = Offset(px, py),
            size = Size(pw, ph),
            cornerRadius = CornerRadius(ph * 0.5f, ph * 0.5f)
        )
        drawRoundRect(
            brush = Brush.horizontalGradient(listOf(XColors.NeonCyan, Color.White, XColors.NeonCyan), px, px + pw),
            topLeft = Offset(px + 8.dp.toPx(), py + 2.dp.toPx()),
            size = Size(pw - 16.dp.toPx(), ph * 0.36f),
            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
        )
    }
}

@Composable
private fun SerpentHeroArtwork(pulse: Float, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Subtle micro-dot matrix
        val step = 20.dp.toPx()
        var gx = step
        while (gx < w) {
            var gy = step
            while (gy < h) {
                drawCircle(
                    color = XColors.Border.copy(alpha = 0.42f),
                    radius = 1.2.dp.toPx(),
                    center = Offset(gx, gy)
                )
                gy += step
            }
            gx += step
        }

        // Bioluminescent ribbon curve
        val points = (0..18).map { i ->
            val frac = i / 18f
            val px = w * (0.12f + frac * 0.58f)
            val py = h * 0.52f + sin((frac * 2.4 + pulse * 0.6) * PI).toFloat() * h * 0.20f
            Offset(px, py)
        }

        val ribbonPath = Path().apply {
            moveTo(points.first().x, points.first().y)
            for (i in 1 until points.size) lineTo(points[i].x, points[i].y)
        }
        drawPath(
            path = ribbonPath,
            color = XColors.NeonEmerald.copy(alpha = 0.22f),
            style = Stroke(width = 24.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        for (i in 0 until points.size - 1) {
            val frac = i.toFloat() / (points.size - 1)
            val widthPx = (6f + frac * 10f).dp.toPx()
            val segColor = lerp(XColors.NeonCyan, XColors.NeonEmerald, frac)
            drawLine(segColor, points[i], points[i + 1], strokeWidth = widthPx, cap = StrokeCap.Round)
            drawLine(
                Color.White.copy(alpha = 0.35f + frac * 0.25f),
                points[i],
                points[i + 1],
                strokeWidth = widthPx * 0.32f,
                cap = StrokeCap.Round
            )
        }

        // Serpent head + glowing eyes
        val head = points.last()
        drawCircle(XColors.NeonEmerald, radius = 9.5.dp.toPx(), center = head)
        drawCircle(XColors.BackgroundDeep, radius = 2.2.dp.toPx(), center = Offset(head.x + 3.dp.toPx(), head.y - 3.dp.toPx()))
        drawCircle(XColors.BackgroundDeep, radius = 2.2.dp.toPx(), center = Offset(head.x + 3.dp.toPx(), head.y + 3.dp.toPx()))

        // Pulsing Magnetic Orb target
        val orbCenter = Offset(w * 0.84f, h * 0.48f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(XColors.Accent.copy(alpha = 0.42f + pulse * 0.14f), Color.Transparent),
                center = orbCenter,
                radius = 44.dp.toPx()
            ),
            radius = 44.dp.toPx(),
            center = orbCenter
        )
        drawCircle(
            color = XColors.Accent.copy(alpha = 0.65f),
            radius = (14f + pulse * 3f).dp.toPx(),
            center = orbCenter,
            style = Stroke(width = 1.6.dp.toPx())
        )
        drawCircle(XColors.Accent, radius = 8.dp.toPx(), center = orbCenter)
        drawCircle(XColors.AccentBright, radius = 4.dp.toPx(), center = orbCenter)
    }
}

@Composable
private fun PrismHeroArtwork(pulse: Float, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Subtle micro-dot grid
        val step = 20.dp.toPx()
        var gx = step
        while (gx < w) {
            var gy = step
            while (gy < h) {
                drawCircle(
                    color = XColors.Border.copy(alpha = 0.45f),
                    radius = 1.2.dp.toPx(),
                    center = Offset(gx, gy)
                )
                gy += step
            }
            gx += step
        }

        // Glow behind floating prism cluster
        val center = Offset(w * 0.65f, h * 0.52f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    XColors.Accent.copy(alpha = 0.28f + pulse * 0.12f),
                    XColors.NeonCyan.copy(alpha = 0.08f),
                    Color.Transparent
                ),
                center = center,
                radius = h * 0.85f
            ),
            radius = h * 0.85f,
            center = center
        )

        // Draw floating glass tetromino blocks on the right side
        val cell = 26.dp.toPx()
        val ox = w * 0.52f
        val oy = h * 0.18f + (pulse - 0.5f) * 6.dp.toPx()

        // T-piece in glowing Warm Orange
        drawGlassPreviewBlock(ox + cell * 1, oy, cell, XColors.Accent)
        drawGlassPreviewBlock(ox, oy + cell, cell, XColors.Accent)
        drawGlassPreviewBlock(ox + cell, oy + cell, cell, XColors.Accent)
        drawGlassPreviewBlock(ox + cell * 2, oy + cell, cell, XColors.Accent)

        // I-piece beam in Neon Cyan
        val iy = h * 0.68f - (pulse - 0.5f) * 4.dp.toPx()
        drawGlassPreviewBlock(ox - cell * 0.5f, iy, cell, XColors.NeonCyan)
        drawGlassPreviewBlock(ox + cell * 0.5f, iy, cell, XColors.NeonCyan)
        drawGlassPreviewBlock(ox + cell * 1.5f, iy, cell, XColors.NeonCyan)
        drawGlassPreviewBlock(ox + cell * 2.5f, iy, cell, XColors.NeonCyan)

        // L-piece accent in Neon Violet
        val vx = w * 0.14f
        val vy = h * 0.34f - (pulse - 0.5f) * 5.dp.toPx()
        drawGlassPreviewBlock(vx, vy, cell * 0.82f, XColors.NeonViolet)
        drawGlassPreviewBlock(vx, vy + cell * 0.82f, cell * 0.82f, XColors.NeonViolet)
        drawGlassPreviewBlock(vx + cell * 0.82f, vy + cell * 0.82f, cell * 0.82f, XColors.NeonViolet)
    }
}

private fun DrawScope.drawGlassPreviewBlock(x: Float, y: Float, sizePx: Float, color: Color) {
    val pad = 2.dp.toPx()
    val s = sizePx - pad * 2
    val cr = CornerRadius(5.dp.toPx(), 5.dp.toPx())

    // Outer bloom
    drawRoundRect(
        color = color.copy(alpha = 0.22f),
        topLeft = Offset(x - 1.dp.toPx(), y - 1.dp.toPx()),
        size = Size(sizePx + 2.dp.toPx(), sizePx + 2.dp.toPx()),
        cornerRadius = CornerRadius(7.dp.toPx(), 7.dp.toPx())
    )
    // Core crystal fill
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(color.copy(alpha = 0.92f), color.copy(alpha = 0.45f)),
            start = Offset(x, y),
            end = Offset(x + sizePx, y + sizePx)
        ),
        topLeft = Offset(x + pad, y + pad),
        size = Size(s, s),
        cornerRadius = cr
    )
    // Specular highlight
    drawRoundRect(
        color = Color.White.copy(alpha = 0.42f),
        topLeft = Offset(x + pad + 3.dp.toPx(), y + pad + 2.5.dp.toPx()),
        size = Size(s - 6.dp.toPx(), s * 0.26f),
        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
    )
    // Crisp rim
    drawRoundRect(
        color = Color.White.copy(alpha = 0.35f),
        topLeft = Offset(x + pad, y + pad),
        size = Size(s, s),
        cornerRadius = cr,
        style = Stroke(width = 1.dp.toPx())
    )
}

@Composable
fun GameArtworkIcon(
    type: GameIconType,
    accent: Color,
    secondary: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        when (type) {
            GameIconType.PRISM_STACK -> {
                val u = w / 3f
                val coords = listOf(1 to 0, 0 to 1, 1 to 1, 2 to 1)
                coords.forEach { (cx, cy) ->
                    drawRoundRect(
                        color = if (cx == 1 && cy == 1) secondary else accent,
                        topLeft = Offset(cx * u + 1.5f, cy * u + h * 0.16f + 1.5f),
                        size = Size(u - 3f, u - 3f),
                        cornerRadius = CornerRadius(3f, 3f)
                    )
                }
            }
            GameIconType.NEON_SERPENT -> {
                val path = Path().apply {
                    moveTo(w * 0.15f, h * 0.75f)
                    lineTo(w * 0.45f, h * 0.75f)
                    lineTo(w * 0.45f, h * 0.30f)
                    lineTo(w * 0.80f, h * 0.30f)
                }
                drawPath(path, color = accent, style = Stroke(width = w * 0.18f))
                drawCircle(color = secondary, radius = w * 0.12f, center = Offset(w * 0.82f, h * 0.72f))
            }
            GameIconType.PRISM_BREAKER -> {
                drawRoundRect(accent, Offset(w * 0.1f, h * 0.15f), Size(w * 0.36f, h * 0.16f), CornerRadius(3f, 3f))
                drawRoundRect(secondary, Offset(w * 0.54f, h * 0.15f), Size(w * 0.36f, h * 0.16f), CornerRadius(3f, 3f))
                drawCircle(Color.White, radius = w * 0.10f, center = Offset(w * 0.55f, h * 0.54f))
                drawRoundRect(accent, Offset(w * 0.22f, h * 0.78f), Size(w * 0.56f, h * 0.14f), CornerRadius(4f, 4f))
            }
            GameIconType.CYBER_MAZE -> {
                drawArc(
                    color = accent,
                    startAngle = 35f,
                    sweepAngle = 290f,
                    useCenter = true,
                    topLeft = Offset(w * 0.12f, h * 0.12f),
                    size = Size(w * 0.76f, h * 0.76f)
                )
            }
            GameIconType.VOID_INVADERS -> {
                val ship = Path().apply {
                    moveTo(w * 0.5f, h * 0.12f)
                    lineTo(w * 0.86f, h * 0.82f)
                    lineTo(w * 0.5f, h * 0.65f)
                    lineTo(w * 0.14f, h * 0.82f)
                    close()
                }
                drawPath(ship, color = accent)
                drawCircle(secondary, radius = w * 0.09f, center = Offset(w * 0.5f, h * 0.45f))
            }
            GameIconType.HEX_SWEEPER -> {
                val hex = Path().apply {
                    for (i in 0..5) {
                        val a = (i * 60.0 - 30.0) * PI / 180.0
                        val px = w * 0.5f + (w * 0.40f * cos(a)).toFloat()
                        val py = h * 0.5f + (h * 0.40f * sin(a)).toFloat()
                        if (i == 0) moveTo(px, py) else lineTo(px, py)
                    }
                    close()
                }
                drawPath(hex, color = accent, style = Stroke(width = w * 0.10f))
                drawCircle(secondary, radius = w * 0.13f, center = Offset(w * 0.5f, h * 0.5f))
            }
        }
    }
}

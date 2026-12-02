package com.xgames.core.ui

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xgames.core.engine.GameDifficulty
import com.xgames.core.theme.XColors

@Composable
fun XIconPillButton(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean = false,
    accentColor: Color = XColors.Accent,
    onClick: () -> Unit
) {
    val bg = if (active) accentColor.copy(alpha = 0.16f) else XColors.SurfaceRaised
    val border = if (active) accentColor.copy(alpha = 0.55f) else XColors.Border
    val tint = if (active) accentColor else XColors.TextMuted

    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(19.dp)
        )
    }
}

@Composable
fun XGameTopBar(
    title: String,
    subtitle: String,
    accentColor: Color,
    isPaused: Boolean,
    soundEnabled: Boolean,
    onBack: () -> Unit,
    onTogglePause: () -> Unit,
    onToggleSound: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        XIconPillButton(
            icon = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = "Back to xGames Hub",
            onClick = onBack
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = XColors.TextPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 0.4.sp
            )
            Text(
                text = subtitle.uppercase(),
                color = accentColor,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.4.sp
            )
        }

        XIconPillButton(
            icon = if (soundEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
            contentDescription = "Toggle Sound",
            active = soundEnabled,
            accentColor = accentColor,
            onClick = onToggleSound
        )

        Spacer(modifier = Modifier.width(8.dp))

        XIconPillButton(
            icon = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
            contentDescription = if (isPaused) "Resume" else "Pause",
            active = isPaused,
            accentColor = accentColor,
            onClick = onTogglePause
        )
    }
}

@Composable
fun XStatPill(
    label: String,
    value: String,
    accentColor: Color = XColors.Accent,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(XColors.Surface)
            .border(1.dp, XColors.Border, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label.uppercase(),
            color = accentColor,
            fontSize = 8.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.2.sp
        )
        Spacer(modifier = Modifier.height(1.dp))
        Text(
            text = value,
            color = XColors.TextPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.Black,
            fontFamily = FontFamily.Monospace
        )
    }
}

@Composable
fun XDifficultySelector(
    selected: GameDifficulty,
    accentColor: Color,
    onSelect: (GameDifficulty) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            GameDifficulty.entries.forEach { mode ->
                val isSelected = mode == selected
                val bg = if (isSelected) accentColor.copy(alpha = 0.20f) else XColors.Background
                val border = if (isSelected) accentColor else XColors.Border
                val fg = if (isSelected) accentColor else XColors.TextMuted

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(bg)
                        .border(1.dp, border, RoundedCornerShape(9.dp))
                        .clickable { onSelect(mode) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = mode.shortLabel,
                        color = fg,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.8.sp
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = selected.description,
            color = XColors.TextSubtle,
            fontSize = 10.5.sp,
            lineHeight = 14.sp
        )
    }
}

@Composable
fun XPauseOverlay(
    gameTitle: String,
    accentColor: Color,
    soundEnabled: Boolean,
    hapticsEnabled: Boolean,
    showArcadeControls: Boolean,
    difficulty: GameDifficulty = GameDifficulty.PROGRESSIVE,
    onSelectDifficulty: ((GameDifficulty) -> Unit)? = null,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onToggleSound: () -> Unit,
    onToggleHaptics: () -> Unit,
    onToggleArcadeControls: () -> Unit,
    onExit: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xD80A0A0D))
            .clickable(enabled = true, onClick = {}),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.84f)
                .clip(RoundedCornerShape(18.dp))
                .background(XColors.Surface)
                .border(1.dp, accentColor.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "PAUSED",
                color = accentColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.2.sp
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = gameTitle,
                color = XColors.TextPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Black
            )

            Spacer(modifier = Modifier.height(18.dp))

            XPrimaryButton(
                label = "RESUME",
                icon = Icons.Rounded.PlayArrow,
                accentColor = accentColor,
                onClick = onResume
            )

            Spacer(modifier = Modifier.height(10.dp))

            XSecondaryButton(
                label = "RESTART RUN",
                icon = Icons.Rounded.Refresh,
                onClick = onRestart
            )

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                XToggleChip(
                    label = if (soundEnabled) "SFX ON" else "SFX OFF",
                    icon = if (soundEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                    active = soundEnabled,
                    accentColor = accentColor,
                    modifier = Modifier.weight(1f),
                    onClick = onToggleSound
                )
                XToggleChip(
                    label = if (hapticsEnabled) "HAPTICS" else "MUTED",
                    icon = Icons.Rounded.Vibration,
                    active = hapticsEnabled,
                    accentColor = accentColor,
                    modifier = Modifier.weight(1f),
                    onClick = onToggleHaptics
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            XToggleChip(
                label = if (showArcadeControls) "ARCADE PAD: VISIBLE" else "ARCADE PAD: GESTURES ONLY",
                icon = null,
                active = showArcadeControls,
                accentColor = accentColor,
                modifier = Modifier.fillMaxWidth(),
                onClick = onToggleArcadeControls
            )

            if (onSelectDifficulty != null) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "DIFFICULTY",
                    color = accentColor,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.4.sp,
                    modifier = Modifier.align(Alignment.Start)
                )
                Spacer(modifier = Modifier.height(6.dp))
                XDifficultySelector(
                    selected = difficulty,
                    accentColor = accentColor,
                    onSelect = onSelectDifficulty
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "EXIT TO XGAMES HUB",
                color = XColors.TextMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onExit)
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            )
        }
    }
}

@Composable
fun XGameOverOverlay(
    gameTitle: String,
    score: Long,
    highScore: Long,
    isNewRecord: Boolean,
    stats: List<Pair<String, String>>,
    accentColor: Color,
    onPlayAgain: () -> Unit,
    onExit: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xE20A0A0D))
            .clickable(enabled = true, onClick = {}),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.86f)
                .clip(RoundedCornerShape(20.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(XColors.SurfaceRaised, XColors.Surface)
                    )
                )
                .border(
                    1.dp,
                    if (isNewRecord) XColors.Accent else XColors.Border,
                    RoundedCornerShape(20.dp)
                )
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (isNewRecord) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(XColors.AccentContainer)
                        .border(1.dp, XColors.Accent, CircleShape)
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "NEW HIGH SCORE",
                        color = XColors.AccentBright,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.6.sp
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            Text(
                text = "RUN COMPLETE",
                color = XColors.TextMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp
            )
            Text(
                text = score.toString(),
                color = XColors.TextPrimary,
                fontSize = 42.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Monospace
            )
            Text(
                text = "BEST $highScore · $gameTitle",
                color = XColors.TextSubtle,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                stats.forEach { (label, value) ->
                    XStatPill(
                        label = label,
                        value = value,
                        accentColor = accentColor,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            XPrimaryButton(
                label = "PLAY AGAIN",
                icon = Icons.Rounded.Refresh,
                accentColor = accentColor,
                onClick = onPlayAgain
            )

            Spacer(modifier = Modifier.height(10.dp))

            XSecondaryButton(
                label = "BACK TO HUB",
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                onClick = onExit
            )
        }
    }
}

@Composable
fun XPrimaryButton(
    label: String,
    icon: ImageVector?,
    accentColor: Color = XColors.Accent,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(accentColor, XColors.AccentBright)
                )
            )
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = XColors.Background,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = label,
            color = XColors.Background,
            fontSize = 14.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 1.2.sp
        )
    }
}

@Composable
fun XSecondaryButton(
    label: String,
    icon: ImageVector?,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(XColors.SurfaceRaised)
            .border(1.dp, XColors.Border, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = XColors.TextPrimary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = label,
            color = XColors.TextPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        )
    }
}

@Composable
private fun XToggleChip(
    label: String,
    icon: ImageVector?,
    active: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val bg = if (active) accentColor.copy(alpha = 0.14f) else XColors.Background
    val border = if (active) accentColor.copy(alpha = 0.5f) else XColors.Border
    val fg = if (active) accentColor else XColors.TextMuted

    Row(
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = label,
            color = fg,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp
        )
    }
}

package com.xgames.games.voidinvaders

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import com.xgames.core.engine.VisualFxEngine
import com.xgames.core.theme.XColors
import kotlin.math.sin
import kotlin.random.Random

/**
 * 60/120fps Compose Canvas renderer for VOID INVADERS.
 * Renders parallax obsidian starfield, 3 geometric neon invader classes,
 * holographic destructible energy shields, interceptor fighter, and plasma bolts.
 */
@Composable
fun VoidInvadersBoardCanvas(
    engine: VoidInvadersEngine,
    fx: VisualFxEngine,
    frameTick: Long,
    elapsedSeconds: Float,
    modifier: Modifier = Modifier
) {
    val stars = remember {
        val rng = Random(2026)
        List(44) {
            Triple(rng.nextFloat(), rng.nextFloat(), 0.4f + rng.nextFloat() * 0.9f)
        }
    }

    val calloutPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
    }
    val subCalloutPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
    }

    Canvas(modifier = modifier) {
        @Suppress("UNUSED_VARIABLE")
        val tick = frameTick

        val unit = minOf(
            size.width / VoidInvadersEngine.WORLD_W,
            size.height / VoidInvadersEngine.WORLD_H
        )
        val boardW = unit * VoidInvadersEngine.WORLD_W
        val boardH = unit * VoidInvadersEngine.WORLD_H

        val shakePx = fx.shakeMagnitude * unit * 0.28f
        val shakeX = if (shakePx > 0.2f) (Random.nextFloat() * 2f - 1f) * shakePx else 0f
        val shakeY = if (shakePx > 0.2f) (Random.nextFloat() * 2f - 1f) * shakePx else 0f

        val ox = (size.width - boardW) * 0.5f + shakeX
        val oy = (size.height - boardH) * 0.5f + shakeY
        val corner = CornerRadius(unit * 0.42f, unit * 0.42f)

        // 1. Deep Void Background
        drawRoundRect(
            color = XColors.BackgroundDeep,
            topLeft = Offset(ox, oy),
            size = Size(boardW, boardH),
            cornerRadius = corner
        )

        // Subtle nebula glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(XColors.NeonViolet.copy(alpha = 0.10f), Color.Transparent),
                center = Offset(ox + boardW * 0.5f, oy + boardH * 0.28f),
                radius = boardW * 0.85f
            ),
            radius = boardW * 0.85f,
            center = Offset(ox + boardW * 0.5f, oy + boardH * 0.28f)
        )

        // 2. Drifting Parallax Starfield
        for ((sx, sy, spd) in stars) {
            val yFrac = (sy + elapsedSeconds * 0.03f * spd) % 1f
            val px = ox + sx * boardW
            val py = oy + yFrac * boardH
            val twinkle = 0.35f + 0.5f * (0.5f + 0.5f * sin(elapsedSeconds * 3f * spd + sx * 20f))
            drawCircle(
                color = Color.White.copy(alpha = twinkle * 0.45f),
                radius = (unit * 0.032f * spd).coerceAtLeast(1.1f),
                center = Offset(px, py)
            )
        }

        // Subtle defense perimeter line
        val defY = oy + VoidInvadersEngine.DEFENSE_LINE_Y * unit
        drawLine(
            brush = Brush.horizontalGradient(
                listOf(Color.Transparent, XColors.Accent.copy(alpha = 0.35f), Color.Transparent),
                startX = ox,
                endX = ox + boardW
            ),
            start = Offset(ox + unit * 0.3f, defY),
            end = Offset(ox + boardW - unit * 0.3f, defY),
            strokeWidth = 1.4f
        )

        // 3. Destructible Holographic Energy Shields
        for (cell in engine.shields) {
            if (cell.hp <= 0) continue
            val sx = ox + cell.x * unit
            val sy = oy + cell.y * unit
            val sw = cell.width * unit
            val sh = cell.height * unit
            val alpha = if (cell.hp >= 2) 0.85f else 0.42f
            drawRoundRect(
                color = XColors.NeonEmerald.copy(alpha = alpha * 0.28f),
                topLeft = Offset(sx - 1f, sy - 1f),
                size = Size(sw + 2f, sh + 2f),
                cornerRadius = CornerRadius(unit * 0.06f, unit * 0.06f)
            )
            drawRoundRect(
                color = XColors.NeonEmerald.copy(alpha = alpha),
                topLeft = Offset(sx, sy),
                size = Size(sw, sh),
                cornerRadius = CornerRadius(unit * 0.05f, unit * 0.05f)
            )
        }

        // 4. Mystery Command Saucer
        engine.saucer?.let { s ->
            val sx = ox + s.x * unit
            val sy = oy + s.y * unit
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(XColors.NeonRose.copy(alpha = 0.48f), Color.Transparent),
                    center = Offset(sx, sy),
                    radius = unit * 1.15f
                ),
                radius = unit * 1.15f,
                center = Offset(sx, sy)
            )
            drawOval(
                color = XColors.NeonRose,
                topLeft = Offset(sx - unit * 0.56f, sy - unit * 0.20f),
                size = Size(unit * 1.12f, unit * 0.40f)
            )
            drawOval(
                color = Color(0xFFFECDD3),
                topLeft = Offset(sx - unit * 0.26f, sy - unit * 0.30f),
                size = Size(unit * 0.52f, unit * 0.26f)
            )
        }

        // 5. Orbital Invader Drones
        val wingPulse = sin(elapsedSeconds * 6f)
        for (inv in engine.invaders) {
            if (!inv.alive) continue
            drawInvaderDrone(
                cx = ox + inv.x * unit,
                cy = oy + inv.y * unit,
                unit = unit,
                tier = inv.tier,
                wingOsc = wingPulse
            )
        }

        // 6. Player Obsidian Interceptor Ship
        val blinkHidden = engine.playerInvulnTimer > 0f && ((elapsedSeconds * 16f).toInt() % 2 == 0)
        if (!blinkHidden && !engine.isGameOver) {
            drawInterceptorShip(
                cx = ox + engine.playerX * unit,
                cy = oy + VoidInvadersEngine.PLAYER_Y * unit,
                unit = unit,
                elapsedSeconds = elapsedSeconds
            )
        }

        // 7. Plasma Bolts
        for (bolt in engine.bolts) {
            val bx = ox + bolt.x * unit
            val by = oy + bolt.y * unit
            val tailDir = if (bolt.isPlayer) 1f else -1f
            val boltLen = unit * (if (bolt.isPlayer) 0.55f else 0.42f)

            drawLine(
                color = bolt.color.copy(alpha = 0.35f),
                start = Offset(bx, by),
                end = Offset(bx, by + tailDir * boltLen),
                strokeWidth = unit * 0.22f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color.White,
                start = Offset(bx, by),
                end = Offset(bx, by + tailDir * boltLen * 0.72f),
                strokeWidth = unit * 0.08f,
                cap = StrokeCap.Round
            )
        }

        // 8. Shockwaves & Shatter Particles
        for (ring in fx.shockwaves) {
            val alpha = (ring.life / ring.maxLife).coerceIn(0f, 1f)
            drawCircle(
                color = ring.color.copy(alpha = alpha * 0.75f),
                radius = ring.radius * unit,
                center = Offset(ox + ring.x * unit, oy + ring.y * unit),
                style = Stroke(width = (unit * 0.14f * alpha).coerceAtLeast(1.5f))
            )
        }
        for (p in fx.particles) {
            val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
            val px = ox + p.x * unit
            val py = oy + p.y * unit
            val rad = (p.size * unit * (0.4f + 0.6f * alpha)).coerceAtLeast(1.4f)
            drawCircle(color = p.color.copy(alpha = alpha * 0.92f), radius = rad, center = Offset(px, py))
            drawCircle(color = Color.White.copy(alpha = alpha * 0.6f), radius = rad * 0.42f, center = Offset(px, py))
        }

        // 9. Flash Overlay
        if (fx.flashAlpha > 0.01f) {
            drawRoundRect(
                color = fx.flashColor.copy(alpha = fx.flashAlpha.coerceIn(0f, 0.30f)),
                topLeft = Offset(ox, oy),
                size = Size(boardW, boardH),
                cornerRadius = corner
            )
        }

        // 10. Floating Callouts
        for (callout in fx.callouts) {
            val alpha = (callout.life / callout.maxLife).coerceIn(0f, 1f)
            val cx = ox + callout.x * unit
            val cy = oy + callout.y * unit

            calloutPaint.textSize = unit * 0.72f
            calloutPaint.color = callout.color.copy(alpha = alpha).toArgb()
            calloutPaint.setShadowLayer(unit * 0.36f, 0f, 0f, callout.color.copy(alpha = alpha * 0.85f).toArgb())
            drawContext.canvas.nativeCanvas.drawText(callout.text, cx, cy, calloutPaint)

            if (callout.subtext != null) {
                subCalloutPaint.textSize = unit * 0.38f
                subCalloutPaint.color = XColors.TextPrimary.copy(alpha = alpha).toArgb()
                drawContext.canvas.nativeCanvas.drawText(callout.subtext, cx, cy + unit * 0.45f, subCalloutPaint)
            }
        }

        // 11. Chamber Border
        drawRoundRect(
            color = XColors.Border,
            topLeft = Offset(ox, oy),
            size = Size(boardW, boardH),
            cornerRadius = corner,
            style = Stroke(width = 2.4f)
        )
    }
}

private fun DrawScope.drawInvaderDrone(
    cx: Float,
    cy: Float,
    unit: Float,
    tier: InvaderTier,
    wingOsc: Float
) {
    val hw = VoidInvadersEngine.INVADER_HALF_W * unit
    val hh = VoidInvadersEngine.INVADER_HALF_H * unit
    val wingLift = wingOsc * hh * 0.25f

    // Outer neon bloom
    drawCircle(
        color = tier.color.copy(alpha = 0.20f),
        radius = hw * 1.45f,
        center = Offset(cx, cy)
    )

    val hull = Path().apply {
        when (tier) {
            InvaderTier.COMMANDER -> {
                // Sleek diamond crown drone
                moveTo(cx, cy - hh * 1.15f)
                lineTo(cx + hw * 1.05f, cy + wingLift)
                lineTo(cx + hw * 0.45f, cy + hh * 1.05f)
                lineTo(cx - hw * 0.45f, cy + hh * 1.05f)
                lineTo(cx - hw * 1.05f, cy + wingLift)
                close()
            }
            InvaderTier.SENTINEL -> {
                // Twin-wing interceptor drone
                moveTo(cx - hw * 0.55f, cy - hh)
                lineTo(cx + hw * 0.55f, cy - hh)
                lineTo(cx + hw * 1.05f, cy + hh * 0.3f + wingLift)
                lineTo(cx + hw * 0.40f, cy + hh)
                lineTo(cx - hw * 0.40f, cy + hh)
                lineTo(cx - hw * 1.05f, cy + hh * 0.3f + wingLift)
                close()
            }
            InvaderTier.SCOUT -> {
                // Compact chevron drone
                moveTo(cx, cy - hh)
                lineTo(cx + hw, cy + hh * 0.8f - wingLift)
                lineTo(cx, cy + hh * 0.35f)
                lineTo(cx - hw, cy + hh * 0.8f - wingLift)
                close()
            }
        }
    }

    drawPath(
        path = hull,
        brush = Brush.verticalGradient(
            listOf(tier.color, tier.color.copy(alpha = 0.55f)),
            startY = cy - hh,
            endY = cy + hh
        )
    )
    drawPath(path = hull, color = tier.highlight.copy(alpha = 0.65f), style = Stroke(width = 1.3f))
    drawCircle(color = Color.White, radius = unit * 0.075f, center = Offset(cx, cy))
}

private fun DrawScope.drawInterceptorShip(
    cx: Float,
    cy: Float,
    unit: Float,
    elapsedSeconds: Float
) {
    val hw = VoidInvadersEngine.PLAYER_HALF_W * unit
    val hh = unit * 0.40f

    // Ion thruster plumes
    val flame = unit * (0.28f + 0.12f * sin(elapsedSeconds * 30f))
    for (sign in listOf(-1f, 1f)) {
        val tx = cx + sign * hw * 0.38f
        drawLine(
            brush = Brush.verticalGradient(
                listOf(XColors.AccentBright, XColors.Accent.copy(alpha = 0.2f), Color.Transparent),
                startY = cy + hh * 0.55f,
                endY = cy + hh * 0.55f + flame
            ),
            start = Offset(tx, cy + hh * 0.55f),
            end = Offset(tx, cy + hh * 0.55f + flame),
            strokeWidth = unit * 0.14f,
            cap = StrokeCap.Round
        )
    }

    // Soft ship glow
    drawCircle(
        brush = Brush.radialGradient(
            listOf(XColors.Accent.copy(alpha = 0.35f), Color.Transparent),
            center = Offset(cx, cy),
            radius = hw * 1.6f
        ),
        radius = hw * 1.6f,
        center = Offset(cx, cy)
    )

    // Sleek triangular interceptor hull
    val ship = Path().apply {
        moveTo(cx, cy - hh * 1.15f)
        lineTo(cx + hw, cy + hh * 0.85f)
        lineTo(cx + hw * 0.35f, cy + hh * 0.50f)
        lineTo(cx - hw * 0.35f, cy + hh * 0.50f)
        lineTo(cx - hw, cy + hh * 0.85f)
        close()
    }
    drawPath(
        path = ship,
        brush = Brush.verticalGradient(
            listOf(XColors.AccentBright, XColors.Accent),
            startY = cy - hh,
            endY = cy + hh
        )
    )
    drawPath(path = ship, color = Color.White.copy(alpha = 0.7f), style = Stroke(width = 1.5f))
    // Glowing cyan cockpit canopy
    drawCircle(color = XColors.NeonCyan, radius = unit * 0.11f, center = Offset(cx, cy - hh * 0.08f))
}

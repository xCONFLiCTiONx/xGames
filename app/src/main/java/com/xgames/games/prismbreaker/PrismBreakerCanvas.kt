package com.xgames.games.prismbreaker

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
 * 60/120fps Compose Canvas renderer for PRISM BREAKER.
 * Renders faceted crystal bricks with fracture lines, plasma comet balls,
 * energy-core paddle, falling power-up capsules, and shatter particle FX.
 */
@Composable
fun PrismBreakerBoardCanvas(
    engine: PrismBreakerEngine,
    fx: VisualFxEngine,
    frameTick: Long,
    elapsedSeconds: Float,
    modifier: Modifier = Modifier
) {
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
    val capsulePaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
    }

    Canvas(modifier = modifier) {
        @Suppress("UNUSED_VARIABLE")
        val tick = frameTick

        val unit = minOf(
            size.width / PrismBreakerEngine.WORLD_W,
            size.height / PrismBreakerEngine.WORLD_H
        )
        val boardW = unit * PrismBreakerEngine.WORLD_W
        val boardH = unit * PrismBreakerEngine.WORLD_H

        val shakePx = fx.shakeMagnitude * unit * 0.25f
        val shakeX = if (shakePx > 0.2f) (Random.nextFloat() * 2f - 1f) * shakePx else 0f
        val shakeY = if (shakePx > 0.2f) (Random.nextFloat() * 2f - 1f) * shakePx else 0f

        val ox = (size.width - boardW) * 0.5f + shakeX
        val oy = (size.height - boardH) * 0.5f + shakeY
        val corner = CornerRadius(unit * 0.42f, unit * 0.42f)

        val isFireball = engine.fireballTimer > 0f
        val ballAccent = if (isFireball) XColors.Accent else XColors.NeonCyan

        // 1. Deep Obsidian Chamber Background
        drawRoundRect(
            color = XColors.BackgroundDeep,
            topLeft = Offset(ox, oy),
            size = Size(boardW, boardH),
            cornerRadius = corner
        )

        // Ambient light tracking primary ball
        val leadBall = engine.balls.firstOrNull()
        if (leadBall != null) {
            val bx = ox + leadBall.x * unit
            val by = oy + leadBall.y * unit
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(ballAccent.copy(alpha = 0.13f), Color.Transparent),
                    center = Offset(bx, by),
                    radius = unit * 4.5f
                ),
                radius = unit * 4.5f,
                center = Offset(bx, by)
            )
        }

        // Subtle horizon grid dots
        val dotStep = unit * 1.0f
        var gy = oy + dotStep
        while (gy < oy + boardH - unit * 0.5f) {
            var gx = ox + dotStep
            while (gx < ox + boardW - unit * 0.5f) {
                drawCircle(
                    color = XColors.Border.copy(alpha = 0.32f),
                    radius = (unit * 0.032f).coerceAtLeast(1.1f),
                    center = Offset(gx, gy)
                )
                gx += dotStep
            }
            gy += dotStep
        }

        // Subtle danger drain line below paddle
        val drainY = oy + (PrismBreakerEngine.PADDLE_Y + 0.85f) * unit
        drawLine(
            brush = Brush.horizontalGradient(
                listOf(Color.Transparent, XColors.Danger.copy(alpha = 0.35f), Color.Transparent),
                startX = ox,
                endX = ox + boardW
            ),
            start = Offset(ox + unit * 0.4f, drainY),
            end = Offset(ox + boardW - unit * 0.4f, drainY),
            strokeWidth = 1.5f
        )

        // 2. Faceted Crystal Bricks
        for (brick in engine.bricks) {
            drawCrystalBrick(
                ox = ox,
                oy = oy,
                unit = unit,
                brick = brick
            )
        }

        // 3. Falling Power-Up Capsules
        for (cap in engine.capsules) {
            val cx = ox + cap.x * unit
            val cy = oy + cap.y * unit
            val capW = unit * 1.38f
            val capH = unit * 0.48f
            val capCr = CornerRadius(capH * 0.5f, capH * 0.5f)

            drawRoundRect(
                color = cap.type.color.copy(alpha = 0.25f),
                topLeft = Offset(cx - capW * 0.56f, cy - capH * 0.65f),
                size = Size(capW * 1.12f, capH * 1.3f),
                cornerRadius = CornerRadius(capH * 0.65f, capH * 0.65f)
            )
            drawRoundRect(
                color = XColors.SurfaceRaised,
                topLeft = Offset(cx - capW * 0.5f, cy - capH * 0.5f),
                size = Size(capW, capH),
                cornerRadius = capCr
            )
            drawRoundRect(
                color = cap.type.color,
                topLeft = Offset(cx - capW * 0.5f, cy - capH * 0.5f),
                size = Size(capW, capH),
                cornerRadius = capCr,
                style = Stroke(width = (unit * 0.055f).coerceAtLeast(1.6f))
            )
            capsulePaint.textSize = unit * 0.24f
            capsulePaint.color = cap.type.color.toArgb()
            drawContext.canvas.nativeCanvas.drawText(
                cap.type.label,
                cx,
                cy + unit * 0.085f,
                capsulePaint
            )
        }

        // 4. Energy-Core Paddle
        drawEnergyPaddle(
            ox = ox,
            oy = oy,
            unit = unit,
            paddleX = engine.paddleX,
            paddleW = engine.paddleWidth,
            paddleFlash = engine.paddleFlash,
            accent = when {
                isFireball -> XColors.Accent
                engine.wideTimer > 0f -> XColors.NeonEmerald
                else -> XColors.NeonCyan
            },
            elapsedSeconds = elapsedSeconds
        )

        // 5. Aim guide when ball is docked
        if (engine.hasDockedBall()) {
            val px = ox + engine.paddleX * unit
            val py = oy + (PrismBreakerEngine.PADDLE_Y - 0.55f) * unit
            val sway = sin(elapsedSeconds * 3.2f) * unit * 0.65f
            drawLine(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, ballAccent.copy(alpha = 0.55f)),
                    startY = py - unit * 2.2f,
                    endY = py
                ),
                start = Offset(px + sway, py - unit * 2.2f),
                end = Offset(px, py),
                strokeWidth = (unit * 0.05f).coerceAtLeast(1.6f),
                cap = StrokeCap.Round
            )
        }

        // 6. Plasma Balls & Tapered Comet Trails
        for (ball in engine.balls) {
            val trailPts = ball.trail
            if (trailPts.size >= 2) {
                for (i in 0 until trailPts.size - 1) {
                    val frac = 1f - (i.toFloat() / trailPts.size)
                    val p1 = Offset(ox + trailPts[i].x * unit, oy + trailPts[i].y * unit)
                    val p2 = Offset(ox + trailPts[i + 1].x * unit, oy + trailPts[i + 1].y * unit)
                    drawLine(
                        color = ballAccent.copy(alpha = frac * 0.45f),
                        start = p1,
                        end = p2,
                        strokeWidth = ball.radius * unit * 1.7f * frac,
                        cap = StrokeCap.Round
                    )
                }
            }

            val bx = ox + ball.x * unit
            val by = oy + ball.y * unit
            val r = ball.radius * unit

            // Outer plasma bloom
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(ballAccent.copy(alpha = 0.60f), Color.Transparent),
                    center = Offset(bx, by),
                    radius = r * 2.8f
                ),
                radius = r * 2.8f,
                center = Offset(bx, by)
            )
            // Outer sphere + white-hot core
            drawCircle(color = ballAccent, radius = r, center = Offset(bx, by))
            drawCircle(color = Color.White, radius = r * 0.56f, center = Offset(bx, by))
        }

        // 7. Shockwave Rings
        for (ring in fx.shockwaves) {
            val alpha = (ring.life / ring.maxLife).coerceIn(0f, 1f)
            drawCircle(
                color = ring.color.copy(alpha = alpha * 0.72f),
                radius = ring.radius * unit,
                center = Offset(ox + ring.x * unit, oy + ring.y * unit),
                style = Stroke(width = (unit * 0.12f * alpha).coerceAtLeast(1.5f))
            )
        }

        // 8. Glass Shatter Particles
        for (p in fx.particles) {
            val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
            val px = ox + p.x * unit
            val py = oy + p.y * unit
            val rad = (p.size * unit * (0.4f + 0.6f * alpha)).coerceAtLeast(1.5f)
            if (p.isSpark) {
                drawCircle(color = p.color.copy(alpha = alpha * 0.92f), radius = rad, center = Offset(px, py))
                drawCircle(color = Color.White.copy(alpha = alpha * 0.6f), radius = rad * 0.42f, center = Offset(px, py))
            } else {
                drawRoundRect(
                    color = p.color.copy(alpha = alpha * 0.85f),
                    topLeft = Offset(px - rad, py - rad),
                    size = Size(rad * 2f, rad * 2f),
                    cornerRadius = CornerRadius(rad * 0.35f, rad * 0.35f)
                )
            }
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

        // 10. Floating Stylized Callouts
        for (callout in fx.callouts) {
            val alpha = (callout.life / callout.maxLife).coerceIn(0f, 1f)
            val cx = ox + callout.x * unit
            val cy = oy + callout.y * unit

            calloutPaint.textSize = unit * 0.76f
            calloutPaint.color = callout.color.copy(alpha = alpha).toArgb()
            calloutPaint.setShadowLayer(
                unit * 0.38f,
                0f,
                0f,
                callout.color.copy(alpha = alpha * 0.85f).toArgb()
            )
            drawContext.canvas.nativeCanvas.drawText(callout.text, cx, cy, calloutPaint)

            if (callout.subtext != null) {
                subCalloutPaint.textSize = unit * 0.38f
                subCalloutPaint.color = XColors.TextPrimary.copy(alpha = alpha).toArgb()
                drawContext.canvas.nativeCanvas.drawText(
                    callout.subtext,
                    cx,
                    cy + unit * 0.46f,
                    subCalloutPaint
                )
            }
        }

        // 11. Chamber Frame
        val borderCol = when {
            isFireball -> XColors.Accent.copy(alpha = 0.80f)
            engine.combo >= 5 -> XColors.NeonCyan.copy(alpha = 0.75f)
            else -> XColors.Border
        }
        drawRoundRect(
            color = borderCol,
            topLeft = Offset(ox, oy),
            size = Size(boardW, boardH),
            cornerRadius = corner,
            style = Stroke(width = 2.5f)
        )
    }
}

private fun DrawScope.drawCrystalBrick(
    ox: Float,
    oy: Float,
    unit: Float,
    brick: Brick
) {
    val bx = ox + brick.x * unit
    val by = oy + brick.y * unit
    val bw = brick.width * unit
    val bh = brick.height * unit
    val cr = CornerRadius(unit * 0.13f, unit * 0.13f)

    // Subtle neon outer bloom
    drawRoundRect(
        color = brick.color.copy(alpha = 0.18f),
        topLeft = Offset(bx - unit * 0.03f, by - unit * 0.03f),
        size = Size(bw + unit * 0.06f, bh + unit * 0.06f),
        cornerRadius = CornerRadius(unit * 0.17f, unit * 0.17f)
    )

    // Faceted glass gradient body
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(brick.color, brick.color.copy(alpha = 0.55f)),
            start = Offset(bx, by),
            end = Offset(bx + bw, by + bh)
        ),
        topLeft = Offset(bx, by),
        size = Size(bw, bh),
        cornerRadius = cr
    )

    // Specular glass highlight bar along top
    drawRoundRect(
        color = brick.highlightColor.copy(alpha = 0.52f),
        topLeft = Offset(bx + bw * 0.08f, by + bh * 0.10f),
        size = Size(bw * 0.84f, bh * 0.28f),
        cornerRadius = CornerRadius(unit * 0.07f, unit * 0.07f)
    )

    // Armored inner metallic core indicator for 2/3-HP bricks
    if (brick.maxHp >= 2) {
        drawRoundRect(
            color = Color.White.copy(alpha = if (brick.hp >= 2) 0.55f else 0.25f),
            topLeft = Offset(bx + bw * 0.06f, by + bh * 0.08f),
            size = Size(bw * 0.88f, bh * 0.84f),
            cornerRadius = CornerRadius(unit * 0.10f, unit * 0.10f),
            style = Stroke(width = (unit * 0.045f).coerceAtLeast(1.4f))
        )
    }

    // Glowing fracture crack lines if damaged
    if (brick.hp < brick.maxHp) {
        val crack = Path().apply {
            moveTo(bx + bw * 0.22f, by + bh * 0.12f)
            lineTo(bx + bw * 0.46f, by + bh * 0.54f)
            lineTo(bx + bw * 0.38f, by + bh * 0.88f)
            moveTo(bx + bw * 0.46f, by + bh * 0.54f)
            lineTo(bx + bw * 0.74f, by + bh * 0.36f)
        }
        drawPath(
            path = crack,
            color = Color.White.copy(alpha = 0.85f),
            style = Stroke(width = (unit * 0.04f).coerceAtLeast(1.3f), cap = StrokeCap.Round)
        )
    }

    // White impact flash
    if (brick.hitFlash > 0.02f) {
        drawRoundRect(
            color = Color.White.copy(alpha = brick.hitFlash * 0.75f),
            topLeft = Offset(bx, by),
            size = Size(bw, bh),
            cornerRadius = cr
        )
    }

    // Crisp illuminated rim
    drawRoundRect(
        color = brick.highlightColor.copy(alpha = 0.55f),
        topLeft = Offset(bx, by),
        size = Size(bw, bh),
        cornerRadius = cr,
        style = Stroke(width = 1.2f)
    )
}

private fun DrawScope.drawEnergyPaddle(
    ox: Float,
    oy: Float,
    unit: Float,
    paddleX: Float,
    paddleW: Float,
    paddleFlash: Float,
    accent: Color,
    elapsedSeconds: Float
) {
    val pw = paddleW * unit
    val ph = PrismBreakerEngine.PADDLE_HEIGHT * unit
    val left = ox + paddleX * unit - pw * 0.5f
    val top = oy + PrismBreakerEngine.PADDLE_Y * unit - ph * 0.5f
    val cr = CornerRadius(ph * 0.5f, ph * 0.5f)

    // Soft under-glow
    val pulse = 0.8f + 0.2f * sin(elapsedSeconds * 5f)
    drawRoundRect(
        color = accent.copy(alpha = (0.24f + paddleFlash * 0.35f) * pulse),
        topLeft = Offset(left - unit * 0.08f, top - unit * 0.08f),
        size = Size(pw + unit * 0.16f, ph + unit * 0.16f),
        cornerRadius = CornerRadius(ph * 0.7f, ph * 0.7f)
    )

    // Obsidian metallic paddle chassis
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(XColors.SurfaceRaised, XColors.Background),
            startY = top,
            endY = top + ph
        ),
        topLeft = Offset(left, top),
        size = Size(pw, ph),
        cornerRadius = cr
    )

    // Glowing plasma top bumper bar
    drawRoundRect(
        brush = Brush.horizontalGradient(
            colors = listOf(accent, Color.White, accent),
            startX = left,
            endX = left + pw
        ),
        topLeft = Offset(left + pw * 0.08f, top + ph * 0.14f),
        size = Size(pw * 0.84f, ph * 0.32f),
        cornerRadius = CornerRadius(ph * 0.2f, ph * 0.2f)
    )

    // Illuminated thruster end caps
    val capR = ph * 0.24f
    drawCircle(accent, radius = capR, center = Offset(left + ph * 0.45f, top + ph * 0.5f))
    drawCircle(accent, radius = capR, center = Offset(left + pw - ph * 0.45f, top + ph * 0.5f))

    // Bounce flash overlay
    if (paddleFlash > 0.02f) {
        drawRoundRect(
            color = Color.White.copy(alpha = paddleFlash * 0.65f),
            topLeft = Offset(left, top),
            size = Size(pw, ph),
            cornerRadius = cr
        )
    }

    // Rim stroke
    drawRoundRect(
        color = accent.copy(alpha = 0.85f),
        topLeft = Offset(left, top),
        size = Size(pw, ph),
        cornerRadius = cr,
        style = Stroke(width = 1.6f)
    )
}

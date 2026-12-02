package com.xgames.games.neonserpent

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
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import com.xgames.core.engine.VisualFxEngine
import com.xgames.core.theme.XColors
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/**
 * 60/120fps bioluminescent plasma-ribbon Canvas renderer for NEON SERPENT.
 */
@Composable
fun NeonSerpentBoardCanvas(
    engine: NeonSerpentEngine,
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

    Canvas(modifier = modifier) {
        @Suppress("UNUSED_VARIABLE")
        val tick = frameTick

        val cols = engine.cols
        val rows = engine.rows
        val cellSize = minOf(size.width / cols, size.height / rows)
        val boardW = cellSize * cols
        val boardH = cellSize * rows

        val shakePx = fx.shakeMagnitude * cellSize * 0.32f
        val shakeX = if (shakePx > 0.2f) (Random.nextFloat() * 2f - 1f) * shakePx else 0f
        val shakeY = if (shakePx > 0.2f) (Random.nextFloat() * 2f - 1f) * shakePx else 0f

        val originX = (size.width - boardW) * 0.5f + shakeX
        val originY = (size.height - boardH) * 0.5f + shakeY
        val corner = CornerRadius(cellSize * 0.7f, cellSize * 0.7f)

        // Compute interpolated serpent spine points in canvas pixels
        val t = engine.stepProgress
        val count = engine.segments.size
        val spine = ArrayList<Offset>(count)
        for (i in 0 until count) {
            val curr = engine.segments[i]
            val prev = engine.previousSegments.getOrElse(i) { curr }
            val ix = prev.x + (curr.x - prev.x) * t
            val iy = prev.y + (curr.y - prev.y) * t
            spine.add(Offset(originX + (ix + 0.5f) * cellSize, originY + (iy + 0.5f) * cellSize))
        }

        val headPt = spine.firstOrNull() ?: Offset(originX + boardW * 0.5f, originY + boardH * 0.5f)
        val foodCenter = Offset(
            originX + (engine.food.x + 0.5f) * cellSize,
            originY + (engine.food.y + 0.5f) * cellSize
        )

        // 1. Deep Obsidian Arena Floor
        drawRoundRect(
            color = XColors.BackgroundDeep,
            topLeft = Offset(originX, originY),
            size = Size(boardW, boardH),
            cornerRadius = corner
        )

        // Ambient emerald light following the serpent head
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(XColors.NeonEmerald.copy(alpha = 0.12f), Color.Transparent),
                center = headPt,
                radius = cellSize * 5.2f
            ),
            radius = cellSize * 5.2f,
            center = headPt
        )

        // Ambient warm orange light around the food orb
        val orbPulse = 0.5f + 0.5f * sin(elapsedSeconds * 5.5f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(XColors.Accent.copy(alpha = 0.14f + orbPulse * 0.06f), Color.Transparent),
                center = foodCenter,
                radius = cellSize * 3.6f
            ),
            radius = cellSize * 3.6f,
            center = foodCenter
        )

        // 2. Proximity-lit micro-dot matrix
        val baseDotR = (cellSize * 0.06f).coerceAtLeast(1.1f)
        val headLightRange = cellSize * 4.5f
        val foodLightRange = cellSize * 3.2f
        for (r in 1 until rows) {
            val py = originY + r * cellSize
            for (c in 1 until cols) {
                val px = originX + c * cellSize
                val dHead = hypot(px - headPt.x, py - headPt.y)
                val dFood = hypot(px - foodCenter.x, py - foodCenter.y)
                val headBoost = (1f - (dHead / headLightRange)).coerceIn(0f, 1f)
                val foodBoost = (1f - (dFood / foodLightRange)).coerceIn(0f, 1f)

                val dotColor = when {
                    foodBoost > headBoost && foodBoost > 0.15f ->
                        lerp(XColors.Border.copy(alpha = 0.45f), XColors.Accent.copy(alpha = 0.7f), foodBoost)
                    headBoost > 0.15f ->
                        lerp(XColors.Border.copy(alpha = 0.45f), XColors.NeonEmerald.copy(alpha = 0.65f), headBoost)
                    else -> XColors.Border.copy(alpha = 0.40f)
                }
                val dotR = baseDotR * (1f + maxOf(headBoost, foodBoost) * 0.75f)
                drawCircle(color = dotColor, radius = dotR, center = Offset(px, py))
            }
        }

        // 3. Primary Magnetic Pulse Orb (Food)
        drawEnergyOrb(
            center = foodCenter,
            cellSize = cellSize,
            primaryColor = XColors.Accent,
            coreColor = XColors.AccentBright,
            elapsedSeconds = elapsedSeconds,
            countdownFraction = null
        )

        // 4. Optional Timed Golden Overdrive Bonus Orb
        engine.bonusOrb?.let { bonus ->
            val bonusCenter = Offset(
                originX + (bonus.pos.x + 0.5f) * cellSize,
                originY + (bonus.pos.y + 0.5f) * cellSize
            )
            drawEnergyOrb(
                center = bonusCenter,
                cellSize = cellSize * 1.12f,
                primaryColor = XColors.NeonGold,
                coreColor = Color.White,
                elapsedSeconds = elapsedSeconds * 1.6f,
                countdownFraction = (bonus.timeRemaining / bonus.maxTime).coerceIn(0f, 1f)
            )
        }

        // 5. Bioluminescent Tapered Serpent Ribbon
        if (spine.size >= 2) {
            // Outer soft neon bloom pass along the full spine path
            val fullPath = Path().apply {
                moveTo(spine[0].x, spine[0].y)
                for (i in 1 until spine.size) {
                    lineTo(spine[i].x, spine[i].y)
                }
            }
            drawPath(
                path = fullPath,
                color = XColors.NeonEmerald.copy(alpha = 0.18f),
                style = Stroke(
                    width = cellSize * 1.25f,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )

            // Draw tapered segments from tail to head so the head layers cleanly on top
            val digestPos = engine.digestWaveProgress
            for (i in spine.size - 1 downTo 1) {
                val p1 = spine[i]
                val p2 = spine[i - 1]
                val frac = i.toFloat() / (spine.size - 1).coerceAtLeast(1) // 0 at head, 1 at tail

                // Digest energy wave bulge
                val waveDist = kotlin.math.abs(frac - digestPos)
                val waveBoost = (1f - (waveDist / 0.16f)).coerceIn(0f, 1f)

                val widthFactor = (0.78f - frac * 0.42f) + waveBoost * 0.24f
                val segColor = lerp(XColors.NeonEmerald, XColors.NeonCyan, frac)
                val finalColor = if (waveBoost > 0.05f) {
                    lerp(segColor, Color.White, waveBoost * 0.65f)
                } else {
                    segColor
                }

                // Main luminous body segment
                drawLine(
                    color = finalColor,
                    start = p1,
                    end = p2,
                    strokeWidth = cellSize * widthFactor,
                    cap = StrokeCap.Round
                )

                // Inner specular plasma core
                drawLine(
                    color = Color.White.copy(alpha = (0.48f - frac * 0.25f) + waveBoost * 0.4f),
                    start = p1,
                    end = p2,
                    strokeWidth = cellSize * widthFactor * 0.34f,
                    cap = StrokeCap.Round
                )
            }

            // Sleek luminous serpent head
            val neck = spine[1]
            val headingAngle = atan2(headPt.y - neck.y, headPt.x - neck.x)
            drawSerpentHead(
                head = headPt,
                targetOrb = foodCenter,
                headingRad = headingAngle,
                cellSize = cellSize,
                isGameOver = engine.isGameOver
            )
        }

        // 6. Shockwave Rings
        for (ring in fx.shockwaves) {
            val alpha = (ring.life / ring.maxLife).coerceIn(0f, 1f)
            drawCircle(
                color = ring.color.copy(alpha = alpha * 0.75f),
                radius = ring.radius * cellSize,
                center = Offset(originX + ring.x * cellSize, originY + ring.y * cellSize),
                style = Stroke(width = (cellSize * 0.20f * alpha).coerceAtLeast(1.5f))
            )
        }

        // 7. Shatter & Spark Particles
        for (p in fx.particles) {
            val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
            val px = originX + p.x * cellSize
            val py = originY + p.y * cellSize
            val rad = (p.size * cellSize * (0.4f + 0.6f * alpha)).coerceAtLeast(1.5f)
            drawCircle(
                color = p.color.copy(alpha = alpha * 0.92f),
                radius = rad,
                center = Offset(px, py)
            )
            drawCircle(
                color = Color.White.copy(alpha = alpha * 0.65f),
                radius = rad * 0.42f,
                center = Offset(px, py)
            )
        }

        // 8. Impact Flash Overlay
        if (fx.flashAlpha > 0.01f) {
            drawRoundRect(
                color = fx.flashColor.copy(alpha = fx.flashAlpha.coerceIn(0f, 0.32f)),
                topLeft = Offset(originX, originY),
                size = Size(boardW, boardH),
                cornerRadius = corner
            )
        }

        // 9. Floating Arcade Callouts
        for (callout in fx.callouts) {
            val alpha = (callout.life / callout.maxLife).coerceIn(0f, 1f)
            val cx = originX + callout.x * cellSize
            val cy = originY + callout.y * cellSize

            calloutPaint.textSize = cellSize * 1.15f
            calloutPaint.color = callout.color.copy(alpha = alpha).toArgb()
            calloutPaint.setShadowLayer(
                cellSize * 0.55f,
                0f,
                0f,
                callout.color.copy(alpha = alpha * 0.85f).toArgb()
            )
            drawContext.canvas.nativeCanvas.drawText(callout.text, cx, cy, calloutPaint)

            if (callout.subtext != null) {
                subCalloutPaint.textSize = cellSize * 0.62f
                subCalloutPaint.color = XColors.TextPrimary.copy(alpha = alpha).toArgb()
                drawContext.canvas.nativeCanvas.drawText(
                    callout.subtext,
                    cx,
                    cy + cellSize * 0.72f,
                    subCalloutPaint
                )
            }
        }

        // 10. Reactive Arena Frame
        val frameColor = when {
            engine.isGameOver -> XColors.Danger.copy(alpha = 0.8f)
            engine.bonusOrb != null -> XColors.NeonGold.copy(alpha = 0.72f)
            engine.streak >= 3 -> XColors.NeonEmerald.copy(alpha = 0.75f)
            else -> XColors.Border
        }
        drawRoundRect(
            color = frameColor,
            topLeft = Offset(originX, originY),
            size = Size(boardW, boardH),
            cornerRadius = corner,
            style = Stroke(width = 2.5f)
        )
    }
}

private fun DrawScope.drawEnergyOrb(
    center: Offset,
    cellSize: Float,
    primaryColor: Color,
    coreColor: Color,
    elapsedSeconds: Float,
    countdownFraction: Float?
) {
    val pulse = 0.5f + 0.5f * sin(elapsedSeconds * 6f)
    val baseR = cellSize * (0.34f + pulse * 0.06f)

    // Soft outer bloom
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(primaryColor.copy(alpha = 0.45f), Color.Transparent),
            center = center,
            radius = cellSize * 1.05f
        ),
        radius = cellSize * 1.05f,
        center = center
    )

    // Orbiting neon energy arc
    val orbitRadius = cellSize * 0.56f
    val startDeg = (elapsedSeconds * 140f) % 360f
    drawArc(
        color = primaryColor.copy(alpha = 0.75f),
        startAngle = startDeg,
        sweepAngle = 110f,
        useCenter = false,
        topLeft = Offset(center.x - orbitRadius, center.y - orbitRadius),
        size = Size(orbitRadius * 2f, orbitRadius * 2f),
        style = Stroke(width = (cellSize * 0.08f).coerceAtLeast(1.4f), cap = StrokeCap.Round)
    )
    drawArc(
        color = coreColor.copy(alpha = 0.55f),
        startAngle = startDeg + 180f,
        sweepAngle = 80f,
        useCenter = false,
        topLeft = Offset(center.x - orbitRadius, center.y - orbitRadius),
        size = Size(orbitRadius * 2f, orbitRadius * 2f),
        style = Stroke(width = (cellSize * 0.07f).coerceAtLeast(1.2f), cap = StrokeCap.Round)
    )

    // Optional countdown halo for timed Overdrive Bonus Orb
    if (countdownFraction != null) {
        val ringR = cellSize * 0.80f
        drawArc(
            color = primaryColor,
            startAngle = -90f,
            sweepAngle = 360f * countdownFraction,
            useCenter = false,
            topLeft = Offset(center.x - ringR, center.y - ringR),
            size = Size(ringR * 2f, ringR * 2f),
            style = Stroke(width = (cellSize * 0.11f).coerceAtLeast(2f), cap = StrokeCap.Round)
        )
    }

    // Core plasma sphere
    drawCircle(color = primaryColor, radius = baseR, center = center)
    drawCircle(color = coreColor, radius = baseR * 0.52f, center = center)
}

private fun DrawScope.drawSerpentHead(
    head: Offset,
    targetOrb: Offset,
    headingRad: Float,
    cellSize: Float,
    isGameOver: Boolean
) {
    val headR = cellSize * 0.46f
    val headColor = if (isGameOver) XColors.Danger else XColors.NeonEmerald

    // Head glow
    drawCircle(
        color = headColor.copy(alpha = 0.35f),
        radius = headR * 1.45f,
        center = head
    )
    // Main sleek head
    drawCircle(color = headColor, radius = headR, center = head)
    drawCircle(
        color = Color.White.copy(alpha = 0.38f),
        radius = headR * 0.62f,
        center = Offset(
            head.x + cos(headingRad) * headR * 0.12f,
            head.y + sin(headingRad) * headR * 0.12f
        )
    )

    // Directional eyes subtly tracking the food orb
    val perp = headingRad + (PI / 2.0).toFloat()
    val eyeFwd = headR * 0.30f
    val eyeSide = headR * 0.42f
    val lookAngle = atan2(targetOrb.y - head.y, targetOrb.x - head.x)
    val pupilShift = cellSize * 0.045f

    for (sign in listOf(-1f, 1f)) {
        val ex = head.x + cos(headingRad) * eyeFwd + cos(perp) * eyeSide * sign
        val ey = head.y + sin(headingRad) * eyeFwd + sin(perp) * eyeSide * sign
        drawCircle(color = XColors.BackgroundDeep, radius = cellSize * 0.13f, center = Offset(ex, ey))
        drawCircle(
            color = if (isGameOver) XColors.Danger else Color.White,
            radius = cellSize * 0.065f,
            center = Offset(ex + cos(lookAngle) * pupilShift, ey + sin(lookAngle) * pupilShift)
        )
    }
}

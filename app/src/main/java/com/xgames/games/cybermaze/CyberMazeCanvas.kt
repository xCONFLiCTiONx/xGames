package com.xgames.games.cybermaze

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
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

/**
 * 60/120fps Compose Canvas renderer for CYBER MAZE.
 * Renders neighbor-aware laser-etched obsidian walls, dynamic runner headlight glow,
 * pulsing overdrive cores, spectral neon Hunters, and particle FX.
 */
@Composable
fun CyberMazeBoardCanvas(
    engine: CyberMazeEngine,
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

        val cols = CyberMazeEngine.COLS
        val rows = CyberMazeEngine.ROWS
        val cell = minOf(size.width / cols, size.height / rows)
        val boardW = cell * cols
        val boardH = cell * rows

        val shakePx = fx.shakeMagnitude * cell * 0.30f
        val shakeX = if (shakePx > 0.2f) (Random.nextFloat() * 2f - 1f) * shakePx else 0f
        val shakeY = if (shakePx > 0.2f) (Random.nextFloat() * 2f - 1f) * shakePx else 0f

        val ox = (size.width - boardW) * 0.5f + shakeX
        val oy = (size.height - boardH) * 0.5f + shakeY

        val inOverdrive = engine.overdriveTimer > 0f
        val wallAccent = if (inOverdrive) XColors.NeonViolet else XColors.NeonCobalt

        // 1. Deep Obsidian Floor
        drawRoundRect(
            color = XColors.BackgroundDeep,
            topLeft = Offset(ox, oy),
            size = Size(boardW, boardH),
            cornerRadius = CornerRadius(cell * 0.5f, cell * 0.5f)
        )

        // Dynamic headlight glow following the Runner
        val rx = ox + (engine.runnerX + 0.5f) * cell
        val ry = oy + (engine.runnerY + 0.5f) * cell
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    (if (inOverdrive) XColors.NeonGold else XColors.Accent).copy(alpha = 0.16f),
                    Color.Transparent
                ),
                center = Offset(rx, ry),
                radius = cell * 4.4f
            ),
            radius = cell * 4.4f,
            center = Offset(rx, ry)
        )

        // 2. Laser-Etched Obsidian Walls (neighbor-aware neon edges!)
        val wallFill = Color(0xFF151720)
        val edgeStroke = (cell * 0.10f).coerceAtLeast(1.8f)
        val bloomStroke = edgeStroke * 2.8f

        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val cellVal = engine.grid[r][c]
                val x = ox + c * cell
                val y = oy + r * cell

                if (cellVal == 1) {
                    // Subtle obsidian architectural block fill
                    drawRect(
                        color = wallFill,
                        topLeft = Offset(x, y),
                        size = Size(cell + 0.5f, cell + 0.5f)
                    )

                    // Draw neon laser edges ONLY where wall borders an open corridor
                    val openTop = !engine.isWall(c, r - 1)
                    val openBot = !engine.isWall(c, r + 1)
                    val openLeft = !engine.isWall(c - 1, r)
                    val openRight = !engine.isWall(c + 1, r)

                    if (openTop) {
                        drawLaserEdge(Offset(x, y + 1f), Offset(x + cell, y + 1f), wallAccent, bloomStroke, edgeStroke)
                    }
                    if (openBot) {
                        drawLaserEdge(Offset(x, y + cell - 1f), Offset(x + cell, y + cell - 1f), wallAccent, bloomStroke, edgeStroke)
                    }
                    if (openLeft) {
                        drawLaserEdge(Offset(x + 1f, y), Offset(x + 1f, y + cell), wallAccent, bloomStroke, edgeStroke)
                    }
                    if (openRight) {
                        drawLaserEdge(Offset(x + cell - 1f, y), Offset(x + cell - 1f, y + cell), wallAccent, bloomStroke, edgeStroke)
                    }
                } else if (cellVal == 4) {
                    // Hunter Core Laser Gate
                    drawLine(
                        color = XColors.NeonRose.copy(alpha = 0.45f),
                        start = Offset(x, y + cell * 0.5f),
                        end = Offset(x + cell, y + cell * 0.5f),
                        strokeWidth = cell * 0.28f,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = Color(0xFFFECDD3),
                        start = Offset(x, y + cell * 0.5f),
                        end = Offset(x + cell, y + cell * 0.5f),
                        strokeWidth = cell * 0.10f,
                        cap = StrokeCap.Round
                    )
                }
            }
        }

        // 3. Energy Pellets & Corner Overdrive Power Cores
        val pulse = 0.5f + 0.5f * sin(elapsedSeconds * 6.5f)
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val cellVal = engine.grid[r][c]
                if (cellVal != 2 && cellVal != 3) continue
                val cx = ox + (c + 0.5f) * cell
                val cy = oy + (r + 0.5f) * cell

                if (cellVal == 2) {
                    // Crisp luminous energy pellet
                    drawCircle(
                        color = XColors.Accent.copy(alpha = 0.25f),
                        radius = cell * 0.22f,
                        center = Offset(cx, cy)
                    )
                    drawCircle(
                        color = XColors.AccentBright,
                        radius = cell * 0.11f,
                        center = Offset(cx, cy)
                    )
                } else {
                    // Pulsing Overdrive Power Core
                    val coreR = cell * (0.28f + pulse * 0.08f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(XColors.NeonGold.copy(alpha = 0.55f), Color.Transparent),
                            center = Offset(cx, cy),
                            radius = cell * 0.85f
                        ),
                        radius = cell * 0.85f,
                        center = Offset(cx, cy)
                    )
                    drawCircle(
                        color = XColors.NeonGold.copy(alpha = 0.85f),
                        radius = cell * (0.42f + pulse * 0.06f),
                        center = Offset(cx, cy),
                        style = Stroke(width = (cell * 0.07f).coerceAtLeast(1.3f))
                    )
                    drawCircle(color = XColors.NeonGold, radius = coreR, center = Offset(cx, cy))
                    drawCircle(color = Color.White, radius = coreR * 0.50f, center = Offset(cx, cy))
                }
            }
        }

        // 4. Runner Motion Trail
        val trail = engine.runnerTrail
        if (trail.size >= 2) {
            for (i in 0 until trail.size - 1) {
                val frac = 1f - (i.toFloat() / trail.size)
                val p1 = Offset(ox + (trail[i].first + 0.5f) * cell, oy + (trail[i].second + 0.5f) * cell)
                val p2 = Offset(ox + (trail[i + 1].first + 0.5f) * cell, oy + (trail[i + 1].second + 0.5f) * cell)
                if (abs(p1.x - p2.x) < cell * 2f) {
                    drawLine(
                        color = XColors.NeonGold.copy(alpha = frac * 0.30f),
                        start = p1,
                        end = p2,
                        strokeWidth = cell * 0.55f * frac,
                        cap = StrokeCap.Round
                    )
                }
            }
        }

        // 5. Plasma-Arc Runner
        drawCyberRunner(
            center = Offset(rx, ry),
            radius = cell * 0.44f,
            dir = engine.runnerDir,
            mouthPhase = engine.mouthPhase,
            inOverdrive = inOverdrive
        )

        // 6. Spectral Neon Hunters
        val warningBlink = inOverdrive && engine.overdriveTimer <= 2.0f && ((elapsedSeconds * 9f).toInt() % 2 == 0)
        for (hunter in engine.hunters) {
            val hx = ox + (hunter.x + 0.5f) * cell
            val hy = oy + (hunter.y + 0.5f) * cell
            drawSpectralHunter(
                center = Offset(hx, hy),
                radius = cell * 0.44f,
                hunter = hunter,
                warningBlink = warningBlink,
                elapsedSeconds = elapsedSeconds
            )
        }

        // 7. Shockwave Rings
        for (ring in fx.shockwaves) {
            val alpha = (ring.life / ring.maxLife).coerceIn(0f, 1f)
            drawCircle(
                color = ring.color.copy(alpha = alpha * 0.75f),
                radius = ring.radius * cell,
                center = Offset(ox + ring.x * cell, oy + ring.y * cell),
                style = Stroke(width = (cell * 0.18f * alpha).coerceAtLeast(1.5f))
            )
        }

        // 8. Shatter & Spark Particles
        for (p in fx.particles) {
            val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
            val px = ox + p.x * cell
            val py = oy + p.y * cell
            val rad = (p.size * cell * (0.4f + 0.6f * alpha)).coerceAtLeast(1.4f)
            drawCircle(color = p.color.copy(alpha = alpha * 0.92f), radius = rad, center = Offset(px, py))
            drawCircle(color = Color.White.copy(alpha = alpha * 0.6f), radius = rad * 0.42f, center = Offset(px, py))
        }

        // 9. Flash Overlay
        if (fx.flashAlpha > 0.01f) {
            drawRoundRect(
                color = fx.flashColor.copy(alpha = fx.flashAlpha.coerceIn(0f, 0.30f)),
                topLeft = Offset(ox, oy),
                size = Size(boardW, boardH),
                cornerRadius = CornerRadius(cell * 0.5f, cell * 0.5f)
            )
        }

        // 10. Floating Stylized Callouts
        for (callout in fx.callouts) {
            val alpha = (callout.life / callout.maxLife).coerceIn(0f, 1f)
            val cx = ox + callout.x * cell
            val cy = oy + callout.y * cell

            calloutPaint.textSize = cell * 1.08f
            calloutPaint.color = callout.color.copy(alpha = alpha).toArgb()
            calloutPaint.setShadowLayer(
                cell * 0.5f,
                0f,
                0f,
                callout.color.copy(alpha = alpha * 0.85f).toArgb()
            )
            drawContext.canvas.nativeCanvas.drawText(callout.text, cx, cy, calloutPaint)

            if (callout.subtext != null) {
                subCalloutPaint.textSize = cell * 0.58f
                subCalloutPaint.color = XColors.TextPrimary.copy(alpha = alpha).toArgb()
                drawContext.canvas.nativeCanvas.drawText(
                    callout.subtext,
                    cx,
                    cy + cell * 0.66f,
                    subCalloutPaint
                )
            }
        }
    }
}

private fun DrawScope.drawLaserEdge(
    start: Offset,
    end: Offset,
    color: Color,
    bloomStroke: Float,
    coreStroke: Float
) {
    drawLine(
        color = color.copy(alpha = 0.28f),
        start = start,
        end = end,
        strokeWidth = bloomStroke,
        cap = StrokeCap.Round
    )
    drawLine(
        color = color.copy(alpha = 0.90f),
        start = start,
        end = end,
        strokeWidth = coreStroke,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawCyberRunner(
    center: Offset,
    radius: Float,
    dir: MazeDir,
    mouthPhase: Float,
    inOverdrive: Boolean
) {
    val baseAngle = when (dir) {
        MazeDir.RIGHT, MazeDir.NONE -> 0f
        MazeDir.DOWN -> 90f
        MazeDir.LEFT -> 180f
        MazeDir.UP -> 270f
    }
    val mouthHalf = 10f + (0.5f + 0.5f * sin(mouthPhase)) * 32f
    val mainColor = if (inOverdrive) Color(0xFFFEF08A) else XColors.NeonGold

    // Soft outer plasma halo
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(XColors.NeonGold.copy(alpha = 0.55f), Color.Transparent),
            center = center,
            radius = radius * 1.9f
        ),
        radius = radius * 1.9f,
        center = center
    )

    // Luminous Plasma-Arc Body
    drawArc(
        color = mainColor,
        startAngle = baseAngle + mouthHalf,
        sweepAngle = 360f - mouthHalf * 2f,
        useCenter = true,
        topLeft = Offset(center.x - radius, center.y - radius),
        size = Size(radius * 2f, radius * 2f)
    )

    // Inner specular highlight
    drawCircle(
        color = Color.White.copy(alpha = 0.45f),
        radius = radius * 0.34f,
        center = Offset(center.x - radius * 0.16f, center.y - radius * 0.18f)
    )
}

private fun DrawScope.drawSpectralHunter(
    center: Offset,
    radius: Float,
    hunter: Hunter,
    warningBlink: Boolean,
    elapsedSeconds: Float
) {
    val isEaten = hunter.mode == HunterMode.EATEN
    val isFrightened = hunter.mode == HunterMode.FRIGHTENED

    if (!isEaten) {
        val bodyColor = when {
            isFrightened && warningBlink -> Color(0xFFF4F4F5)
            isFrightened -> Color(0xFF2563EB)
            else -> hunter.personality.color
        }

        // Soft spectral aura
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(bodyColor.copy(alpha = 0.42f), Color.Transparent),
                center = center,
                radius = radius * 1.85f
            ),
            radius = radius * 1.85f,
            center = center
        )

        // Sleek hovering drone silhouette (rounded top dome + animated wavy plasma skirt)
        val top = center.y - radius
        val bot = center.y + radius * 0.92f
        val left = center.x - radius * 0.92f
        val right = center.x + radius * 0.92f
        val wave = sin(elapsedSeconds * 12f + hunter.personality.ordinal * 1.5f) * radius * 0.14f

        val silhouette = Path().apply {
            moveTo(left, center.y)
            cubicTo(left, top - radius * 0.22f, right, top - radius * 0.22f, right, center.y)
            lineTo(right, bot)
            lineTo(center.x + radius * 0.46f, bot - radius * 0.24f + wave)
            lineTo(center.x, bot - wave)
            lineTo(center.x - radius * 0.46f, bot - radius * 0.24f + wave)
            lineTo(left, bot)
            close()
        }

        drawPath(
            path = silhouette,
            brush = Brush.verticalGradient(
                colors = listOf(bodyColor, bodyColor.copy(alpha = 0.58f)),
                startY = top,
                endY = bot
            )
        )
        drawPath(
            path = silhouette,
            color = Color.White.copy(alpha = 0.45f),
            style = Stroke(width = 1.4f)
        )
    }

    // Glowing directional tracking eyes (always drawn, even in EATEN mode!)
    val eyeOffsetX = radius * 0.34f
    val eyeY = center.y - radius * 0.12f
    val eyeR = radius * 0.24f
    val lookX = hunter.dir.dx * radius * 0.11f
    val lookY = hunter.dir.dy * radius * 0.11f

    for (sign in listOf(-1f, 1f)) {
        val ex = center.x + eyeOffsetX * sign
        drawCircle(
            color = if (isFrightened && !warningBlink) Color(0xFF93C5FD) else Color.White,
            radius = eyeR,
            center = Offset(ex, eyeY)
        )
        if (!isFrightened) {
            drawCircle(
                color = XColors.BackgroundDeep,
                radius = eyeR * 0.52f,
                center = Offset(ex + lookX, eyeY + lookY)
            )
        }
    }
}

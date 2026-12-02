package com.xgames.games.prismstack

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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import com.xgames.core.engine.VisualFxEngine
import com.xgames.core.theme.XColors
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * High-FPS Compose Canvas renderer for PRISM STACK.
 * Renders the 10x20 obsidian crystal chamber, active luminous tetromino,
 * holographic ghost piece, plasma drop trails, shatter particles, shockwaves,
 * and floating callouts.
 */
@Composable
fun PrismStackBoardCanvas(
    engine: PrismStackEngine,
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
        // Read frameTick so Compose invalidates every frame
        @Suppress("UNUSED_VARIABLE")
        val tick = frameTick

        val cols = PrismStackEngine.COLS
        val rows = PrismStackEngine.VISIBLE_ROWS
        val cellSize = minOf(size.width / cols, size.height / rows)
        val boardW = cellSize * cols
        val boardH = cellSize * rows

        // Micro screen-shake offset
        val shakePx = fx.shakeMagnitude * cellSize * 0.28f
        val shakeX = if (shakePx > 0.2f) (Random.nextFloat() * 2f - 1f) * shakePx else 0f
        val shakeY = if (shakePx > 0.2f) (Random.nextFloat() * 2f - 1f) * shakePx else 0f

        val originX = (size.width - boardW) * 0.5f + shakeX
        val originY = (size.height - boardH) * 0.5f + shakeY

        val active = engine.activePiece
        val accentTint = active?.type?.color ?: XColors.Accent

        // 1. Deep Obsidian Chamber Background
        drawRoundRect(
            color = XColors.BackgroundDeep,
            topLeft = Offset(originX, originY),
            size = Size(boardW, boardH),
            cornerRadius = CornerRadius(cellSize * 0.4f, cellSize * 0.4f)
        )

        // Subtle ambient chamber glow tinted by active piece
        drawRoundRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    accentTint.copy(alpha = 0.08f),
                    Color.Transparent
                ),
                center = Offset(originX + boardW * 0.5f, originY + boardH * 0.22f),
                radius = boardW * 0.95f
            ),
            topLeft = Offset(originX, originY),
            size = Size(boardW, boardH),
            cornerRadius = CornerRadius(cellSize * 0.4f, cellSize * 0.4f)
        )

        // Danger-height top warning pulse when stack enters top 5 rows
        val highestRow = engine.highestOccupiedVisibleRow()
        if (highestRow <= 5 && !engine.isGameOver) {
            val dangerStrength = ((6 - highestRow) / 6f) * (0.14f + 0.10f * sin(elapsedSeconds * 7f))
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(XColors.Danger.copy(alpha = dangerStrength.coerceIn(0f, 0.35f)), Color.Transparent),
                    startY = originY,
                    endY = originY + cellSize * 5f
                ),
                topLeft = Offset(originX, originY),
                size = Size(boardW, cellSize * 5f)
            )
        }

        // 2. Subtle vertical alignment rails under the active piece
        if (active != null && engine.clearingRows.isEmpty()) {
            val minCol = active.absoluteCells().minOf { it.x }.coerceIn(0, cols - 1)
            val maxCol = active.absoluteCells().maxOf { it.x }.coerceIn(0, cols - 1)
            val railX = originX + minCol * cellSize
            val railW = (maxCol - minCol + 1) * cellSize
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        active.type.color.copy(alpha = 0.03f),
                        active.type.color.copy(alpha = 0.075f),
                        active.type.color.copy(alpha = 0.02f)
                    ),
                    startY = originY,
                    endY = originY + boardH
                ),
                topLeft = Offset(railX, originY),
                size = Size(railW, boardH)
            )
        }

        // 3. Micro-dot precision grid
        val dotRadius = (cellSize * 0.045f).coerceAtLeast(1.1f)
        for (r in 1 until rows) {
            val py = originY + r * cellSize
            for (c in 1 until cols) {
                val px = originX + c * cellSize
                drawCircle(
                    color = XColors.Border.copy(alpha = 0.55f),
                    radius = dotRadius,
                    center = Offset(px, py)
                )
            }
        }

        // 4. Hard-Drop Plasma Beams
        for (beam in fx.dropBeams) {
            val alpha = (beam.life / beam.maxLife).coerceIn(0f, 1f)
            val topY = originY + (beam.fromY.coerceAtLeast(0f)) * cellSize
            val botY = originY + (beam.toY + 1f).coerceAtMost(rows.toFloat()) * cellSize
            if (botY > topY) {
                for (cx in beam.cellsX) {
                    val left = originX + cx * cellSize + cellSize * 0.08f
                    val width = cellSize * 0.84f
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                beam.color.copy(alpha = 0.36f * alpha),
                                Color.White.copy(alpha = 0.42f * alpha)
                            ),
                            startY = topY,
                            endY = botY
                        ),
                        topLeft = Offset(left, topY),
                        size = Size(width, botY - topY)
                    )
                }
            }
        }

        // 5. Locked Board Crystal Cells
        val clearingSet = engine.clearingRows.toSet()
        for (r in PrismStackEngine.BUFFER_ROWS until PrismStackEngine.TOTAL_ROWS) {
            val visibleRow = r - PrismStackEngine.BUFFER_ROWS
            val isClearing = r in clearingSet
            for (c in 0 until cols) {
                val type = engine.board[r][c] ?: continue
                val x = originX + c * cellSize
                val y = originY + visibleRow * cellSize
                if (isClearing) {
                    // White-gold supernova flash on clearing rows
                    val flashProgress = (engine.clearFlashTimer / 0.14f).coerceIn(0f, 1f)
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.85f * flashProgress + 0.15f),
                        topLeft = Offset(x + 1f, y + 1f),
                        size = Size(cellSize - 2f, cellSize - 2f),
                        cornerRadius = CornerRadius(cellSize * 0.2f, cellSize * 0.2f)
                    )
                } else {
                    drawCrystalBlock(
                        x = x,
                        y = y,
                        sizePx = cellSize,
                        type = type,
                        pulseGlow = 0f
                    )
                }
            }
        }

        // 6. Holographic Ghost Piece
        if (active != null && engine.clearingRows.isEmpty()) {
            val gy = engine.ghostY()
            if (gy != null && gy > active.y) {
                val ghostPiece = active.copy(y = gy)
                for (cell in ghostPiece.absoluteCells()) {
                    val vr = cell.y - PrismStackEngine.BUFFER_ROWS
                    if (vr in 0 until rows && cell.x in 0 until cols) {
                        val x = originX + cell.x * cellSize
                        val y = originY + vr * cellSize
                        val pad = cellSize * 0.08f
                        val s = cellSize - pad * 2
                        val cr = CornerRadius(cellSize * 0.20f, cellSize * 0.20f)
                        drawRoundRect(
                            color = active.type.color.copy(alpha = 0.12f),
                            topLeft = Offset(x + pad, y + pad),
                            size = Size(s, s),
                            cornerRadius = cr
                        )
                        drawRoundRect(
                            color = active.type.color.copy(alpha = 0.58f),
                            topLeft = Offset(x + pad, y + pad),
                            size = Size(s, s),
                            cornerRadius = cr,
                            style = Stroke(width = (cellSize * 0.06f).coerceAtLeast(1.5f))
                        )
                    }
                }
            }

            // 7. Active Falling Crystal Piece (with lock-delay shimmer)
            val lockProg = engine.lockProgress()
            val pulseGlow = if (lockProg > 0f) {
                (0.25f + 0.35f * sin(lockProg * PI.toFloat() * 4f)).coerceIn(0f, 0.65f)
            } else {
                0f
            }
            for (cell in active.absoluteCells()) {
                val vr = cell.y - PrismStackEngine.BUFFER_ROWS
                if (vr in 0 until rows && cell.x in 0 until cols) {
                    drawCrystalBlock(
                        x = originX + cell.x * cellSize,
                        y = originY + vr * cellSize,
                        sizePx = cellSize,
                        type = active.type,
                        pulseGlow = pulseGlow,
                        isActive = true
                    )
                }
            }
        }

        // 8. Expanding Shockwave Rings
        for (ring in fx.shockwaves) {
            val alpha = (ring.life / ring.maxLife).coerceIn(0f, 1f)
            drawCircle(
                color = ring.color.copy(alpha = alpha * 0.7f),
                radius = ring.radius * cellSize,
                center = Offset(originX + ring.x * cellSize, originY + ring.y * cellSize),
                style = Stroke(width = (cellSize * 0.16f * alpha).coerceAtLeast(1.5f))
            )
        }

        // 9. Crystal Shatter Particles
        for (p in fx.particles) {
            val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
            val px = originX + p.x * cellSize
            val py = originY + p.y * cellSize
            val rad = (p.size * cellSize * (0.4f + 0.6f * alpha)).coerceAtLeast(1.5f)
            if (p.isSpark) {
                drawCircle(
                    color = p.color.copy(alpha = alpha * 0.92f),
                    radius = rad,
                    center = Offset(px, py)
                )
                drawCircle(
                    color = Color.White.copy(alpha = alpha * 0.65f),
                    radius = rad * 0.45f,
                    center = Offset(px, py)
                )
            } else {
                drawRoundRect(
                    color = p.color.copy(alpha = alpha * 0.85f),
                    topLeft = Offset(px - rad, py - rad),
                    size = Size(rad * 2f, rad * 2f),
                    cornerRadius = CornerRadius(rad * 0.4f, rad * 0.4f)
                )
            }
        }

        // 10. Impact Flash Overlay
        if (fx.flashAlpha > 0.01f) {
            drawRoundRect(
                color = fx.flashColor.copy(alpha = fx.flashAlpha.coerceIn(0f, 0.35f)),
                topLeft = Offset(originX, originY),
                size = Size(boardW, boardH),
                cornerRadius = CornerRadius(cellSize * 0.4f, cellSize * 0.4f)
            )
        }

        // 11. Floating Stylized Callouts (QUAD!, T-SPIN!, COMBO x3)
        for (callout in fx.callouts) {
            val alpha = (callout.life / callout.maxLife).coerceIn(0f, 1f)
            val cx = originX + callout.x * cellSize
            val cy = originY + callout.y * cellSize

            calloutPaint.textSize = cellSize * 0.92f
            calloutPaint.color = callout.color.copy(alpha = alpha).toArgb()
            calloutPaint.setShadowLayer(
                cellSize * 0.45f,
                0f,
                0f,
                callout.color.copy(alpha = alpha * 0.85f).toArgb()
            )
            drawContext.canvas.nativeCanvas.drawText(callout.text, cx, cy, calloutPaint)

            if (callout.subtext != null) {
                subCalloutPaint.textSize = cellSize * 0.48f
                subCalloutPaint.color = XColors.TextPrimary.copy(alpha = alpha).toArgb()
                drawContext.canvas.nativeCanvas.drawText(
                    callout.subtext,
                    cx,
                    cy + cellSize * 0.56f,
                    subCalloutPaint
                )
            }
        }

        // 12. Crisp Luminous Chamber Frame
        val borderColor = when {
            highestRow <= 4 && !engine.isGameOver -> XColors.Danger.copy(alpha = 0.72f)
            engine.combo >= 1 -> XColors.Accent.copy(alpha = 0.85f)
            else -> XColors.Border
        }
        drawRoundRect(
            color = borderColor,
            topLeft = Offset(originX, originY),
            size = Size(boardW, boardH),
            cornerRadius = CornerRadius(cellSize * 0.4f, cellSize * 0.4f),
            style = Stroke(width = 2.5f)
        )
    }
}

/**
 * Multi-layered luminous crystal block renderer (reimagines flat retro squares
 * into tactile beveled obsidian-glass prisms).
 */
fun DrawScope.drawCrystalBlock(
    x: Float,
    y: Float,
    sizePx: Float,
    type: TetrominoType,
    pulseGlow: Float = 0f,
    isActive: Boolean = false
) {
    val pad = sizePx * 0.055f
    val s = sizePx - pad * 2f
    val corner = CornerRadius(sizePx * 0.21f, sizePx * 0.21f)

    // Soft outer neon bloom
    drawRoundRect(
        color = type.color.copy(alpha = if (isActive) 0.24f else 0.14f),
        topLeft = Offset(x - sizePx * 0.04f, y - sizePx * 0.04f),
        size = Size(sizePx * 1.08f, sizePx * 1.08f),
        cornerRadius = CornerRadius(sizePx * 0.28f, sizePx * 0.28f)
    )

    // Main faceted crystal gradient body
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(
                type.color,
                type.coreColor
            ),
            start = Offset(x, y),
            end = Offset(x + sizePx, y + sizePx)
        ),
        topLeft = Offset(x + pad, y + pad),
        size = Size(s, s),
        cornerRadius = corner
    )

    // Inner deep prism facet
    val innerPad = sizePx * 0.21f
    val innerSize = sizePx - innerPad * 2f
    if (innerSize > 2f) {
        drawRoundRect(
            color = Color.Black.copy(alpha = 0.22f),
            topLeft = Offset(x + innerPad, y + innerPad),
            size = Size(innerSize, innerSize),
            cornerRadius = CornerRadius(sizePx * 0.11f, sizePx * 0.11f)
        )
    }

    // Top-left glass specular gleam
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                type.highlightColor.copy(alpha = 0.72f),
                Color.Transparent
            ),
            startY = y + pad,
            endY = y + pad + s * 0.42f
        ),
        topLeft = Offset(x + pad + s * 0.10f, y + pad + s * 0.07f),
        size = Size(s * 0.80f, s * 0.30f),
        cornerRadius = CornerRadius(sizePx * 0.10f, sizePx * 0.10f)
    )

    // Lock-delay charge shimmer
    if (pulseGlow > 0.01f) {
        drawRoundRect(
            color = Color.White.copy(alpha = pulseGlow),
            topLeft = Offset(x + pad, y + pad),
            size = Size(s, s),
            cornerRadius = corner
        )
    }

    // Crisp luminous rim
    drawRoundRect(
        color = type.highlightColor.copy(alpha = if (isActive) 0.70f else 0.42f),
        topLeft = Offset(x + pad, y + pad),
        size = Size(s, s),
        cornerRadius = corner,
        style = Stroke(width = (sizePx * 0.045f).coerceAtLeast(1.1f))
    )
}

/**
 * Renders a centered miniature crystal tetromino for HOLD and NEXT preview pods.
 */
@Composable
fun MiniTetrominoPreview(
    type: TetrominoType?,
    dimmed: Boolean = false,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        if (type == null) return@Canvas
        val cells = type.cells(0)
        val minX = cells.minOf { it.x }
        val maxX = cells.maxOf { it.x }
        val minY = cells.minOf { it.y }
        val maxY = cells.maxOf { it.y }

        val spanX = (maxX - minX + 1).toFloat()
        val spanY = (maxY - minY + 1).toFloat()

        val cellSize = minOf(size.width / 4.2f, size.height / 2.6f)
        val totalW = spanX * cellSize
        val totalH = spanY * cellSize
        val ox = (size.width - totalW) * 0.5f
        val oy = (size.height - totalH) * 0.5f

        for (c in cells) {
            val px = ox + (c.x - minX) * cellSize
            val py = oy + (c.y - minY) * cellSize
            drawCrystalBlock(
                x = px,
                y = py,
                sizePx = cellSize,
                type = type,
                isActive = !dimmed
            )
            if (dimmed) {
                drawRoundRect(
                    color = XColors.Background.copy(alpha = 0.55f),
                    topLeft = Offset(px, py),
                    size = Size(cellSize, cellSize),
                    cornerRadius = CornerRadius(cellSize * 0.2f, cellSize * 0.2f)
                )
            }
        }
    }
}

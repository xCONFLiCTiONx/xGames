package com.xgames.games.hexsweeper

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.ui.input.pointer.pointerInput
import com.xgames.core.engine.VisualFxEngine
import com.xgames.core.theme.XColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.random.Random

/**
 * 60/120fps Compose Canvas renderer & hit-tester for HEX SWEEPER.
 */
@Composable
fun HexSweeperBoardCanvas(
    engine: HexSweeperEngine,
    fx: VisualFxEngine,
    frameTick: Long,
    elapsedSeconds: Float,
    onTapCell: (col: Int, row: Int) -> Unit,
    onLongPressCell: (col: Int, row: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val numberPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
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

    Canvas(
        modifier = modifier.pointerInput(engine.cols, engine.rows) {
            detectTapGestures(
                onTap = { pos ->
                    val cell = minOf(size.width.toFloat() / engine.cols, size.height.toFloat() / engine.rows)
                    val ox = (size.width - cell * engine.cols) * 0.5f
                    val oy = (size.height - cell * engine.rows) * 0.5f
                    val col = floor((pos.x - ox) / cell).toInt()
                    val row = floor((pos.y - oy) / cell).toInt()
                    if (col in 0 until engine.cols && row in 0 until engine.rows) {
                        onTapCell(col, row)
                    }
                },
                onLongPress = { pos ->
                    val cell = minOf(size.width.toFloat() / engine.cols, size.height.toFloat() / engine.rows)
                    val ox = (size.width - cell * engine.cols) * 0.5f
                    val oy = (size.height - cell * engine.rows) * 0.5f
                    val col = floor((pos.x - ox) / cell).toInt()
                    val row = floor((pos.y - oy) / cell).toInt()
                    if (col in 0 until engine.cols && row in 0 until engine.rows) {
                        onLongPressCell(col, row)
                    }
                }
            )
        }
    ) {
        @Suppress("UNUSED_VARIABLE")
        val tick = frameTick

        val cols = engine.cols
        val rows = engine.rows
        val cell = minOf(size.width / cols, size.height / rows)
        val boardW = cell * cols
        val boardH = cell * rows

        val shakePx = fx.shakeMagnitude * cell * 0.28f
        val shakeX = if (shakePx > 0.2f) (Random.nextFloat() * 2f - 1f) * shakePx else 0f
        val shakeY = if (shakePx > 0.2f) (Random.nextFloat() * 2f - 1f) * shakePx else 0f

        val ox = (size.width - boardW) * 0.5f + shakeX
        val oy = (size.height - boardH) * 0.5f + shakeY

        // Outer obsidian chamber tray
        drawRoundRect(
            color = XColors.BackgroundDeep,
            topLeft = Offset(ox - cell * 0.14f, oy - cell * 0.14f),
            size = Size(boardW + cell * 0.28f, boardH + cell * 0.28f),
            cornerRadius = CornerRadius(cell * 0.36f, cell * 0.36f)
        )
        drawRoundRect(
            color = when {
                engine.isSectorWon -> XColors.NeonEmerald.copy(alpha = 0.75f)
                engine.isGameOver -> XColors.Danger.copy(alpha = 0.75f)
                engine.flagMode -> XColors.Accent.copy(alpha = 0.70f)
                else -> XColors.Border
            },
            topLeft = Offset(ox - cell * 0.14f, oy - cell * 0.14f),
            size = Size(boardW + cell * 0.28f, boardH + cell * 0.28f),
            cornerRadius = CornerRadius(cell * 0.36f, cell * 0.36f),
            style = Stroke(width = 2.4f)
        )

        val pulse = 0.5f + 0.5f * sin(elapsedSeconds * 5f)

        // Draw every tactical tile
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val tile = engine.tiles[r][c]
                val x = ox + c * cell
                val y = oy + r * cell
                drawTacticalTile(
                    x = x,
                    y = y,
                    cell = cell,
                    tile = tile,
                    pulse = pulse,
                    numberPaint = numberPaint
                )
            }
        }

        // Shockwave rings
        for (ring in fx.shockwaves) {
            val alpha = (ring.life / ring.maxLife).coerceIn(0f, 1f)
            drawCircle(
                color = ring.color.copy(alpha = alpha * 0.72f),
                radius = ring.radius * cell,
                center = Offset(ox + ring.x * cell, oy + ring.y * cell),
                style = Stroke(width = (cell * 0.14f * alpha).coerceAtLeast(1.5f))
            )
        }

        // Particles
        for (p in fx.particles) {
            val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
            val px = ox + p.x * cell
            val py = oy + p.y * cell
            val rad = (p.size * cell * (0.4f + 0.6f * alpha)).coerceAtLeast(1.4f)
            drawCircle(color = p.color.copy(alpha = alpha * 0.92f), radius = rad, center = Offset(px, py))
            drawCircle(color = Color.White.copy(alpha = alpha * 0.6f), radius = rad * 0.42f, center = Offset(px, py))
        }

        // Flash overlay
        if (fx.flashAlpha > 0.01f) {
            drawRoundRect(
                color = fx.flashColor.copy(alpha = fx.flashAlpha.coerceIn(0f, 0.28f)),
                topLeft = Offset(ox, oy),
                size = Size(boardW, boardH),
                cornerRadius = CornerRadius(cell * 0.24f, cell * 0.24f)
            )
        }

        // Floating Callouts
        for (callout in fx.callouts) {
            val alpha = (callout.life / callout.maxLife).coerceIn(0f, 1f)
            val cx = ox + callout.x * cell
            val cy = oy + callout.y * cell

            calloutPaint.textSize = cell * 0.78f
            calloutPaint.color = callout.color.copy(alpha = alpha).toArgb()
            calloutPaint.setShadowLayer(cell * 0.36f, 0f, 0f, callout.color.copy(alpha = alpha * 0.85f).toArgb())
            drawContext.canvas.nativeCanvas.drawText(callout.text, cx, cy, calloutPaint)

            if (callout.subtext != null) {
                subCalloutPaint.textSize = cell * 0.42f
                subCalloutPaint.color = XColors.TextPrimary.copy(alpha = alpha).toArgb()
                drawContext.canvas.nativeCanvas.drawText(callout.subtext, cx, cy + cell * 0.48f, subCalloutPaint)
            }
        }
    }
}

private fun DrawScope.drawTacticalTile(
    x: Float,
    y: Float,
    cell: Float,
    tile: SweepTile,
    pulse: Float,
    numberPaint: Paint
) {
    val pad = cell * 0.065f
    val s = cell - pad * 2f
    val cr = CornerRadius(cell * 0.20f, cell * 0.20f)
    val left = x + pad
    val top = y + pad
    val cx = x + cell * 0.5f
    val cy = y + cell * 0.5f

    when (tile.state) {
        TileState.COVERED -> {
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF25252E), Color(0xFF1A1A22)),
                    startY = top,
                    endY = top + s
                ),
                topLeft = Offset(left, top),
                size = Size(s, s),
                cornerRadius = cr
            )
            // Specular top bevel
            drawRoundRect(
                color = Color.White.copy(alpha = 0.07f),
                topLeft = Offset(left + s * 0.12f, top + s * 0.08f),
                size = Size(s * 0.76f, s * 0.22f),
                cornerRadius = CornerRadius(cell * 0.08f, cell * 0.08f)
            )
            // Subtle center sensor dot
            drawCircle(
                color = XColors.Border.copy(alpha = 0.65f),
                radius = (cell * 0.045f).coerceAtLeast(1.2f),
                center = Offset(cx, cy)
            )
            drawRoundRect(
                color = XColors.Border,
                topLeft = Offset(left, top),
                size = Size(s, s),
                cornerRadius = cr,
                style = Stroke(width = 1.2f)
            )
        }

        TileState.FLAGGED -> {
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(XColors.AccentContainer, Color(0xFF1A1512)),
                    startY = top,
                    endY = top + s
                ),
                topLeft = Offset(left, top),
                size = Size(s, s),
                cornerRadius = cr
            )
            drawRoundRect(
                color = XColors.Accent.copy(alpha = 0.72f + pulse * 0.22f),
                topLeft = Offset(left, top),
                size = Size(s, s),
                cornerRadius = cr,
                style = Stroke(width = 1.6f)
            )
            // Holographic Flag Beacon
            val poleX = cx - s * 0.14f
            drawLine(
                color = XColors.AccentBright,
                start = Offset(poleX, cy + s * 0.26f),
                end = Offset(poleX, cy - s * 0.26f),
                strokeWidth = (cell * 0.07f).coerceAtLeast(2f),
                cap = StrokeCap.Round
            )
            val flag = Path().apply {
                moveTo(poleX, cy - s * 0.26f)
                lineTo(cx + s * 0.26f, cy - s * 0.08f)
                lineTo(poleX, cy + s * 0.08f)
                close()
            }
            drawPath(flag, color = XColors.Accent)
        }

        TileState.REVEALED -> {
            val prog = tile.revealProgress.coerceIn(0f, 1f)
            if (prog < 0.04f) {
                // Still waiting for sonar ripple delay -> render covered state
                drawRoundRect(
                    color = Color(0xFF21212A),
                    topLeft = Offset(left, top),
                    size = Size(s, s),
                    cornerRadius = cr
                )
                return
            }

            // Recessed obsidian well
            val wellBg = if (tile.detonated) Color(0xFF3A1217) else Color(0xFF0E0E13)
            drawRoundRect(
                color = wellBg,
                topLeft = Offset(left, top),
                size = Size(s, s),
                cornerRadius = cr
            )

            // Sonar reveal shimmer rim while animating open
            if (prog < 0.96f) {
                drawRoundRect(
                    color = XColors.NeonCyan.copy(alpha = (1f - prog) * 0.7f),
                    topLeft = Offset(left, top),
                    size = Size(s, s),
                    cornerRadius = cr,
                    style = Stroke(width = 1.8f)
                )
            } else {
                drawRoundRect(
                    color = Color(0xFF1D1D24),
                    topLeft = Offset(left, top),
                    size = Size(s, s),
                    cornerRadius = cr,
                    style = Stroke(width = 1f)
                )
            }

            if (tile.hasMine) {
                // Glowing Plasma Mine Core
                val mineColor = if (tile.detonated) XColors.Danger else XColors.NeonRose
                val r = s * 0.24f
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(mineColor.copy(alpha = 0.55f), Color.Transparent),
                        center = Offset(cx, cy),
                        radius = s * 0.45f
                    ),
                    radius = s * 0.45f,
                    center = Offset(cx, cy)
                )
                for (i in 0..7) {
                    val a = (i * 45.0) * PI / 180.0
                    drawLine(
                        color = mineColor,
                        start = Offset(cx, cy),
                        end = Offset(cx + (cos(a) * s * 0.34f).toFloat(), cy + (sin(a) * s * 0.34f).toFloat()),
                        strokeWidth = (cell * 0.055f).coerceAtLeast(1.6f),
                        cap = StrokeCap.Round
                    )
                }
                drawCircle(color = mineColor, radius = r, center = Offset(cx, cy))
                drawCircle(color = Color.White, radius = r * 0.45f, center = Offset(cx, cy))
            } else if (tile.adjacentMines > 0) {
                val numColor = when (tile.adjacentMines) {
                    1 -> XColors.NeonCyan
                    2 -> XColors.NeonEmerald
                    3 -> XColors.Accent
                    4 -> XColors.NeonViolet
                    5 -> XColors.NeonRose
                    6 -> XColors.NeonGold
                    else -> XColors.TextPrimary
                }
                numberPaint.textSize = cell * 0.54f
                numberPaint.color = numColor.copy(alpha = prog).toArgb()
                numberPaint.setShadowLayer(
                    cell * 0.22f,
                    0f,
                    0f,
                    numColor.copy(alpha = prog * 0.65f).toArgb()
                )
                drawContext.canvas.nativeCanvas.drawText(
                    tile.adjacentMines.toString(),
                    cx,
                    cy + cell * 0.19f,
                    numberPaint
                )
            }
        }
    }
}

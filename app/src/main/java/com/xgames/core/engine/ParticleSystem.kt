package com.xgames.core.engine

import androidx.compose.ui.graphics.Color
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Reusable 2D particle & visual-FX system in normalized board coordinates
 * (or pixel coordinates) so every xGames title can share lush sparks,
 * shockwaves, plasma trails, and floating score callouts.
 */
data class Particle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var size: Float,
    var life: Float,
    val maxLife: Float,
    val color: Color,
    val gravity: Float = 18f,
    val isSpark: Boolean = true
)

data class ShockwaveRing(
    val x: Float,
    val y: Float,
    var radius: Float,
    val maxRadius: Float,
    var life: Float,
    val maxLife: Float,
    val color: Color
)

data class DropBeam(
    val cellsX: List<Int>,
    val fromY: Float,
    val toY: Float,
    var life: Float,
    val maxLife: Float,
    val color: Color
)

data class FloatingCallout(
    val text: String,
    val subtext: String?,
    val x: Float,
    var y: Float,
    var life: Float,
    val maxLife: Float,
    val color: Color
)

class VisualFxEngine {
    val particles = mutableListOf<Particle>()
    val shockwaves = mutableListOf<ShockwaveRing>()
    val dropBeams = mutableListOf<DropBeam>()
    val callouts = mutableListOf<FloatingCallout>()

    var shakeMagnitude: Float = 0f
        private set
    var flashAlpha: Float = 0f
        private set
    var flashColor: Color = Color.White
        private set

    fun triggerShake(amount: Float) {
        shakeMagnitude = maxOf(shakeMagnitude, amount)
    }

    fun triggerFlash(color: Color, alpha: Float) {
        flashColor = color
        flashAlpha = maxOf(flashAlpha, alpha)
    }

    fun emitBurst(
        x: Float,
        y: Float,
        color: Color,
        count: Int = 14,
        speed: Float = 7.5f,
        sizeRange: ClosedFloatingPointRange<Float> = 0.08f..0.24f,
        gravity: Float = 16f
    ) {
        repeat(count) {
            val angle = Random.nextFloat() * (Math.PI * 2.0).toFloat()
            val spd = speed * (0.35f + Random.nextFloat() * 0.85f)
            val life = 0.35f + Random.nextFloat() * 0.45f
            particles.add(
                Particle(
                    x = x + (Random.nextFloat() - 0.5f) * 0.4f,
                    y = y + (Random.nextFloat() - 0.5f) * 0.4f,
                    vx = cos(angle) * spd,
                    vy = sin(angle) * spd - 2.2f,
                    size = sizeRange.start + Random.nextFloat() * (sizeRange.endInclusive - sizeRange.start),
                    life = life,
                    maxLife = life,
                    color = color,
                    gravity = gravity,
                    isSpark = Random.nextFloat() > 0.35f
                )
            )
        }
        // Cap particle count for rock-solid 120fps performance
        if (particles.size > 320) {
            particles.subList(0, particles.size - 320).clear()
        }
    }

    fun emitShockwave(x: Float, y: Float, maxRadius: Float, color: Color, duration: Float = 0.42f) {
        shockwaves.add(
            ShockwaveRing(
                x = x,
                y = y,
                radius = 0.25f,
                maxRadius = maxRadius,
                life = duration,
                maxLife = duration,
                color = color
            )
        )
    }

    fun emitDropBeam(cellsX: List<Int>, fromY: Float, toY: Float, color: Color) {
        if (toY - fromY < 0.8f) return
        dropBeams.add(
            DropBeam(
                cellsX = cellsX,
                fromY = fromY,
                toY = toY,
                life = 0.24f,
                maxLife = 0.24f,
                color = color
            )
        )
    }

    fun emitCallout(text: String, subtext: String?, x: Float, y: Float, color: Color) {
        callouts.add(
            FloatingCallout(
                text = text,
                subtext = subtext,
                x = x,
                y = y,
                life = 1.15f,
                maxLife = 1.15f,
                color = color
            )
        )
    }

    fun update(dt: Float) {
        val clampedDt = dt.coerceIn(0f, 0.05f)

        val pIter = particles.iterator()
        while (pIter.hasNext()) {
            val p = pIter.next()
            p.life -= clampedDt
            if (p.life <= 0f) {
                pIter.remove()
            } else {
                p.vy += p.gravity * clampedDt
                p.x += p.vx * clampedDt
                p.y += p.vy * clampedDt
                p.vx *= (1f - 1.5f * clampedDt).coerceAtLeast(0.85f)
            }
        }

        val sIter = shockwaves.iterator()
        while (sIter.hasNext()) {
            val s = sIter.next()
            s.life -= clampedDt
            if (s.life <= 0f) {
                sIter.remove()
            } else {
                val progress = 1f - (s.life / s.maxLife)
                s.radius = 0.3f + (s.maxRadius - 0.3f) * (1f - (1f - progress) * (1f - progress))
            }
        }

        val bIter = dropBeams.iterator()
        while (bIter.hasNext()) {
            val b = bIter.next()
            b.life -= clampedDt
            if (b.life <= 0f) bIter.remove()
        }

        val cIter = callouts.iterator()
        while (cIter.hasNext()) {
            val c = cIter.next()
            c.life -= clampedDt
            if (c.life <= 0f) {
                cIter.remove()
            } else {
                c.y -= 1.6f * clampedDt
            }
        }

        shakeMagnitude = (shakeMagnitude - clampedDt * 2.8f).coerceAtLeast(0f)
        flashAlpha = (flashAlpha - clampedDt * 2.2f).coerceAtLeast(0f)
    }

    fun clear() {
        particles.clear()
        shockwaves.clear()
        dropBeams.clear()
        callouts.clear()
        shakeMagnitude = 0f
        flashAlpha = 0f
    }
}

package com.xgames.core.engine

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Procedural zero-asset arcade synthesizer using Android AudioTrack.
 * Generates crisp, tactile glass/synth sound effects for all xGames titles.
 */
class SynthAudioEngine(private val scoreStore: GameScoreStore) {
    private val executor = Executors.newFixedThreadPool(2)
    private val sampleRate = 22050

    fun playMove() {
        playAsync {
            synthesizeTone(freqStart = 320.0, freqEnd = 380.0, durationMs = 26, volume = 0.16f, harmonic = 0.25f)
        }
    }

    fun playRotate() {
        playAsync {
            synthesizeTone(freqStart = 520.0, freqEnd = 740.0, durationMs = 45, volume = 0.22f, harmonic = 0.4f)
        }
    }

    fun playHold() {
        playAsync {
            synthesizeTone(freqStart = 420.0, freqEnd = 620.0, durationMs = 55, volume = 0.20f, harmonic = 0.35f)
        }
    }

    fun playSoftLock() {
        playAsync {
            synthesizeTone(freqStart = 180.0, freqEnd = 110.0, durationMs = 50, volume = 0.24f, harmonic = 0.15f)
        }
    }

    fun playHardDrop() {
        playAsync {
            synthesizeTone(freqStart = 150.0, freqEnd = 52.0, durationMs = 95, volume = 0.42f, harmonic = 0.25f)
        }
    }

    fun playLineClear(lines: Int, combo: Int) {
        playAsync {
            val baseSemitone = (combo.coerceAtMost(8)) * 1.5
            val multiplier = Math.pow(2.0, baseSemitone / 12.0)
            val notes = when {
                lines >= 4 -> listOf(523.25, 659.25, 783.99, 1046.50, 1318.51)
                lines == 3 -> listOf(440.0, 554.37, 659.25, 880.0)
                lines == 2 -> listOf(440.0, 554.37, 659.25)
                else -> listOf(440.0, 587.33)
            }
            synthesizeArpeggio(
                freqs = notes.map { it * multiplier },
                stepMs = if (lines >= 4) 48 else 42,
                volume = if (lines >= 4) 0.36f else 0.28f
            )
        }
    }

    fun playLevelUp() {
        playAsync {
            synthesizeArpeggio(
                freqs = listOf(523.25, 659.25, 783.99, 1046.50),
                stepMs = 62,
                volume = 0.30f
            )
        }
    }

    fun playGameOver() {
        playAsync {
            synthesizeArpeggio(
                freqs = listOf(392.0, 349.23, 311.13, 233.08),
                stepMs = 110,
                volume = 0.30f
            )
        }
    }

    private fun playAsync(block: () -> ShortArray) {
        if (!scoreStore.soundEnabled) return
        executor.execute {
            try {
                val pcm = block()
                playPcm(pcm)
            } catch (_: Throwable) {
                // Gracefully ignore audio errors on headless/emulated devices
            }
        }
    }

    private fun synthesizeTone(
        freqStart: Double,
        freqEnd: Double,
        durationMs: Int,
        volume: Float,
        harmonic: Float
    ): ShortArray {
        val count = (sampleRate * durationMs) / 1000
        val samples = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / count
            val freq = freqStart + (freqEnd - freqStart) * t
            phase += 2.0 * PI * freq / sampleRate
            val env = exp(-4.8 * t) * (1.0 - exp(-45.0 * t))
            val wave = sin(phase) + harmonic * sin(phase * 2.0) * 0.5
            val value = (wave * env * volume * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            samples[i] = value.toShort()
        }
        return samples
    }

    private fun synthesizeArpeggio(freqs: List<Double>, stepMs: Int, volume: Float): ShortArray {
        val stepSamples = (sampleRate * stepMs) / 1000
        val tailSamples = (sampleRate * 140) / 1000
        val total = stepSamples * freqs.size + tailSamples
        val mix = DoubleArray(total)

        freqs.forEachIndexed { idx, freq ->
            val start = idx * stepSamples
            val noteLen = stepSamples + tailSamples
            var phase = 0.0
            for (i in 0 until noteLen) {
                val pos = start + i
                if (pos >= total) break
                val t = i.toDouble() / noteLen
                phase += 2.0 * PI * freq / sampleRate
                val env = exp(-4.2 * t) * (1.0 - exp(-60.0 * t))
                val wave = sin(phase) * 0.72 + sin(phase * 2.0) * 0.22 + sin(phase * 3.0) * 0.06
                mix[pos] += wave * env * volume
            }
        }

        return ShortArray(total) { i ->
            (mix[i].coerceIn(-0.95, 0.95) * Short.MAX_VALUE).toInt().toShort()
        }
    }

    private fun playPcm(samples: ShortArray) {
        val byteLen = samples.size * 2
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(byteLen)

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minBuf)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()

        try {
            track.write(samples, 0, samples.size)
            track.play()
            val durationMs = (samples.size * 1000L) / sampleRate + 25L
            Thread.sleep(durationMs)
        } finally {
            try {
                track.stop()
            } catch (_: Throwable) {
            }
            track.release()
        }
    }

    fun release() {
        executor.shutdownNow()
    }
}

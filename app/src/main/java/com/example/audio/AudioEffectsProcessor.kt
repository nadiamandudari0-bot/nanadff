package com.example.audio

import com.example.data.model.CharacterEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.tanh

object AudioEffectsProcessor {

    suspend fun applyEffect(
        sourceWav: File,
        outputWav: File,
        effect: CharacterEffect,
    ): Result<File> = withContext(Dispatchers.Default) {
        runCatching {
            if (!sourceWav.exists() || sourceWav.length() <= 44L) {
                error("File rekaman sumber tidak ditemukan.")
            }

            val parsed = readPcm16Wav(sourceWav)
                ?: error("Format WAV rekaman tidak valid.")
            val samples = parsed.samples
            val sampleRate = parsed.sampleRate

            val processed: FloatArray = when (effect) {
                CharacterEffect.NATURAL -> {
                    val trimmed = trimLeadingTrailingSilence(samples, threshold = 0.015f)
                    normalize(applySoftWarmth(trimmed), targetPeak = 0.90f)
                }

                CharacterEffect.CHILD -> {
                    val trimmed = trimLeadingTrailingSilence(samples, threshold = 0.015f)
                    val pitched = resampleLinear(trimmed, speedFactor = 1.26f)
                    normalize(pitched, targetPeak = 0.90f)
                }

                CharacterEffect.CHIPMUNK -> {
                    val trimmed = trimLeadingTrailingSilence(samples, threshold = 0.015f)
                    val pitched = resampleLinear(trimmed, speedFactor = 1.50f)
                    normalize(pitched, targetPeak = 0.88f)
                }

                CharacterEffect.HERO -> {
                    val trimmed = trimLeadingTrailingSilence(samples, threshold = 0.015f)
                    val pitched = resampleLinear(trimmed, speedFactor = 0.83f)
                    val warm = applyLowShelfWarmth(pitched, alpha = 0.16f)
                    normalize(applySoftSaturation(warm, drive = 1.25f), targetPeak = 0.92f)
                }

                CharacterEffect.MONSTER -> {
                    val trimmed = trimLeadingTrailingSilence(samples, threshold = 0.015f)
                    val pitched = resampleLinear(trimmed, speedFactor = 0.65f)
                    val gritty = applySoftSaturation(pitched, drive = 2.0f)
                    val echoed = applyFeedbackEcho(
                        samples = gritty,
                        sampleRate = sampleRate,
                        delaySeconds = 0.14f,
                        feedback = 0.28f,
                        wetMix = 0.26f,
                    )
                    normalize(echoed, targetPeak = 0.92f)
                }

                CharacterEffect.RADIO -> {
                    val trimmed = trimLeadingTrailingSilence(samples, threshold = 0.015f)
                    val bandLimited = applyRadioBandpass(trimmed)
                    val ringMod = applySubtleRingMod(bandLimited, sampleRate, freqHz = 52f, mix = 0.28f)
                    normalize(applySoftSaturation(ringMod, drive = 1.65f), targetPeak = 0.88f)
                }

                CharacterEffect.ECHO -> {
                    val trimmed = trimLeadingTrailingSilence(samples, threshold = 0.015f)
                    val warm = applySoftWarmth(trimmed)
                    val cave = applyFeedbackEcho(
                        samples = warm,
                        sampleRate = sampleRate,
                        delaySeconds = 0.26f,
                        feedback = 0.44f,
                        wetMix = 0.42f,
                    )
                    normalize(cave, targetPeak = 0.90f)
                }
            }

            outputWav.parentFile?.mkdirs()
            writePcm16Wav(outputWav, processed, sampleRate)
            outputWav
        }
    }

    private class ParsedWav(
        val sampleRate: Int,
        val samples: FloatArray,
    )

    private fun readPcm16Wav(file: File): ParsedWav? {
        return try {
            FileInputStream(file).use { input ->
                val allBytes = input.readBytes()
                if (allBytes.size <= 44) return null
                val header = ByteBuffer.wrap(allBytes, 0, 44).order(ByteOrder.LITTLE_ENDIAN)
                val sampleRate = header.getInt(24).takeIf { it in 8000..96000 } ?: 24000
                val channels = header.getShort(22).toInt().coerceAtLeast(1)

                var dataOffset = 44
                for (i in 12 until minOf(allBytes.size - 8, 256)) {
                    if (allBytes[i] == 'd'.code.toByte() &&
                        allBytes[i + 1] == 'a'.code.toByte() &&
                        allBytes[i + 2] == 't'.code.toByte() &&
                        allBytes[i + 3] == 'a'.code.toByte()
                    ) {
                        dataOffset = i + 8
                        break
                    }
                }

                val dataBytes = allBytes.size - dataOffset
                val frameCount = dataBytes / (2 * channels)
                if (frameCount <= 0) return null

                val samples = FloatArray(frameCount)
                var pos = dataOffset
                for (i in 0 until frameCount) {
                    val low = allBytes[pos].toInt() and 0xFF
                    val high = allBytes[pos + 1].toInt()
                    val pcm = ((high shl 8) or low).toShort()
                    samples[i] = pcm / 32768f
                    pos += 2 * channels
                }
                ParsedWav(sampleRate = sampleRate, samples = samples)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun writePcm16Wav(file: File, samples: FloatArray, sampleRate: Int) {
        val pcmBytes = ByteArray(samples.size * 2)
        var bIdx = 0
        for (s in samples) {
            val clamped = s.coerceIn(-1f, 1f)
            val pcm = (clamped * 32767f).toInt()
            pcmBytes[bIdx++] = (pcm and 0xFF).toByte()
            pcmBytes[bIdx++] = ((pcm shr 8) and 0xFF).toByte()
        }
        FileOutputStream(file).use { out ->
            out.write(ByteArray(44))
            out.write(pcmBytes)
            out.flush()
        }
        VoiceRecorderManager.writeWavHeader(
            file = file,
            pcmDataSize = pcmBytes.size.toLong(),
            sampleRate = sampleRate,
            channels = 1,
            bitsPerSample = 16,
        )
    }

    private fun trimLeadingTrailingSilence(samples: FloatArray, threshold: Float): FloatArray {
        var start = 0
        while (start < samples.size && abs(samples[start]) < threshold) start++
        var end = samples.size - 1
        while (end > start && abs(samples[end]) < threshold) end--
        val paddedStart = max(0, start - 600)
        val paddedEnd = minOf(samples.size - 1, end + 1200)
        if (paddedEnd - paddedStart < 400) return samples
        return samples.copyOfRange(paddedStart, paddedEnd + 1)
    }

    private fun resampleLinear(samples: FloatArray, speedFactor: Float): FloatArray {
        val safeFactor = speedFactor.coerceIn(0.5f, 2.0f)
        val outLength = (samples.size / safeFactor).toInt().coerceAtLeast(1)
        val out = FloatArray(outLength)
        for (i in 0 until outLength) {
            val srcPos = i * safeFactor
            val idx0 = srcPos.toInt().coerceIn(0, samples.lastIndex)
            val idx1 = (idx0 + 1).coerceIn(0, samples.lastIndex)
            val frac = srcPos - idx0
            out[i] = samples[idx0] * (1f - frac) + samples[idx1] * frac
        }
        return out
    }

    private fun applySoftWarmth(samples: FloatArray): FloatArray {
        val out = FloatArray(samples.size)
        var prev = 0f
        for (i in samples.indices) {
            val filtered = samples[i] * 0.88f + prev * 0.12f
            prev = filtered
            out[i] = filtered
        }
        return out
    }

    private fun applyLowShelfWarmth(samples: FloatArray, alpha: Float): FloatArray {
        val out = FloatArray(samples.size)
        var lp = 0f
        for (i in samples.indices) {
            lp += alpha * (samples[i] - lp)
            out[i] = samples[i] * 0.82f + lp * 0.55f
        }
        return out
    }

    private fun applyRadioBandpass(samples: FloatArray): FloatArray {
        val out = FloatArray(samples.size)
        var prevIn = 0f
        var hp = 0f
        var lp = 0f
        for (i in samples.indices) {
            // Simple high-pass removes muddy low end
            hp = 0.86f * (hp + samples[i] - prevIn)
            prevIn = samples[i]
            // Low-pass tames harsh hiss
            lp += 0.36f * (hp - lp)
            out[i] = lp * 1.45f
        }
        return out
    }

    private fun applySubtleRingMod(
        samples: FloatArray,
        sampleRate: Int,
        freqHz: Float,
        mix: Float,
    ): FloatArray {
        val out = FloatArray(samples.size)
        val omega = (2.0 * PI * freqHz / sampleRate).toFloat()
        for (i in samples.indices) {
            val mod = sin(i * omega)
            out[i] = samples[i] * (1f - mix) + (samples[i] * mod) * mix
        }
        return out
    }

    private fun applySoftSaturation(samples: FloatArray, drive: Float): FloatArray {
        val out = FloatArray(samples.size)
        for (i in samples.indices) {
            out[i] = tanh((samples[i] * drive).toDouble()).toFloat()
        }
        return out
    }

    private fun applyFeedbackEcho(
        samples: FloatArray,
        sampleRate: Int,
        delaySeconds: Float,
        feedback: Float,
        wetMix: Float,
    ): FloatArray {
        val delaySamples = (sampleRate * delaySeconds).toInt().coerceAtLeast(1)
        val tailSamples = (delaySamples * 2.5f).toInt()
        val out = FloatArray(samples.size + tailSamples)
        for (i in out.indices) {
            val dry = if (i < samples.size) samples[i] else 0f
            val delayed = if (i >= delaySamples) out[i - delaySamples] else 0f
            out[i] = dry * (1f - wetMix * 0.35f) + delayed * feedback * wetMix.coerceAtLeast(0.3f)
        }
        return out
    }

    private fun normalize(samples: FloatArray, targetPeak: Float): FloatArray {
        var maxMag = 0f
        for (s in samples) {
            val m = abs(s)
            if (m > maxMag) maxMag = m
        }
        if (maxMag < 0.005f) return samples
        val gain = (targetPeak / maxMag).coerceAtMost(8.0f)
        return FloatArray(samples.size) { i -> (samples[i] * gain).coerceIn(-0.98f, 0.98f) }
    }
}

package com.xelilovth.nota.data.media

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.TeeAudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Computes 4 real-time frequency-weighted energy levels (bass, low-mid, high-mid, treble)
 * directly from ExoPlayer's decoded PCM audio buffers without requiring RECORD_AUDIO permission.
 */
@OptIn(UnstableApi::class)
object AudioEqualizerAnalyzer : TeeAudioProcessor.AudioBufferSink {
    @Volatile
    private var channelCount: Int = 2

    @Volatile
    private var encoding: Int = C.ENCODING_PCM_16BIT

    @Volatile
    private var targetLevels: FloatArray = floatArrayOf(0.15f, 0.15f, 0.15f, 0.15f)

    private var smoothedLevels: FloatArray = floatArrayOf(0.15f, 0.15f, 0.15f, 0.15f)
    private var runningPeak: Float = 0.08f
    private var lpSample: Float = 0f
    private var lpMidSample: Float = 0f
    private var prevSample: Float = 0f

    override fun flush(sampleRateHz: Int, channelCount: Int, encoding: Int) {
        this.channelCount = channelCount.coerceAtLeast(1)
        this.encoding = encoding
        lpSample = 0f
        lpMidSample = 0f
        prevSample = 0f
    }

    override fun handleBuffer(buffer: ByteBuffer) {
        val dup = buffer.duplicate().order(ByteOrder.LITTLE_ENDIAN)
        val remaining = dup.remaining()
        if (remaining <= 0) return

        val ch = channelCount
        var bassSum = 0.0
        var lowMidSum = 0.0
        var highMidSum = 0.0
        var trebleSum = 0.0
        var count = 0

        when (encoding) {
            C.ENCODING_PCM_16BIT -> {
                val totalSamples = remaining / 2
                val frameStep = (totalSamples / ch / 64).coerceAtLeast(1)
                val byteStep = frameStep * ch * 2
                var pos = dup.position()
                val limit = dup.limit()
                while (pos + 1 < limit) {
                    val sample = dup.getShort(pos) / 32768f
                    lpSample += 0.06f * (sample - lpSample)
                    lpMidSample += 0.24f * (sample - lpMidSample)
                    val lowMid = lpMidSample - lpSample
                    val highMid = sample - lpMidSample
                    val treble = sample - prevSample
                    prevSample = sample

                    bassSum += (lpSample * lpSample).toDouble()
                    lowMidSum += (lowMid * lowMid).toDouble()
                    highMidSum += (highMid * highMid).toDouble()
                    trebleSum += (treble * treble).toDouble()
                    count++
                    pos += byteStep
                }
            }
            C.ENCODING_PCM_FLOAT -> {
                val totalSamples = remaining / 4
                val frameStep = (totalSamples / ch / 64).coerceAtLeast(1)
                val byteStep = frameStep * ch * 4
                var pos = dup.position()
                val limit = dup.limit()
                while (pos + 3 < limit) {
                    val sample = dup.getFloat(pos).coerceIn(-1f, 1f)
                    lpSample += 0.06f * (sample - lpSample)
                    lpMidSample += 0.24f * (sample - lpMidSample)
                    val lowMid = lpMidSample - lpSample
                    val highMid = sample - lpMidSample
                    val treble = sample - prevSample
                    prevSample = sample

                    bassSum += (lpSample * lpSample).toDouble()
                    lowMidSum += (lowMid * lowMid).toDouble()
                    highMidSum += (highMid * highMid).toDouble()
                    trebleSum += (treble * treble).toDouble()
                    count++
                    pos += byteStep
                }
            }
            else -> return
        }

        if (count == 0) return

        val rawBass = sqrt(bassSum / count).toFloat() * 1.6f
        val rawLowMid = sqrt(lowMidSum / count).toFloat() * 2.1f
        val rawHighMid = sqrt(highMidSum / count).toFloat() * 2.4f
        val rawTreble = sqrt(trebleSum / count).toFloat() * 2.2f

        val frameMax = maxOf(rawBass, rawLowMid, rawHighMid, rawTreble)
        runningPeak = maxOf(0.05f, runningPeak * 0.96f, frameMax)

        targetLevels = floatArrayOf(
            (rawBass / runningPeak).coerceIn(0.12f, 1f),
            (rawLowMid / runningPeak).coerceIn(0.12f, 1f),
            (rawHighMid / runningPeak).coerceIn(0.12f, 1f),
            (rawTreble / runningPeak).coerceIn(0.12f, 1f),
        )
    }

    /** Latest bass energy (0.12..1), read-only: does not disturb the widget's smoothing. */
    fun bassLevel(): Float = targetLevels[0]

    fun nextSmoothedLevels(): FloatArray {
        val targets = targetLevels
        val next = FloatArray(4)
        for (i in 0 until 4) {
            val current = smoothedLevels[i]
            val target = targets[i]
            val factor = if (target > current) 0.55f else 0.28f
            val updated = (current + (target - current) * factor).coerceIn(0.12f, 1f)
            smoothedLevels[i] = updated
            next[i] = updated
        }
        return next
    }

    fun reset() {
        targetLevels = floatArrayOf(0.15f, 0.15f, 0.15f, 0.15f)
        smoothedLevels = floatArrayOf(0.15f, 0.15f, 0.15f, 0.15f)
        runningPeak = 0.08f
    }
}

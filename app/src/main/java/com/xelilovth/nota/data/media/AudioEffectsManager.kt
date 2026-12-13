package com.xelilovth.nota.data.media

import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.os.Build
import androidx.annotation.RequiresApi
import com.xelilovth.nota.domain.model.AppSettings

object AudioEffectsManager {
    private var attachedSessionId: Int = 0
    private var dynamicsProcessing: DynamicsProcessing? = null
    private var legacyEqualizer: Equalizer? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null

    @Synchronized
    fun apply(audioSessionId: Int, settings: AppSettings) {
        if (audioSessionId <= 0) return
        if (attachedSessionId != audioSessionId) {
            releaseInternal()
            attachedSessionId = audioSessionId
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            applyDynamicsProcessing(audioSessionId, settings)
        } else {
            applyLegacyEffects(audioSessionId, settings)
        }
    }

    @Synchronized
    fun release() {
        releaseInternal()
        attachedSessionId = 0
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun applyDynamicsProcessing(sessionId: Int, settings: AppSettings) {
        val needsFx = settings.eqEnabled || settings.normalizeVolume
        if (!needsFx) {
            runCatching { dynamicsProcessing?.enabled = false }
            return
        }
        runCatching {
            val dp = dynamicsProcessing ?: createDynamicsProcessing(sessionId).also {
                dynamicsProcessing = it
            }
            val eq = DynamicsProcessing.Eq(true, true, AppSettings.EQ_FREQUENCIES_HZ.size)
            AppSettings.EQ_FREQUENCIES_HZ.forEachIndexed { index, freqHz ->
                val gainDb = if (settings.eqEnabled) {
                    settings.eqBandsDb.getOrNull(index)?.coerceIn(-12f, 12f) ?: 0f
                } else {
                    0f
                }
                eq.getBand(index).apply {
                    isEnabled = true
                    cutoffFrequency = freqHz.toFloat()
                    gain = gainDb
                }
            }
            dp.setPreEqAllChannelsTo(eq)
            dp.setInputGainAllChannelsTo(if (settings.normalizeVolume) 3.5f else 0f)
            val limiter = DynamicsProcessing.Limiter(
                true,
                settings.normalizeVolume,
                0,
                1f,
                60f,
                10f,
                -1.0f,
                0f,
            )
            dp.setLimiterAllChannelsTo(limiter)
            dp.enabled = true
        }
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun createDynamicsProcessing(sessionId: Int): DynamicsProcessing {
        val config = DynamicsProcessing.Config.Builder(
            DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
            2,
            true,
            AppSettings.EQ_FREQUENCIES_HZ.size,
            false,
            0,
            false,
            0,
            true,
        ).build()
        return DynamicsProcessing(0, sessionId, config)
    }

    private fun applyLegacyEffects(sessionId: Int, settings: AppSettings) {
        runCatching {
            if (!settings.eqEnabled) {
                legacyEqualizer?.enabled = false
            } else {
                val eq = legacyEqualizer ?: Equalizer(0, sessionId).also { legacyEqualizer = it }
                val numBands = eq.numberOfBands.toInt()
                val range = eq.bandLevelRange
                val minLevel = range[0].toInt()
                val maxLevel = range[1].toInt()
                for (b in 0 until numBands) {
                    val mappedIdx = (b * AppSettings.EQ_FREQUENCIES_HZ.size) / numBands.coerceAtLeast(1)
                    val db = settings.eqBandsDb.getOrNull(mappedIdx) ?: 0f
                    val targetMb = (db * 100f).toInt().coerceIn(minLevel, maxLevel).toShort()
                    eq.setBandLevel(b.toShort(), targetMb)
                }
                eq.enabled = true
            }
        }
        runCatching {
            if (!settings.normalizeVolume) {
                loudnessEnhancer?.enabled = false
            } else {
                val le = loudnessEnhancer ?: LoudnessEnhancer(sessionId).also { loudnessEnhancer = it }
                le.setTargetGain(350)
                le.enabled = true
            }
        }
    }

    private fun releaseInternal() {
        runCatching { dynamicsProcessing?.release() }
        dynamicsProcessing = null
        runCatching { legacyEqualizer?.release() }
        legacyEqualizer = null
        runCatching { loudnessEnhancer?.release() }
        loudnessEnhancer = null
    }
}

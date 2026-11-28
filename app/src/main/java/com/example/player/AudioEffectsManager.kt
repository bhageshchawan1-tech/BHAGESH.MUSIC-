package com.example.player

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.util.Log

data class EqualizerPreset(
    val name: String,
    val bandsMillibels: List<Int>,
    val bassBoost: Int
)

object AudioEffectsBridge {
    val presets = listOf(
        EqualizerPreset("Studio Signature", listOf(250, 100, 0, 150, 300), 350),
        EqualizerPreset("Deep Bass", listOf(550, 350, 0, 100, 150), 800),
        EqualizerPreset("Vocal Clarity", listOf(-100, 150, 400, 350, 150), 150),
        EqualizerPreset("Acoustic & Raga", listOf(150, 250, 200, 300, 250), 250),
        EqualizerPreset("Party Club", listOf(450, 250, 100, 300, 450), 700),
        EqualizerPreset("Flat", listOf(0, 0, 0, 0, 0), 0)
    )

    @Volatile
    var eqEnabled: Boolean = true
        private set

    @Volatile
    var bandLevels: List<Int> = listOf(250, 100, 0, 150, 300)
        private set

    @Volatile
    var bassStrength: Int = 350
        private set

    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var attachedSessionId: Int = 0

    @Synchronized
    fun attachToAudioSession(audioSessionId: Int) {
        if (audioSessionId == 0 || audioSessionId == attachedSessionId) return
        release()
        attachedSessionId = audioSessionId
        runCatching {
            equalizer = Equalizer(0, audioSessionId).apply {
                enabled = eqEnabled
            }
            bassBoost = BassBoost(0, audioSessionId).apply {
                enabled = eqEnabled
            }
            applyParameters()
        }.onFailure {
            Log.w("AudioEffects", "AudioFX unavailable on this audio sink: ${it.message}")
        }
    }

    @Synchronized
    fun updateSettings(enabled: Boolean, bands: List<Int>, bass: Int) {
        eqEnabled = enabled
        bandLevels = bands
        bassStrength = bass.coerceIn(0, 1000)
        applyParameters()
    }

    @Synchronized
    private fun applyParameters() {
        runCatching {
            equalizer?.let { eq ->
                eq.enabled = eqEnabled
                val range = eq.bandLevelRange
                val minLevel = range[0].toInt()
                val maxLevel = range[1].toInt()
                val numBands = eq.numberOfBands.toInt().coerceAtMost(5)
                for (i in 0 until numBands) {
                    val target = bandLevels.getOrElse(i) { 0 }.coerceIn(minLevel, maxLevel).toShort()
                    eq.setBandLevel(i.toShort(), target)
                }
            }
            bassBoost?.let { bb ->
                bb.enabled = eqEnabled && bassStrength > 0
                if (bb.strengthSupported) {
                    bb.setStrength(bassStrength.toShort())
                }
            }
        }.onFailure {
            Log.w("AudioEffects", "Failed applying EQ/BassBoost: ${it.message}")
        }
    }

    @Synchronized
    fun release() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        equalizer = null
        bassBoost = null
        attachedSessionId = 0
    }
}

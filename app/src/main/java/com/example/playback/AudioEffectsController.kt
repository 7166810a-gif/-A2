package com.example.playback

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.PresetReverb
import android.media.audiofx.Virtualizer
import androidx.media3.exoplayer.ExoPlayer
import kotlin.math.pow
import kotlin.math.roundToInt

data class EqPreset(
    val nameHe: String,
    val bandOffsetsMb: List<Int>, // 5 normalized bands (-1500..1500 mB)
    val bassBoost: Int,
    val virtualizer: Int
)

object EqPresets {
    val all: List<EqPreset> = listOf(
        EqPreset("רגיל", listOf(0, 0, 0, 0, 0), 0, 0),
        EqPreset("בס מוגבר", listOf(750, 500, 100, 0, 150), 650, 150),
        EqPreset("ישראלי", listOf(250, 150, 350, 300, 200), 250, 250),
        EqPreset("ראפ / היפ-הופ", listOf(800, 550, -100, 250, 450), 750, 200),
        EqPreset("ווקאלי / יהודי", listOf(-250, 150, 650, 550, 250), 100, 300),
        EqPreset("רוק", listOf(550, 300, -150, 350, 600), 400, 250),
        EqPreset("פופ", listOf(-100, 300, 500, 300, -100), 200, 200),
        EqPreset("ג'אז", listOf(400, 200, -150, 300, 450), 250, 350),
        EqPreset("אקוסטי", listOf(350, 200, 250, 400, 350), 150, 300)
    )
}

/**
 * Manages real Android AudioEffect instances (Equalizer, BassBoost, Virtualizer, LoudnessEnhancer)
 * bound to ExoPlayer's audio session ID, plus ReplayGain-style volume normalization.
 */
class AudioEffectsController {

    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var presetReverb: PresetReverb? = null
    private var currentSessionId: Int = 0

    var bandFrequenciesHz: List<Int> = listOf(60, 230, 910, 3600, 14000)
        private set

    fun attachToSession(sessionId: Int) {
        if (sessionId <= 0 || sessionId == currentSessionId) return
        release()
        currentSessionId = sessionId

        runCatching {
            equalizer = Equalizer(0, sessionId).apply {
                val count = numberOfBands.toInt().coerceAtLeast(1)
                bandFrequenciesHz = (0 until count).map { idx ->
                    (getCenterFreq(idx.toShort()) / 1000).coerceAtLeast(30)
                }
            }
        }
        runCatching { bassBoost = BassBoost(0, sessionId) }
        runCatching { virtualizer = Virtualizer(0, sessionId) }
        runCatching { loudnessEnhancer = LoudnessEnhancer(sessionId) }
        runCatching { presetReverb = PresetReverb(0, sessionId) }
    }

    fun applyEqualizer(
        enabled: Boolean,
        bandsMb: List<Int>,
        bassBoostStrength: Int,
        virtualizerStrength: Int,
        reverbPreset: Int = 0
    ) {
        runCatching {
            equalizer?.let { eq ->
                eq.enabled = enabled
                val range = eq.bandLevelRange
                val minLevel = range[0].toInt()
                val maxLevel = range[1].toInt()
                val numBands = eq.numberOfBands.toInt()
                for (b in 0 until numBands) {
                    val target = bandsMb.getOrElse(b) { bandsMb.lastOrNull() ?: 0 }
                    val clamped = target.coerceIn(minLevel, maxLevel).toShort()
                    eq.setBandLevel(b.toShort(), clamped)
                }
            }
        }
        runCatching {
            bassBoost?.let { bb ->
                bb.enabled = enabled && bassBoostStrength > 0
                if (bb.strengthSupported) {
                    bb.setStrength(bassBoostStrength.coerceIn(0, 1000).toShort())
                }
            }
        }
        runCatching {
            virtualizer?.let { virt ->
                virt.enabled = enabled && virtualizerStrength > 0
                if (virt.strengthSupported) {
                    virt.setStrength(virtualizerStrength.coerceIn(0, 1000).toShort())
                }
            }
        }
        runCatching {
            presetReverb?.let { rev ->
                val targetPreset = when (reverbPreset) {
                    1 -> PresetReverb.PRESET_SMALLROOM
                    2 -> PresetReverb.PRESET_MEDIUMHALL
                    3 -> PresetReverb.PRESET_LARGEHALL
                    4 -> PresetReverb.PRESET_PLATE
                    else -> PresetReverb.PRESET_NONE
                }
                rev.preset = targetPreset
                rev.enabled = enabled && reverbPreset > 0
            }
        }
    }

    /**
     * Applies per-track volume normalization toward target -14 dBFS:
     * attenuates loud tracks via player.volume and boosts quiet tracks via LoudnessEnhancer.
     */
    fun applyVolumeNormalization(
        player: ExoPlayer,
        enabled: Boolean,
        trackLoudnessDb: Float?
    ) {
        if (!enabled || trackLoudnessDb == null) {
            player.volume = 1.0f
            runCatching {
                loudnessEnhancer?.enabled = false
                loudnessEnhancer?.setTargetGain(0)
            }
            return
        }

        val targetDb = -14.0f
        val diffDb = (targetDb - trackLoudnessDb).coerceIn(-10f, 10f)
        if (diffDb >= 0f) {
            player.volume = 1.0f
            runCatching {
                loudnessEnhancer?.enabled = true
                loudnessEnhancer?.setTargetGain((diffDb * 100f).roundToInt())
            }
        } else {
            runCatching {
                loudnessEnhancer?.enabled = false
                loudnessEnhancer?.setTargetGain(0)
            }
            val linearGain = 10f.pow(diffDb / 20f).coerceIn(0.25f, 1.0f)
            player.volume = linearGain
        }
    }

    fun release() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        runCatching { loudnessEnhancer?.release() }
        runCatching { presetReverb?.release() }
        equalizer = null
        bassBoost = null
        virtualizer = null
        loudnessEnhancer = null
        presetReverb = null
        currentSessionId = 0
    }
}

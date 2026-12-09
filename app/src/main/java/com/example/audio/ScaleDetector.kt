package com.example.audio

import com.example.data.model.ScaleEstimate
import com.example.data.model.ScaleFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Probabilistic scale, Jewish Shtieger, and Arabic/Mizrahi Maqam detector.
 *
 * Uses a 24-bin quarter-tone chromagram (12 semitones + 12 quarter-tone +50 cent bins)
 * so both standard 12-tone Western scales / Jewish Shtiegers (Ahava Rabbah, Magen Avot,
 * Adonai Malach, Mi Sheberach) and quarter-tone Maqamat (Rast, Bayati) can be represented
 * and matched via Pearson correlation across all 12 pitch-class rotations.
 */
object ScaleDetector {

    // 24 bins per octave: even index = exact semitone (0=C, 2=C#, ..., 22=B)
    // odd index = +50 cents quarter-tone (1=C+50c, 3=D-half-flat, 7=E-half-flat, 21=B-half-flat)
    private val templates: Map<ScaleFamily, DoubleArray> = mapOf(
        // Major: 1, 2, 3, 4, 5, 6, 7
        ScaleFamily.MAJOR to doubleArrayOf(
            6.50, 0.1, 1.00, 0.1, 3.60, 0.2, 1.00, 0.2, 4.80, 0.2, 4.10, 0.1,
            1.10, 0.1, 5.30, 0.2, 1.00, 0.1, 3.65, 0.1, 1.00, 0.1, 3.85, 0.2
        ),
        // Minor: 1, 2, b3, 4, 5, b6, b7/7
        ScaleFamily.MINOR to doubleArrayOf(
            6.45, 0.1, 1.10, 0.1, 3.55, 0.2, 5.35, 0.2, 1.00, 0.1, 3.60, 0.1,
            1.10, 0.1, 5.05, 0.2, 3.95, 0.1, 1.10, 0.1, 3.30, 0.1, 2.85, 0.2
        ),
        // Ahava Rabbah / Freygish: 1, b2, 3, 4, 5, b6, b7 — unique b2 + major 3rd!
        ScaleFamily.AHAVA_RABBAH to doubleArrayOf(
            6.80, 0.1, 4.95, 0.2, 1.00, 0.1, 1.10, 0.3, 5.45, 0.2, 4.10, 0.1,
            1.10, 0.1, 5.20, 0.2, 3.85, 0.1, 1.00, 0.1, 3.40, 0.1, 1.10, 0.1
        ),
        // Magen Avot: 1, 2, b3, 4, 5, b6, b7 with modal weight on 1, 4, 5, b7
        ScaleFamily.MAGEN_AVOT to doubleArrayOf(
            6.10, 0.1, 1.10, 0.1, 3.70, 0.2, 4.90, 0.2, 1.10, 0.1, 4.55, 0.1,
            1.20, 0.1, 5.05, 0.2, 2.95, 0.1, 1.40, 0.1, 4.15, 0.1, 1.30, 0.1
        ),
        // Adonai Malach: 1, 2, 3, 4, 5, 6, b7 (Mixolydian-style Jewish prayer mode)
        ScaleFamily.ADONAI_MALACH to doubleArrayOf(
            6.40, 0.1, 1.00, 0.1, 3.60, 0.1, 1.30, 0.2, 4.75, 0.2, 4.35, 0.1,
            1.10, 0.1, 5.30, 0.2, 1.20, 0.1, 3.45, 0.2, 4.85, 0.2, 1.00, 0.1
        ),
        // Mi Sheberach (Ukrainian Dorian): 1, 2, b3, #4, 5, 6, b7 — b3 + #4!
        ScaleFamily.MI_SHEBERACH to doubleArrayOf(
            6.40, 0.1, 1.00, 0.1, 3.40, 0.1, 4.85, 0.2, 1.10, 0.1, 1.20, 0.2,
            4.90, 0.2, 5.10, 0.2, 1.10, 0.1, 3.65, 0.1, 3.80, 0.1, 1.00, 0.1
        ),
        // Hijaz: 1, b2, 3, 4, 5, b6, b7 (strong emphasis on b2-3 augmented 2nd + 4th + 5th)
        ScaleFamily.HIJAZ to doubleArrayOf(
            6.50, 0.2, 5.30, 0.3, 0.90, 0.1, 1.00, 0.3, 5.10, 0.2, 4.55, 0.1,
            1.00, 0.1, 4.85, 0.2, 3.55, 0.1, 1.20, 0.1, 3.25, 0.2, 1.60, 0.1
        ),
        // Nahawand: 1, 2, b3, 4, 5, b6, 7 (strong harmonic minor character + 4th/5th)
        ScaleFamily.NAHAWAND to doubleArrayOf(
            6.45, 0.1, 1.10, 0.1, 3.85, 0.1, 5.20, 0.1, 1.00, 0.1, 3.90, 0.1,
            1.20, 0.1, 5.15, 0.2, 4.10, 0.1, 1.10, 0.1, 2.30, 0.1, 4.45, 0.2
        ),
        // Kurd: 1, b2, b3, 4, 5, b6, b7
        ScaleFamily.KURD to doubleArrayOf(
            6.35, 0.1, 4.85, 0.2, 1.10, 0.1, 4.75, 0.1, 1.10, 0.1, 4.45, 0.1,
            1.10, 0.1, 5.05, 0.2, 3.70, 0.1, 1.10, 0.1, 3.60, 0.1, 1.00, 0.1
        ),
        // Rast: 1, 2, E-half-flat (bin 7), 4, 5, 6, B-half-flat (bin 21) — quarter-tone!
        ScaleFamily.RAST to doubleArrayOf(
            6.55, 0.1, 0.90, 0.1, 4.10, 0.4, 1.30, 5.35, 1.40, 0.2, 4.30, 0.1,
            1.00, 0.1, 5.35, 0.2, 0.90, 0.1, 3.60, 0.4, 1.30, 4.65, 1.30, 0.2
        ),
        // Bayati: 1, D-half-flat (bin 3), b3, 4, 5, b6, b7 — quarter-tone!
        ScaleFamily.BAYATI to doubleArrayOf(
            6.50, 0.4, 1.40, 5.30, 1.40, 0.2, 4.70, 0.2, 1.00, 0.1, 4.60, 0.1,
            1.00, 0.1, 5.15, 0.2, 3.50, 0.1, 1.30, 0.2, 3.80, 0.3, 1.00, 0.1
        )
    )

    /**
     * Correlates a 24-bin quarter-tone energy histogram against every scale/shtieger/maqam
     * template across all 12 semitone rotations.
     */
    fun detectFromHistogram24(histogram24: FloatArray): ScaleEstimate {
        require(histogram24.size == 24) { "Expected 24-bin quarter-tone histogram" }
        val total = histogram24.sum()
        if (total <= 1e-6f) {
            return ScaleEstimate(0, ScaleFamily.MAJOR, 0f, 0f)
        }

        val normalized = DoubleArray(24) { histogram24[it].toDouble() / total }
        var quarterToneEnergy = 0.0
        for (i in 1 until 24 step 2) {
            quarterToneEnergy += normalized[i]
        }

        var bestFamily = ScaleFamily.MAJOR
        var bestRoot = 0
        var bestScore = Double.NEGATIVE_INFINITY
        var secondBestScore = Double.NEGATIVE_INFINITY

        for ((family, template) in templates) {
            for (root in 0 until 12) {
                val shift = root * 2
                val corr = pearsonCorrelationShifted(normalized, template, shift)
                if (corr > bestScore) {
                    secondBestScore = bestScore
                    bestScore = corr
                    bestFamily = family
                    bestRoot = root
                } else if (corr > secondBestScore) {
                    secondBestScore = corr
                }
            }
        }

        val margin = (bestScore - secondBestScore).coerceAtLeast(0.0)
        val confidence = ((bestScore.coerceIn(0.0, 1.0) * 0.7) + (margin * 2.0).coerceIn(0.0, 0.3)).toFloat()

        return ScaleEstimate(
            rootPitchClass = bestRoot,
            family = bestFamily,
            confidence = confidence.coerceIn(0f, 1f),
            quarterToneStrength = quarterToneEnergy.toFloat().coerceIn(0f, 1f)
        )
    }

    /**
     * Convenience helper for 12-bin chromagrams (maps onto even semitone indices).
     */
    fun detectFromHistogram12(histogram12: FloatArray): ScaleEstimate {
        require(histogram12.size == 12) { "Expected 12-bin histogram" }
        val hist24 = FloatArray(24)
        for (i in 0 until 12) {
            hist24[i * 2] = histogram12[i]
        }
        return detectFromHistogram24(hist24)
    }

    /**
     * Builds a 24-bin quarter-tone chromagram from mono PCM samples using Goertzel resonators
     * across 3 octaves (C3..B5).
     */
    fun computeChroma24FromPcm(samples: FloatArray, sampleRate: Int): FloatArray {
        val chroma = FloatArray(24)
        if (samples.size < 512 || sampleRate <= 0) return chroma

        val frameSize = minOf(4096, samples.size)
        val hop = maxOf(2048, frameSize / 2)
        var offset = 0
        var frames = 0

        // Precompute Hann window
        val window = FloatArray(frameSize) { i ->
            (0.5 * (1.0 - cos(2.0 * PI * i / (frameSize - 1)))).toFloat()
        }

        // Precompute Goertzel coefficients for 24 quarter-tones across octaves 3, 4, 5
        // C3 = MIDI 48 (130.81 Hz). Quarter-tone step = 2^(1/24)
        val freqs = DoubleArray(72) { idx ->
            val midiFloat = 48.0 + idx * 0.5
            440.0 * 2.0.pow((midiFloat - 69.0) / 12.0)
        }
        val coeffs = DoubleArray(72) { idx ->
            val k = (0.5 + (frameSize * freqs[idx]) / sampleRate).toInt()
            val omega = (2.0 * PI * k) / frameSize
            2.0 * cos(omega)
        }

        val windowed = FloatArray(frameSize)
        while (offset + frameSize <= samples.size && frames < 48) {
            for (i in 0 until frameSize) {
                windowed[i] = samples[offset + i] * window[i]
            }

            for (q in 0 until 72) {
                if (freqs[q] >= sampleRate * 0.45) continue
                val coeff = coeffs[q]
                var s0: Double
                var s1 = 0.0
                var s2 = 0.0
                for (i in 0 until frameSize) {
                    s0 = windowed[i] + coeff * s1 - s2
                    s2 = s1
                    s1 = s0
                }
                val power = sqrt((s1 * s1 + s2 * s2 - s1 * s2 * coeff).coerceAtLeast(0.0)).toFloat()
                chroma[q % 24] += power
            }

            offset += hop
            frames++
        }
        return chroma
    }

    private fun pearsonCorrelationShifted(
        observed: DoubleArray,
        template: DoubleArray,
        shift: Int
    ): Double {
        val n = 24
        var sumX = 0.0
        var sumY = 0.0
        for (i in 0 until n) {
            sumX += observed[i]
            sumY += template[(i - shift + n) % n]
        }
        val meanX = sumX / n
        val meanY = sumY / n
        var num = 0.0
        var denX = 0.0
        var denY = 0.0
        for (i in 0 until n) {
            val dx = observed[i] - meanX
            val dy = template[(i - shift + n) % n] - meanY
            num += dx * dy
            denX += dx * dx
            denY += dy * dy
        }
        val den = sqrt(denX * denY)
        return if (den <= 1e-12) 0.0 else num / den
    }
}

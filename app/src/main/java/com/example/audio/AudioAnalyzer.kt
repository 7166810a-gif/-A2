package com.example.audio

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import com.example.crash.CrashReporter
import com.example.data.model.ScaleEstimate
import com.example.data.model.ScaleFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sqrt

data class AnalyzedAudioFeatures(
    val bpm: Float,
    val energy: Float,
    val toneColorBrightness: Float,
    val vocalRatio: Float,
    val loudnessDb: Float,
    val scaleEstimate: ScaleEstimate,
    val detectedStyleTags: List<String>
)

/**
 * On-device audio analyzer that decodes PCM segments via MediaExtractor + MediaCodec
 * and extracts BPM, energy, loudness (for volume normalization), tone color brightness,
 * vocal ratio, probabilistic scale/shtieger/maqam, and style tags (including Rap & Israeli).
 */
class AudioAnalyzer(private val context: Context) {

    suspend fun analyzeTrack(
        contentUri: String,
        title: String,
        artist: String,
        durationMs: Long
    ): AnalyzedAudioFeatures = withContext(Dispatchers.Default) {
        val decoded = decodeSampledPcm(Uri.parse(contentUri), durationMs)
        if (decoded == null || decoded.samples.isEmpty()) {
            return@withContext fallbackFeatures(title, artist, durationMs)
        }

        val samples = decoded.samples
        val sampleRate = decoded.sampleRate

        val loudnessDb = computeLoudnessDb(samples)
        val energy = computeEnergy(samples, loudnessDb)
        val brightness = computeToneBrightness(samples)
        val vocalRatio = computeVocalRatio(samples, sampleRate)
        val bpm = estimateBpm(samples, sampleRate)
        val chroma24 = ScaleDetector.computeChroma24FromPcm(samples, sampleRate)
        val scale = ScaleDetector.detectFromHistogram24(chroma24)

        val tags = inferStyleTags(
            title = title,
            artist = artist,
            bpm = bpm,
            energy = energy,
            brightness = brightness,
            vocalRatio = vocalRatio,
            scale = scale
        )

        AnalyzedAudioFeatures(
            bpm = bpm,
            energy = energy,
            toneColorBrightness = brightness,
            vocalRatio = vocalRatio,
            loudnessDb = loudnessDb,
            scaleEstimate = scale,
            detectedStyleTags = tags
        )
    }

    private data class DecodedPcm(val samples: FloatArray, val sampleRate: Int)

    private fun decodeSampledPcm(uri: Uri, durationMs: Long): DecodedPcm? {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(context, uri, null)
            var audioTrackIndex = -1
            var audioFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    audioFormat = format
                    break
                }
            }
            if (audioTrackIndex < 0 || audioFormat == null) return null
            extractor.selectTrack(audioTrackIndex)

            val mime = audioFormat.getString(MediaFormat.KEY_MIME) ?: return null
            val sampleRate = audioFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            val channels = if (audioFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                audioFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            } else 1

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(audioFormat, null, null, 0)
            codec.start()

            // Sample from ~25% into the track if long enough so we capture the main groove/chorus
            if (durationMs > 40_000L) {
                extractor.seekTo(durationMs * 250L, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
            }

            val maxSamples = sampleRate * 14 // Analyze up to 14 seconds of decoded audio
            val outputSamples = ArrayList<Float>(minOf(maxSamples, sampleRate * 14))
            val bufferInfo = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var safetyCycles = 0

            while (!outputDone && outputSamples.size < maxSamples && safetyCycles < 1200) {
                safetyCycles++
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(5000)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            val sampleSize = extractor.readSampleData(inBuf, 0)
                            if (sampleSize < 0) {
                                codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputDone = true
                            } else {
                                codec.queueInputBuffer(inIdx, 0, sampleSize, extractor.sampleTime, 0)
                                extractor.advance()
                            }
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(bufferInfo, 5000)
                if (outIdx >= 0) {
                    val outBuf = codec.getOutputBuffer(outIdx)
                    if (outBuf != null && bufferInfo.size > 0) {
                        outBuf.position(bufferInfo.offset)
                        outBuf.limit(bufferInfo.offset + bufferInfo.size)
                        val shortBuf = outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                        val temp = ShortArray(shortBuf.remaining())
                        shortBuf.get(temp)

                        var i = 0
                        while (i < temp.size && outputSamples.size < maxSamples) {
                            var mono = 0f
                            val ch = channels.coerceAtLeast(1)
                            var count = 0
                            for (c in 0 until ch) {
                                if (i + c < temp.size) {
                                    mono += temp[i + c] / 32768f
                                    count++
                                }
                            }
                            if (count > 0) outputSamples.add(mono / count)
                            i += ch
                        }
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        outputDone = true
                    }
                } else if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER && inputDone) {
                    // Wait briefly then break if stalled
                    if (safetyCycles > 600) break
                }
            }

            return DecodedPcm(outputSamples.toFloatArray(), sampleRate)
        } catch (t: Throwable) {
            CrashReporter.recordNonFatal("AudioAnalyzer", t)
            return null
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun computeLoudnessDb(samples: FloatArray): Float {
        var sumSq = 0.0
        for (s in samples) {
            sumSq += s * s
        }
        val rms = sqrt(sumSq / samples.size.coerceAtLeast(1))
        val db = if (rms > 1e-6) (20.0 * log10(rms)).toFloat() else -45f
        return db.coerceIn(-45f, -1f)
    }

    private fun computeEnergy(samples: FloatArray, loudnessDb: Float): Float {
        val dbNorm = ((loudnessDb + 35f) / 28f).coerceIn(0f, 1f)
        var fluxSum = 0.0
        val step = maxOf(1, samples.size / 2000)
        var prev = 0f
        var count = 0
        var i = 0
        while (i < samples.size) {
            val v = abs(samples[i])
            fluxSum += abs(v - prev)
            prev = v
            count++
            i += step
        }
        val transientNorm = ((fluxSum / count.coerceAtLeast(1)) * 4.5).toFloat().coerceIn(0f, 1f)
        return (dbNorm * 0.65f + transientNorm * 0.35f).coerceIn(0.05f, 1f)
    }

    private fun computeToneBrightness(samples: FloatArray): Float {
        // Zero-crossing rate + high-frequency difference energy
        var zeroCrossings = 0
        var diffEnergy = 0.0
        var totalEnergy = 0.0
        for (i in 1 until samples.size) {
            val s = samples[i]
            val p = samples[i - 1]
            if ((s >= 0f && p < 0f) || (s < 0f && p >= 0f)) {
                zeroCrossings++
            }
            val diff = s - p
            diffEnergy += diff * diff
            totalEnergy += s * s
        }
        val zcr = zeroCrossings.toFloat() / samples.size.coerceAtLeast(1)
        val hfRatio = if (totalEnergy > 1e-6) (diffEnergy / totalEnergy).toFloat() else 0.2f
        return ((zcr * 3.5f + hfRatio * 0.45f) * 0.7f).coerceIn(0.05f, 0.98f)
    }

    private fun computeVocalRatio(samples: FloatArray, sampleRate: Int): Float {
        // Compare mid-band energy (simple bandpass via moving-average difference) vs total
        if (samples.size < 256 || sampleRate <= 0) return 0.5f
        val lowWindow = maxOf(4, sampleRate / 350) // ~350 Hz cutoff
        val highWindow = maxOf(2, sampleRate / 3400) // ~3400 Hz cutoff
        var total = 0.0
        var mid = 0.0
        var runLow = 0.0
        var runHigh = 0.0

        val limit = minOf(samples.size, sampleRate * 4)
        for (i in 0 until limit) {
            val s = samples[i].toDouble()
            runLow += s
            if (i >= lowWindow) runLow -= samples[i - lowWindow]
            val lowPass = runLow / minOf(i + 1, lowWindow)

            runHigh += s
            if (i >= highWindow) runHigh -= samples[i - highWindow]
            val midHighPass = runHigh / minOf(i + 1, highWindow)

            val vocalBand = midHighPass - lowPass
            total += s * s
            mid += vocalBand * vocalBand
        }
        return if (total > 1e-6) (mid / total).toFloat().coerceIn(0.05f, 0.98f) else 0.5f
    }

    private fun estimateBpm(samples: FloatArray, sampleRate: Int): Float {
        val frameSize = maxOf(256, sampleRate / 50) // 20ms frames -> 50 Hz envelope
        val numFrames = samples.size / frameSize
        if (numFrames < 80) return 110f

        val env = FloatArray(numFrames)
        for (f in 0 until numFrames) {
            var sum = 0f
            val base = f * frameSize
            for (j in 0 until frameSize) {
                sum += abs(samples[base + j])
            }
            env[f] = sum / frameSize
        }

        // Half-wave rectified onset flux
        val flux = FloatArray(numFrames)
        for (f in 1 until numFrames) {
            flux[f] = (env[f] - env[f - 1]).coerceAtLeast(0f)
        }

        // Autocorrelation across lags corresponding to 65..185 BPM
        val envRate = sampleRate.toFloat() / frameSize
        val minLag = maxOf(4, (envRate * 60f / 185f).toInt())
        val maxLag = minOf(numFrames / 2, (envRate * 60f / 65f).toInt())
        if (minLag >= maxLag) return 115f

        var bestLag = minLag
        var bestCorr = -1f
        for (lag in minLag..maxLag) {
            var sum = 0f
            for (i in 0 until (numFrames - lag)) {
                sum += flux[i] * flux[i + lag]
            }
            if (sum > bestCorr) {
                bestCorr = sum
                bestLag = lag
            }
        }
        return (60f * envRate / bestLag).coerceIn(65f, 185f)
    }

    fun inferStyleTags(
        title: String,
        artist: String,
        bpm: Float,
        energy: Float,
        brightness: Float,
        vocalRatio: Float,
        scale: ScaleEstimate
    ): List<String> {
        val tags = mutableListOf<String>()
        val combined = "$title $artist".lowercase()
        val hasHebrewChars = combined.any { it in '\u0590'..'\u05FF' }

        if (hasHebrewChars) {
            tags += "ישראלי"
        }

        val isJewishHint = listOf(
            "פריד", "שוואקי", "רזאל", "ריבו", "מרדכי", "חב\"ד", "ניגון", "שבת", "תפילה",
            "קומזיץ", "ברסלב", "ishay", "fried", "shwekey", "mbd", "nigun", "chabad", "hasidic"
        ).any { combined.contains(it) }

        if (isJewishHint || scale.family in setOf(
                ScaleFamily.AHAVA_RABBAH, ScaleFamily.MAGEN_AVOT,
                ScaleFamily.ADONAI_MALACH, ScaleFamily.MI_SHEBERACH
            )
        ) {
            tags += "חסידי / יהודי"
        }

        val isMizrahiHint = listOf(
            "אייל גולן", "עומר אדם", "עדן חסון", "איתי לוי", "שרית חדד", "פאר טסי",
            "מזרחי", "דרבוקה", "חפלה"
        ).any { combined.contains(it) }

        if (isMizrahiHint || scale.family in setOf(
                ScaleFamily.HIJAZ, ScaleFamily.RAST, ScaleFamily.BAYATI, ScaleFamily.KURD
            )
        ) {
            tags += "מזרחי / ים תיכוני"
        }

        val isRapHint = listOf(
            "ראפ", "היפ הופ", "טונה", "נצ'י", "פלד", "סאבלימינל", "רביד פלוטניק",
            "rap", "hip hop", "hip-hop", "freestyle", "mc ", "cypher", "drill", "trap"
        ).any { combined.contains(it) }

        if (isRapHint || (vocalRatio > 0.62f && bpm in 78f..105f && energy > 0.55f)) {
            tags += "ראפ"
        }

        if (vocalRatio < 0.28f) {
            tags += "אינסטרומנטלי"
        } else if (vocalRatio > 0.58f) {
            tags += "ווקאלי"
        }

        if (energy >= 0.68f && bpm >= 118f) {
            tags += "קצבי"
            if (brightness > 0.52f) tags += "אלקטרוני / דאנס"
        } else if (energy <= 0.42f && bpm <= 98f) {
            tags += "שקט / אקוסטי"
        } else if (brightness > 0.55f && energy > 0.55f) {
            tags += "רוק / פופ"
        } else {
            tags += "פופ"
        }

        return tags.distinct().take(4)
    }

    private fun fallbackFeatures(title: String, artist: String, durationMs: Long): AnalyzedAudioFeatures {
        val hash = (title + artist).hashCode()
        val bpm = 92f + ((abs(hash) % 48))
        val energy = 0.48f + ((abs(hash shr 4) % 35) / 100f)
        val scale = ScaleEstimate(0, ScaleFamily.MAJOR, 0.35f)
        val tags = inferStyleTags(title, artist, bpm, energy, 0.45f, 0.5f, scale)
        return AnalyzedAudioFeatures(
            bpm = bpm,
            energy = energy.coerceIn(0.2f, 0.9f),
            toneColorBrightness = 0.48f,
            vocalRatio = 0.52f,
            loudnessDb = -16f,
            scaleEstimate = scale,
            detectedStyleTags = tags
        )
    }
}

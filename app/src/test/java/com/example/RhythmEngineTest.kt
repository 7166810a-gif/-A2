package com.example

import com.example.audio.Id3TagWriter
import com.example.audio.LrcParser
import com.example.audio.PlaylistSerializer
import com.example.audio.ScaleDetector
import com.example.audio.TagFixer
import com.example.crash.CrashReporter
import com.example.data.model.Playlist
import com.example.data.model.ScaleFamily
import com.example.data.model.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin

class RhythmEngineTest {

    @Test
    fun `scale detector identifies Ahava Rabbah shtieger from b2 and major 3rd`() {
        // C Ahava Rabbah: C (0), Db (2), E (8), F (10), G (14), Ab (16), Bb (20)
        val hist = FloatArray(24)
        hist[0] = 10f
        hist[2] = 7.5f
        hist[8] = 8f
        hist[10] = 6f
        hist[14] = 8f
        hist[16] = 5.5f
        hist[20] = 5f

        val estimate = ScaleDetector.detectFromHistogram24(hist)
        assertEquals(0, estimate.rootPitchClass)
        assertTrue(
            "Expected Ahava Rabbah or Hijaz, got ${estimate.family}",
            estimate.family == ScaleFamily.AHAVA_RABBAH || estimate.family == ScaleFamily.HIJAZ
        )
    }

    @Test
    fun `scale detector identifies quarter-tone Maqam Rast from synthetic PCM`() {
        // Generate synthetic C Rast signal: C4 (261.63), D4, E-half-flat (+50 cents above D#), G4, B-half-flat
        val sampleRate = 22050
        val seconds = 2
        val pcm = FloatArray(sampleRate * seconds)
        val midiNotes = listOf(60.0, 62.0, 63.5, 65.0, 67.0, 69.0, 70.5) // 63.5 & 70.5 are quarter-tones!
        val weights = listOf(1.2, 0.8, 1.1, 0.8, 1.1, 0.7, 1.0)

        for (i in pcm.indices) {
            val t = i.toDouble() / sampleRate
            var sample = 0.0
            for (n in midiNotes.indices) {
                val freq = 440.0 * 2.0.pow((midiNotes[n] - 69.0) / 12.0)
                sample += weights[n] * sin(2.0 * PI * freq * t)
            }
            pcm[i] = (sample / midiNotes.size).toFloat()
        }

        val chroma24 = ScaleDetector.computeChroma24FromPcm(pcm, sampleRate)
        val estimate = ScaleDetector.detectFromHistogram24(chroma24)
        assertEquals(ScaleFamily.RAST, estimate.family)
        assertEquals(0, estimate.rootPitchClass)
        assertTrue(estimate.quarterToneStrength > 0.1f)
    }

    @Test
    fun `scale detector separates C Major from A Minor`() {
        val cMajor = FloatArray(24).apply {
            this[0] = 10f; this[4] = 5f; this[8] = 7f; this[10] = 6f; this[14] = 8f; this[18] = 5f; this[22] = 4f
        }
        val aMinor = FloatArray(24).apply {
            // A=18, B=22, C=0, D=4, E=8, F=10, G=14 (plus slight G#=16)
            this[18] = 10f; this[22] = 4f; this[0] = 8f; this[4] = 5f; this[8] = 7.5f; this[10] = 5f; this[14] = 4f; this[16] = 3.5f
        }

        val resMaj = ScaleDetector.detectFromHistogram24(cMajor)
        val resMin = ScaleDetector.detectFromHistogram24(aMinor)
        assertEquals(ScaleFamily.MAJOR, resMaj.family)
        assertEquals(0, resMaj.rootPitchClass)
        assertEquals(ScaleFamily.MINOR, resMin.family)
        assertEquals(9, resMin.rootPitchClass) // 9 = A
    }

    @Test
    fun `tag fixer splits artist from title cleans english credits and preserves live`() {
        val messyTrack = sampleTrack(
            id = 1L,
            rawTitle = "אברהם פריד - עלה קטן שלי (Live at Caesarea) [Official Video]",
            rawArtist = "Jewish Music Official Channel"
        )
        val proposal = TagFixer.analyzeProposal(messyTrack)
        assertNotNull(proposal)
        assertEquals("אברהם פריד", proposal!!.proposedArtist)
        assertTrue(proposal.isLive)
        assertTrue(proposal.proposedTitle.contains("עלה קטן שלי"))
        assertTrue(proposal.proposedTitle.contains("Live") || proposal.proposedTitle.contains("הופעה חיה"))
        assertFalse(proposal.proposedTitle.contains("Official Video"))
    }

    @Test
    fun `tag fixer splits multi artists and detects cover or remix`() {
        val hebrewDuo = TagFixer.splitArtists("אייל גולן ועדן חסון")
        assertEquals(listOf("אייל גולן", "עדן חסון"), hebrewDuo)

        val englishCollab = TagFixer.splitArtists("Ishay Ribo & Amir Dadon feat. Nathan Goshen")
        assertEquals(listOf("Ishay Ribo", "Amir Dadon", "Nathan Goshen"), englishCollab)

        val (isRemix, label) = TagFixer.detectCoverOrRemix("מחרוזת שמחה (DJ Mix Remix)")
        assertTrue(isRemix)
        assertEquals("רמיקס", label)
    }

    @Test
    fun `tag fixer hides duplicate tracks keeping best copy`() {
        val copy1 = sampleTrack(id = 1L, rawTitle = "שיר דוגמה", rawArtist = "אמן א", albumId = 0L, sizeBytes = 1_000_000L)
        val copy2 = sampleTrack(id = 2L, rawTitle = "שיר דוגמה", rawArtist = "אמן א", albumId = 42L, sizeBytes = 4_000_000L)
        val marked = TagFixer.markDuplicates(listOf(copy1, copy2))
        assertTrue(marked.first { it.id == 1L }.isDuplicateHidden)
        assertFalse(marked.first { it.id == 2L }.isDuplicateHidden)
    }

    @Test
    fun `id3 tag writer preserves APIC cover art while updating text tags`() {
        // Construct minimal ID3v2.3 file with TIT2 and APIC frame + dummy audio bytes
        val apicPayload = byteArrayOf(0x00, 'i'.code.toByte(), 'm'.code.toByte(), 'g'.code.toByte(), 0x00, 0x03, 0x00, 0x7F, 0x4A, 0x50)
        val apicFrame = "APIC".toByteArray(Charsets.ISO_8859_1) +
            byteArrayOf(0, 0, 0, apicPayload.size.toByte()) +
            byteArrayOf(0, 0) + apicPayload

        val oldTit2Payload = byteArrayOf(0x00) + "Old Title".toByteArray(Charsets.ISO_8859_1)
        val oldTit2Frame = "TIT2".toByteArray(Charsets.ISO_8859_1) +
            byteArrayOf(0, 0, 0, oldTit2Payload.size.toByte()) +
            byteArrayOf(0, 0) + oldTit2Payload

        val tagSize = apicFrame.size + oldTit2Frame.size
        val header = byteArrayOf(
            'I'.code.toByte(), 'D'.code.toByte(), '3'.code.toByte(), 3, 0, 0,
            0, 0, 0, tagSize.toByte()
        )
        val audioPayload = byteArrayOf(0xFF.toByte(), 0xFB.toByte(), 0x90.toByte(), 0x00)
        val mp3Bytes = header + oldTit2Frame + apicFrame + audioPayload

        val rewritten = Id3TagWriter.rewriteMp3BytesWithId3(
            bytes = mp3Bytes,
            title = "שיר חדש",
            artist = "אמן חדש",
            album = "אלבום חדש"
        )
        assertNotNull(rewritten)
        val asText = String(rewritten!!, Charsets.ISO_8859_1)
        assertTrue("APIC frame must be preserved", asText.contains("APIC"))
        assertTrue("TIT2 frame must exist", asText.contains("TIT2"))
        // Audio bytes preserved at tail
        assertEquals(0xFF.toByte(), rewritten[rewritten.size - 4])
        assertEquals(0xFB.toByte(), rewritten[rewritten.size - 3])
    }

    @Test
    fun `lrc parser syncs active line and searches lyric snippets`() {
        val lrc = """
            [00:05.00] שורה ראשונה בשיר
            [00:12.50] פזמון מרגש בלב
            [00:20.00] סיום שקט
        """.trimIndent()

        val parsed = LrcParser.parseLrc(lrc)
        assertEquals(3, parsed.size)
        assertEquals(0, LrcParser.findActiveLineIndex(parsed, 6_000L))
        assertEquals(1, LrcParser.findActiveLineIndex(parsed, 15_000L))
        assertEquals("פזמון מרגש בלב", LrcParser.findMatchingSnippet(lrc, "מרגש"))
    }

    @Test
    fun `playlist serializer exports and imports M3U and JSON`() {
        val t1 = sampleTrack(id = 10L, rawTitle = "שיר א", rawArtist = "זמר א")
        val t2 = sampleTrack(id = 11L, rawTitle = "שיר ב", rawArtist = "זמר ב")
        val playlist = Playlist(id = 1L, name = "מועדפים", tracks = listOf(t1, t2))

        val m3u = PlaylistSerializer.exportToM3u(playlist)
        val (m3uName, m3uImported) = PlaylistSerializer.importPlaylist(m3u, "גיבוי", listOf(t1, t2))
        assertEquals("מועדפים", m3uName)
        assertEquals(2, m3uImported.size)

        val json = PlaylistSerializer.exportToJson(playlist)
        val (jsonName, jsonImported) = PlaylistSerializer.importPlaylist(json, "גיבוי", listOf(t1, t2))
        assertEquals("מועדפים", jsonName)
        assertEquals(2, jsonImported.size)
    }

    @Test
    fun `crash reporter builds structured record with accurate hebrew diagnostics hints`() {
        val oomRecord = CrashReporter.buildRecord(
            threadName = "main",
            throwable = OutOfMemoryError("Bitmap allocation exceeded"),
            isFatal = true,
            sourceTag = "UncaughtException"
        )
        assertTrue(oomRecord.isFatal)
        assertEquals("OutOfMemoryError", oomRecord.exceptionType)
        assertTrue(oomRecord.hebrewHint().contains("זיכרון"))
        assertTrue(oomRecord.formatFullReport().contains("FATAL"))
        assertTrue(oomRecord.formatFullReport().contains("Bitmap allocation exceeded"))

        val codecRecord = CrashReporter.buildRecord(
            threadName = "AnalysisWorker",
            throwable = IllegalStateException("MediaCodec decoder failed on corrupt mp3"),
            isFatal = false,
            sourceTag = "AudioAnalyzer"
        )
        assertFalse(codecRecord.isFatal)
        assertTrue(codecRecord.hebrewHint().contains("פענוח"))
        assertTrue(codecRecord.formatFullReport().contains("NON-FATAL (AudioAnalyzer)"))

        val permRecord = CrashReporter.buildRecord(
            threadName = "Scanner",
            throwable = SecurityException("Missing READ_MEDIA_AUDIO"),
            isFatal = false,
            sourceTag = "MediaLibraryScanner"
        )
        assertTrue(permRecord.hebrewHint().contains("הרשאת גישה"))
    }

    private fun sampleTrack(
        id: Long,
        rawTitle: String,
        rawArtist: String,
        albumId: Long = 1L,
        sizeBytes: Long = 2_500_000L
    ): Track {
        val split = TagFixer.splitArtists(rawArtist)
        val isLive = TagFixer.detectIsLive(rawTitle)
        val (isCover, variant) = TagFixer.detectCoverOrRemix(rawTitle)
        return Track(
            id = id,
            contentUri = "content://media/external/audio/media/$id",
            filePath = "/storage/emulated/0/Music/$id.mp3",
            folderPath = "/storage/emulated/0/Music",
            folderName = "Music",
            title = rawTitle,
            rawTitle = rawTitle,
            artist = rawArtist,
            rawArtist = rawArtist,
            splitArtists = split,
            album = "אלבום",
            albumId = albumId,
            durationMs = 210_000L,
            sizeBytes = sizeBytes,
            dateAddedSec = 1000L,
            isLive = isLive,
            isCoverOrRemix = isCover,
            variantLabel = variant,
            bpm = 110f,
            energy = 0.6f,
            toneColorBrightness = 0.5f,
            vocalRatio = 0.6f,
            loudnessDb = -14f,
            internalScaleRoot = 0,
            internalScaleFamily = ScaleFamily.MAJOR,
            scaleConfidence = 0.8f,
            detectedStyleTags = listOf("ישראלי"),
            userStyleTags = emptyList(),
            isLiked = false,
            playCount = 0,
            skipCount = 0,
            lastPlayedAt = 0L,
            lyricsText = null,
            hasSyncedLyrics = false,
            isAnalyzed = true,
            duplicateGroupKey = TagFixer.buildDuplicateKey(rawTitle, split, isLive, isCover, 210_000L)
        )
    }
}

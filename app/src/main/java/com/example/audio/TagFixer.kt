package com.example.audio

import com.example.data.model.TagFixProposal
import com.example.data.model.Track
import kotlin.math.abs

object TagFixer {

    private val channelOrGarbageArtists = setOf(
        "", "<unknown>", "unknown", "unknown artist", "אמן לא ידוע", "לא ידוע",
        "various artists", "various", "youtube", "official", "topic", "music",
        "israel", "israeli music", "jewish music", "records", "channel"
    )

    private val channelSuffixRegex = Regex(
        """\b(official\s*(channel|music|audio|video)?|topic|vevo|records|production|tv|il)\b|הערוץ הרשמי|הערוץ|מוזיקה""",
        RegexOption.IGNORE_CASE
    )

    private val creditNoisePatterns = listOf(
        Regex("""[\(\[]\s*(official\s*(music\s*)?(video|audio|lyric\s*video|lyrics|visualizer|clip)?|lyric\s*video|lyrics|audio|hd|4k|hq|mp3|full\s*song|new\s*\d{4})\s*[\)\]]""", RegexOption.IGNORE_CASE),
        Regex("""[\(\[]\s*(prod\.?\s*by\s+[^\)\]]+|directed\s*by\s+[^\)\]]+|קליפ רשמי|אודיו רשמי|שיר חדש|מילים)\s*[\)\]]""", RegexOption.IGNORE_CASE),
        Regex("""\|\s*(official.*|קליפ.*|אודיו.*)$""", RegexOption.IGNORE_CASE),
        Regex("""\s*\.(mp3|m4a|wav|flac|ogg|aac)$""", RegexOption.IGNORE_CASE)
    )

    private val liveRegex = Regex(
        """(\b(live|live\s+at|live\s+in|live\s+session|concert)\b|הופעה\s*חיה|בהופעה|מופע|לייב|קיסריה|זאפה|אמפי)""",
        RegexOption.IGNORE_CASE
    )

    private val coverRemixRegex = Regex(
        """(\b(remix|rework|bootleg|mashup|vip|club\s*mix|radio\s*edit|cover|acoustic\s*cover|unplugged)\b|רמיקס|רימיקס|קאבר|גרסת\s*כיסוי|מאש\s*אפ)""",
        RegexOption.IGNORE_CASE
    )

    fun detectIsLive(title: String, album: String = ""): Boolean {
        return liveRegex.containsMatchIn(title) || liveRegex.containsMatchIn(album)
    }

    fun detectCoverOrRemix(title: String, album: String = ""): Pair<Boolean, String?> {
        val combined = "$title $album"
        val match = coverRemixRegex.find(combined) ?: return false to null
        val matchedText = match.value.lowercase()
        val label = when {
            matchedText.contains("remix") || matchedText.contains("רמיקס") || matchedText.contains("רימיקס") ||
                matchedText.contains("club") || matchedText.contains("bootleg") || matchedText.contains("vip") -> "רמיקס"
            matchedText.contains("mashup") || matchedText.contains("מאש") -> "מאש-אפ"
            else -> "גרסת כיסוי"
        }
        return true to label
    }

    fun splitArtists(rawArtist: String): List<String> {
        val cleaned = rawArtist.trim()
        if (cleaned.isBlank() || cleaned.lowercase() in channelOrGarbageArtists) {
            return listOf("אמן לא ידוע")
        }

        // First split on explicit collaboration delimiters
        val explicitDelimiter = Regex(
            """\s*(?:&|,|/|;|\+|\bx\b|\bX\b|\bfeat\b\.?|\bft\b\.?|\bfeaturing\b|\bwith\b|\bvs\b\.?|מארחים את|מארח את|מארחים|מארח|בשיתוף עם|בשיתוף|עם|ו-)\s*""",
            RegexOption.IGNORE_CASE
        )

        val primaryParts = cleaned.split(explicitDelimiter)
            .map { it.trim().trim('-', '_', '(', ')') }
            .filter { it.isNotBlank() }

        // Handle Hebrew conjunctive " ו" in patterns like "אייל גולן ועדן חסון" (at least two words before or multi-word phrasing)
        val result = mutableListOf<String>()
        val hebrewAndRegex = Regex("""^(.{2,}\s+\S+)\s+ו([א-ת].{2,}\s+\S.*)$""")
        for (part in primaryParts) {
            val m = hebrewAndRegex.matchEntire(part)
            if (m != null) {
                result += m.groupValues[1].trim()
                result += m.groupValues[2].trim()
            } else {
                result += part
            }
        }

        return result.distinct().ifEmpty { listOf("אמן לא ידוע") }
    }

    fun analyzeProposal(track: Track): TagFixProposal? {
        val rawTitle = track.rawTitle.trim()
        val rawArtist = track.rawArtist.trim()
        val rawAlbum = track.album.trim()

        var proposedTitle = rawTitle
        var proposedArtist = rawArtist
        var proposedAlbum = rawAlbum
        val reasons = mutableListOf<String>()

        val isLive = detectIsLive(rawTitle, rawAlbum)
        val (isCoverOrRemix, variantLabel) = detectCoverOrRemix(rawTitle, rawAlbum)

        // 1. Clean noise credits from title
        for (pattern in creditNoisePatterns) {
            val next = proposedTitle.replace(pattern, " ").replace(Regex("\\s{2,}"), " ").trim()
            if (next != proposedTitle) {
                proposedTitle = next
                if ("נוקו קרדיטים ותגיות מיותרות מהשם" !in reasons) {
                    reasons += "נוקו קרדיטים ותגיות מיותרות מהשם"
                }
            }
        }

        // 2. Detect artist crammed into title (e.g. "Artist - Title" or "Title - Artist")
        val artistLooksLikeChannel = rawArtist.lowercase() in channelOrGarbageArtists ||
            channelSuffixRegex.containsMatchIn(rawArtist)

        val dashSplit = Regex("""^(.+?)\s*[-–—]\s*(.+)$""").matchEntire(proposedTitle)
        if (dashSplit != null) {
            val left = dashSplit.groupValues[1].trim()
            val right = dashSplit.groupValues[2].trim()

            if (artistLooksLikeChannel || rawArtist.isBlank() ||
                rawArtist.equals(left, ignoreCase = true) ||
                proposedTitle.contains(rawArtist, ignoreCase = true)
            ) {
                // Usually left is Artist, right is Title
                if (left.length in 2..45 && right.length >= 2) {
                    proposedArtist = left
                    proposedTitle = right
                    reasons += "הופרד שם האמן מתוך שם השיר"
                }
            }
        }

        // 3. Clean channel suffixes from artist if needed
        if (channelSuffixRegex.containsMatchIn(proposedArtist)) {
            val cleanedArtist = proposedArtist.replace(channelSuffixRegex, "")
                .replace(Regex("""[-–_|]+$"""), "")
                .replace(Regex("""\s{2,}"""), " ")
                .trim()
            if (cleanedArtist.length >= 2 && cleanedArtist != proposedArtist) {
                proposedArtist = cleanedArtist
                reasons += "נוקה שם ערוץ משדה האמן"
            }
        }

        // 4. Preserve Live marker cleanly so live version stays distinct from studio version
        if (isLive && !liveRegex.containsMatchIn(proposedTitle)) {
            proposedTitle = "$proposedTitle (הופעה חיה)"
            reasons += "נשמר סימון הופעה חיה"
        }

        // 5. Clean album if it's a generic download folder
        if (proposedAlbum.equals("Download", ignoreCase = true) ||
            proposedAlbum.equals("Music", ignoreCase = true) ||
            proposedAlbum.equals("WhatsApp Audio", ignoreCase = true)
        ) {
            proposedAlbum = if (isLive) "הופעות חיות" else "סינגלים"
            reasons += "סודר שם האלבום מתיקיית הורדות"
        }

        // Normalize punctuation
        proposedTitle = proposedTitle.trim(' ', '-', '_', '|')
        proposedArtist = proposedArtist.trim(' ', '-', '_', '|').ifBlank { "אמן לא ידוע" }

        val changed = !proposedTitle.equals(rawTitle, ignoreCase = false) ||
            !proposedArtist.equals(rawArtist, ignoreCase = false) ||
            !proposedAlbum.equals(rawAlbum, ignoreCase = false)

        if (!changed) return null

        return TagFixProposal(
            trackId = track.id,
            originalTitle = rawTitle,
            originalArtist = rawArtist,
            originalAlbum = rawAlbum,
            proposedTitle = proposedTitle,
            proposedArtist = proposedArtist,
            proposedAlbum = proposedAlbum,
            isLive = isLive,
            isCoverOrRemix = isCoverOrRemix,
            reasons = reasons.ifEmpty { listOf("סידור תגיות אוטומטי") }
        )
    }

    fun buildDuplicateKey(
        cleanTitle: String,
        splitArtists: List<String>,
        isLive: Boolean,
        isCoverOrRemix: Boolean,
        durationMs: Long
    ): String {
        val normTitle = cleanTitle.lowercase()
            .replace(Regex("""[^\p{L}\p{N}]"""), "")
        val normArtist = (splitArtists.firstOrNull() ?: "").lowercase()
            .replace(Regex("""[^\p{L}\p{N}]"""), "")
        val durationBucket = (durationMs / 3000L) // within ~3 seconds
        return "$normTitle|$normArtist|$isLive|$isCoverOrRemix|$durationBucket"
    }

    /**
     * Marks redundant duplicate tracks as hidden while keeping the best copy
     * (preferring tracks with album art / larger bitrate/size).
     */
    fun markDuplicates(tracks: List<Track>): List<Track> {
        val groups = tracks.groupBy { it.duplicateGroupKey }
        val hiddenIds = mutableSetOf<Long>()

        for ((key, group) in groups) {
            if (group.size <= 1 || key.startsWith("|")) continue
            // Also verify duration difference <= 4000ms within group
            val keeper = group.maxWithOrNull(
                compareBy<Track> { if (it.albumId > 0L) 1 else 0 }
                    .thenBy { if (it.hasSyncedLyrics) 1 else 0 }
                    .thenBy { it.sizeBytes }
            ) ?: continue

            for (candidate in group) {
                if (candidate.id != keeper.id && abs(candidate.durationMs - keeper.durationMs) <= 4500L) {
                    hiddenIds += candidate.id
                }
            }
        }

        return tracks.map { track ->
            track.copy(isDuplicateHidden = track.id in hiddenIds)
        }
    }
}

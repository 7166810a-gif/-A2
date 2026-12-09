package com.example.data.model

import kotlinx.serialization.Serializable

enum class HomeShelfType(val displayNameHe: String, val descriptionHe: String) {
    QUICK_PICKS("חיוג מהיר", "שירים מותאמים להפעלה מיידית"),
    MOODS("מצב רוח לרגע", "רגוע, קצבי, שמח או ריכוז"),
    MIXES("מיקסים בשבילך", "מיקסים אוטומטיים לפי טעם, קצב וסגנון"),
    ALBUMS_FOR_YOU("אלבומים בשבילך", "אלבומים מומלצים מהספרייה שלך"),
    TOP_ARTIST("האמן שאתם הכי מאזינים לו", "מדף מיוחד לאמן המוביל שלך"),
    LIVE_PERFORMANCES("הופעות חיות", "הקלטות מהופעות חיות בנפרד מגרסאות אולפן"),
    COVERS_AND_REMIXES("גרסאות כיסוי ורמיקסים", "קאברים, רמיקסים ועיבודים מיוחדים"),
    FORGOTTEN_GEMS("פנינים שטרם התגלו", "שירים טובים שלא קיבלו מספיק השמעות")
}

enum class MoodType(val labelHe: String, val subtitleHe: String) {
    CALM("רגוע", "טמפו מתון, אנרגיה רכה וגוון חם"),
    UPBEAT("קצבי", "קצב מהיר ואנרגיה גבוהה"),
    HAPPY("שמח", "צליל בהיר, מז'ורי ומרומם"),
    FOCUS("ריכוז", "זרימה יציבה, אינסטרומנטלי או רגוע")
}

enum class ScaleFamily(val displayNameHe: String, val isJewishOrOriental: Boolean) {
    MAJOR("מז'ור", false),
    MINOR("מינור", false),
    AHAVA_RABBAH("אהבה רבה (פריגיש)", true),
    MAGEN_AVOT("מגן אבות", true),
    ADONAI_MALACH("אדוני מלך", true),
    MI_SHEBERACH("מי שברך", true),
    HIJAZ("חיג'אז", true),
    NAHAWAND("נהוונד", true),
    KURD("כורד", true),
    RAST("ראסט (כולל רבעי טון)", true),
    BAYATI("בייאתי (כולל רבעי טון)", true)
}

@Serializable
data class ScaleEstimate(
    val rootPitchClass: Int, // 0 = C .. 11 = B
    val family: ScaleFamily,
    val confidence: Float,
    val quarterToneStrength: Float = 0f
)

data class Track(
    val id: Long,
    val contentUri: String,
    val filePath: String,
    val folderPath: String,
    val folderName: String,
    val title: String,
    val rawTitle: String,
    val artist: String,
    val rawArtist: String,
    val splitArtists: List<String>,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val sizeBytes: Long,
    val dateAddedSec: Long,
    val isLive: Boolean,
    val isCoverOrRemix: Boolean,
    val variantLabel: String?, // e.g., "הופעה חיה", "רמיקס", "קאבר"
    val bpm: Float?,
    val energy: Float?, // 0f..1f
    val toneColorBrightness: Float?, // 0f..1f (warm/dark -> bright)
    val vocalRatio: Float?, // 0f..1f
    val loudnessDb: Float?, // measured RMS in dBFS for normalization
    val internalScaleRoot: Int?,
    val internalScaleFamily: ScaleFamily?,
    val scaleConfidence: Float?,
    val detectedStyleTags: List<String>,
    val userStyleTags: List<String>,
    val isLiked: Boolean,
    val isDisliked: Boolean = false,
    val affinityScore: Int = 50, // 0..100% computed taste match score
    val playCount: Int,
    val skipCount: Int,
    val lastPlayedAt: Long,
    val lyricsText: String?,
    val hasSyncedLyrics: Boolean,
    val isAnalyzed: Boolean,
    val duplicateGroupKey: String,
    val isDuplicateHidden: Boolean = false
) {
    val allStyleTags: List<String>
        get() = (userStyleTags + detectedStyleTags).distinct()
}

data class ArtistProfile(
    val name: String,
    val tracks: List<Track>,
    val rating: Int, // 0..5
    val styleTags: List<String>,
    val totalPlays: Int,
    val totalLikes: Int,
    val artworkUri: String?
)

data class AlbumSummary(
    val name: String,
    val primaryArtist: String,
    val tracks: List<Track>,
    val albumId: Long,
    val artworkUri: String?,
    val score: Float
)

data class FolderNode(
    val path: String,
    val name: String,
    val tracks: List<Track>
)

data class Playlist(
    val id: Long,
    val name: String,
    val isAutoLiked: Boolean = false,
    val tracks: List<Track> = emptyList(),
    val createdAt: Long = System.currentTimeMillis()
)

data class LrcLine(
    val timeMs: Long,
    val text: String
)

data class TagFixProposal(
    val trackId: Long,
    val originalTitle: String,
    val originalArtist: String,
    val originalAlbum: String,
    val proposedTitle: String,
    val proposedArtist: String,
    val proposedAlbum: String,
    val isLive: Boolean,
    val isCoverOrRemix: Boolean,
    val reasons: List<String>,
    val selected: Boolean = true
)

data class HomeMix(
    val id: String,
    val title: String,
    val subtitle: String,
    val tracks: List<Track>,
    val accentIndex: Int
)

data class SearchResultItem(
    val track: Track,
    val matchedLyricSnippet: String? = null
)

enum class AccentTheme(val id: String, val labelHe: String, val primaryHex: Long) {
    GOLD("gold", "זהב ירושלמי", 0xFFF5A623),
    BLUE("blue", "כחול לילה", 0xFF3D7AF5),
    PURPLE("purple", "סגול אולפן", 0xFF9D4EDD),
    EMERALD("emerald", "ירוק אזמרגד", 0xFF2EC4B6),
    RUBY("ruby", "אדום אודם", 0xFFE63946)
}

enum class LyricsFontSize(val id: String, val labelHe: String, val spSize: Int) {
    SMALL("SMALL", "קטן", 14),
    MEDIUM("MEDIUM", "רגיל", 16),
    LARGE("LARGE", "גדול", 20),
    HUGE("HUGE", "ענק", 24);

    companion object {
        fun fromId(id: String): LyricsFontSize {
            return entries.find { it.id.equals(id, ignoreCase = true) } ?: MEDIUM
        }
    }
}

data class AppSettings(
    val volumeNormalizationEnabled: Boolean = true,
    val pauseAtZeroVolume: Boolean = true,
    val showSeekButtons: Boolean = true,
    val writeTagsToFiles: Boolean = false,
    val darkTheme: Boolean = true,
    val visibleHomeShelves: Set<HomeShelfType> = HomeShelfType.entries.toSet(),
    val eqEnabled: Boolean = false,
    val eqPresetName: String = "רגיל",
    val eqBandLevelsMb: List<Int> = listOf(0, 0, 0, 0, 0),
    val bassBoostStrength: Int = 0, // 0..1000
    val virtualizerStrength: Int = 0, // 0..1000
    val reverbPreset: Int = 0, // 0=none, 1=small room, 2=medium hall, 3=large hall, 4=plate
    val accentThemeId: String = "gold",
    val lyricsFontSizeId: String = "MEDIUM",
    val stopAtTrackEnd: Boolean = false,
    val hideDislikedFromLibrary: Boolean = false,
    val preferredVibesCsv: String = "",
    val preferredBpmCategory: String = "ALL" // ALL, SLOW, MODERATE, FAST
)

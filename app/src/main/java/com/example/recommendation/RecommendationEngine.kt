package com.example.recommendation

import com.example.data.model.AlbumSummary
import com.example.data.model.ArtistProfile
import com.example.data.model.HomeMix
import com.example.data.model.MoodType
import com.example.data.model.ScaleFamily
import com.example.data.model.Track
import kotlin.math.abs

data class HomeRecommendations(
    val quickPicks: List<Track>,
    val mixes: List<HomeMix>,
    val albumsForYou: List<AlbumSummary>,
    val liveTracks: List<Track>,
    val coverAndRemixTracks: List<Track>,
    val topArtist: ArtistProfile?,
    val forgottenGems: List<Track>
)

/**
 * Local-only taste & acoustic recommendation engine.
 * Cross-references measured audio features (BPM, energy, tone brightness, vocal ratio,
 * and internal scale/shtieger/maqam compatibility) with behavioral signals
 * (plays, skips, likes, artist ratings, and user style tags).
 */
object RecommendationEngine {

    fun scoreTrack(
        track: Track,
        artistPrefs: Map<String, ArtistProfile>,
        likedCentroid: AcousticCentroid?
    ): Float {
        var score = 1.0f

        // Direct behavior signals
        if (track.isLiked) score += 2.6f
        score += (track.playCount.coerceAtMost(25)) * 0.22f
        score -= (track.skipCount.coerceAtMost(20)) * 0.45f

        // Artist star ratings & artist style affinity across split artists
        val artistScores = track.splitArtists.mapNotNull { artistName ->
            artistPrefs[artistName]?.let { profile ->
                val ratingBoost = if (profile.rating > 0) (profile.rating - 2.5f) * 0.9f else 0f
                val playBoost = (profile.totalPlays.coerceAtMost(40)) * 0.04f
                ratingBoost + playBoost
            }
        }
        if (artistScores.isNotEmpty()) {
            score += artistScores.max()
        }

        // Acoustic & internal scale compatibility with user's liked/highly-played centroid
        if (likedCentroid != null && track.isAnalyzed) {
            val bpmSim = 1f - (abs((track.bpm ?: 110f) - likedCentroid.avgBpm) / 80f).coerceIn(0f, 1f)
            val energySim = 1f - abs((track.energy ?: 0.5f) - likedCentroid.avgEnergy)
            val brightnessSim = 1f - abs((track.toneColorBrightness ?: 0.5f) - likedCentroid.avgBrightness)
            val scaleAffinity = if (track.internalScaleFamily != null &&
                track.internalScaleFamily == likedCentroid.favoriteScaleFamily
            ) 0.75f else if (track.internalScaleFamily?.isJewishOrOriental == true &&
                likedCentroid.prefersJewishOrOriental
            ) 0.45f else 0f

            score += (bpmSim * 0.6f) + (energySim * 0.8f) + (brightnessSim * 0.5f) + scaleAffinity
        }

        // Slight freshness boost for newly added or underplayed tracks so library stays alive
        if (track.playCount == 0 && track.skipCount == 0) {
            score += 0.35f
        }

        return score
    }

    data class AcousticCentroid(
        val avgBpm: Float,
        val avgEnergy: Float,
        val avgBrightness: Float,
        val favoriteScaleFamily: ScaleFamily?,
        val prefersJewishOrOriental: Boolean
    )

    fun computeTasteCentroid(tracks: List<Track>): AcousticCentroid? {
        val positive = tracks.filter { it.isAnalyzed && (it.isLiked || it.playCount >= 2) && it.skipCount <= it.playCount }
        if (positive.isEmpty()) return null

        val avgBpm = positive.mapNotNull { it.bpm }.average().toFloat()
        val avgEnergy = positive.mapNotNull { it.energy }.average().toFloat()
        val avgBrightness = positive.mapNotNull { it.toneColorBrightness }.average().toFloat()
        val topScale = positive.mapNotNull { it.internalScaleFamily }
            .groupingBy { it }
            .eachCount()
            .maxByOrNull { it.value }?.key
        val jewishCount = positive.count { it.internalScaleFamily?.isJewishOrOriental == true }

        return AcousticCentroid(
            avgBpm = avgBpm,
            avgEnergy = avgEnergy,
            avgBrightness = avgBrightness,
            favoriteScaleFamily = topScale,
            prefersJewishOrOriental = jewishCount >= (positive.size * 0.3f)
        )
    }

    fun buildHomeRecommendations(
        visibleTracks: List<Track>,
        artistProfiles: List<ArtistProfile>
    ): HomeRecommendations {
        if (visibleTracks.isEmpty()) {
            return HomeRecommendations(
                quickPicks = emptyList(),
                mixes = emptyList(),
                albumsForYou = emptyList(),
                liveTracks = emptyList(),
                coverAndRemixTracks = emptyList(),
                topArtist = null,
                forgottenGems = emptyList()
            )
        }

        val artistMap = artistProfiles.associateBy { it.name }
        val centroid = computeTasteCentroid(visibleTracks)
        val scored = visibleTracks.map { it to scoreTrack(it, artistMap, centroid) }
            .sortedByDescending { it.second }

        val quickPicks = scored.map { it.first }.take(12)

        // Mixes
        val mixes = buildList {
            // Mix 1: Personalized Taste Mix
            add(
                HomeMix(
                    id = "taste_mix",
                    title = "מיקס מותאם אישית",
                    subtitle = "לפי ההשמעות, הלייקים והדירוגים שלך",
                    tracks = scored.map { it.first }.take(18),
                    accentIndex = 0
                )
            )
            // Mix 2: High-energy / Rhythm Mix
            val energetic = visibleTracks
                .filter { (it.energy ?: 0.5f) >= 0.56f || (it.bpm ?: 110f) >= 115f }
                .sortedByDescending { (it.energy ?: 0.5f) * 2f + scoreTrack(it, artistMap, centroid) * 0.4f }
                .take(18)
            if (energetic.isNotEmpty()) {
                add(
                    HomeMix(
                        id = "energy_mix",
                        title = "מיקס אנרגיה וקצב",
                        subtitle = "ביטים מהירים וצליל סוחף",
                        tracks = energetic,
                        accentIndex = 1
                    )
                )
            }
            // Mix 3: Warm & Chill / Acoustic Mix
            val chill = visibleTracks
                .filter { (it.energy ?: 0.5f) <= 0.52f }
                .sortedByDescending { (1f - (it.energy ?: 0.5f)) + scoreTrack(it, artistMap, centroid) * 0.3f }
                .take(18)
            if (chill.isNotEmpty()) {
                add(
                    HomeMix(
                        id = "chill_mix",
                        title = "מיקס רגוע ואקוסטי",
                        subtitle = "גוון חם וטמפו מתון",
                        tracks = chill,
                        accentIndex = 2
                    )
                )
            }
            // Mix 4: Jewish / Oriental Soul Mix (leverages internal shtieger & maqam signals!)
            val soulModal = visibleTracks.filter {
                it.internalScaleFamily?.isJewishOrOriental == true ||
                    it.allStyleTags.any { tag -> tag.contains("חסידי") || tag.contains("מזרחי") || tag.contains("יהודי") }
            }
            if (soulModal.isNotEmpty()) {
                add(
                    HomeMix(
                        id = "soul_modal_mix",
                        title = "מיקס נשמה, שטייגער ומקאם",
                        subtitle = "קומזיץ, פיוט וניגונים לפי התאמת סולמות",
                        tracks = soulModal.take(18),
                        accentIndex = 3
                    )
                )
            }
        }

        // Albums for you
        val albumsForYou = visibleTracks
            .filter { it.album.isNotBlank() }
            .groupBy { it.album }
            .map { (albumName, tracks) ->
                val avgScore = tracks.map { scoreTrack(it, artistMap, centroid) }.average().toFloat()
                val artTrack = tracks.firstOrNull { it.albumId > 0L } ?: tracks.first()
                AlbumSummary(
                    name = albumName,
                    primaryArtist = tracks.first().splitArtists.firstOrNull() ?: tracks.first().artist,
                    tracks = tracks,
                    albumId = artTrack.albumId,
                    artworkUri = if (artTrack.albumId > 0L) "content://media/external/audio/albumart/${artTrack.albumId}" else null,
                    score = avgScore
                )
            }
            .sortedByDescending { it.score }
            .take(10)

        val liveTracks = visibleTracks.filter { it.isLive }
        val coverAndRemixTracks = visibleTracks.filter { it.isCoverOrRemix }

        // Top listened artist
        val topArtist = artistProfiles
            .filter { it.tracks.isNotEmpty() }
            .maxWithOrNull(
                compareBy<ArtistProfile> { it.totalPlays * 2 + it.totalLikes * 3 + it.rating * 4 }
                    .thenBy { it.tracks.size }
            )

        // Forgotten gems: tracks with low play count & low skips that match acoustic taste
        val forgottenGems = visibleTracks
            .filter { it.playCount <= 1 && it.skipCount == 0 }
            .sortedByDescending { scoreTrack(it, artistMap, centroid) }
            .take(12)

        return HomeRecommendations(
            quickPicks = quickPicks,
            mixes = mixes,
            albumsForYou = albumsForYou,
            liveTracks = liveTracks,
            coverAndRemixTracks = coverAndRemixTracks,
            topArtist = topArtist,
            forgottenGems = forgottenGems
        )
    }

    fun filterByMood(tracks: List<Track>, mood: MoodType): List<Track> {
        return when (mood) {
            MoodType.CALM -> tracks.sortedBy {
                val e = it.energy ?: 0.5f
                val b = it.bpm ?: 110f
                e * 2.0f + ((b - 65f) / 120f)
            }
            MoodType.UPBEAT -> tracks.sortedByDescending {
                val e = it.energy ?: 0.5f
                val b = it.bpm ?: 110f
                e * 1.8f + ((b - 65f) / 120f)
            }
            MoodType.HAPPY -> tracks.sortedByDescending {
                val bright = it.toneColorBrightness ?: 0.5f
                val e = it.energy ?: 0.5f
                val majorBonus = if (it.internalScaleFamily in setOf(ScaleFamily.MAJOR, ScaleFamily.ADONAI_MALACH, ScaleFamily.RAST)) 0.5f else 0f
                bright * 1.3f + e * 0.8f + majorBonus
            }
            MoodType.FOCUS -> tracks.sortedByDescending {
                val instrBonus = 1f - (it.vocalRatio ?: 0.5f)
                val moderateEnergy = 1f - abs((it.energy ?: 0.5f) - 0.42f) * 2f
                instrBonus * 1.4f + moderateEnergy
            }
        }.take(20)
    }
}

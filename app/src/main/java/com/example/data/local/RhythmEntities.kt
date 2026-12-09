package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "track_analysis")
data class TrackAnalysisEntity(
    @PrimaryKey val trackId: Long,
    val bpm: Float,
    val energy: Float,
    val toneColorBrightness: Float,
    val vocalRatio: Float,
    val loudnessDb: Float,
    val scaleRoot: Int,
    val scaleFamilyName: String,
    val scaleConfidence: Float,
    val detectedTagsCsv: String,
    val analyzedAt: Long
)

@Entity(tableName = "track_behavior")
data class TrackBehaviorEntity(
    @PrimaryKey val trackId: Long,
    val isLiked: Boolean = false,
    val isDisliked: Boolean = false,
    val playCount: Int = 0,
    val skipCount: Int = 0,
    val lastPlayedAt: Long = 0L,
    val userTagsCsv: String = ""
)

@Entity(tableName = "artist_prefs")
data class ArtistPrefEntity(
    @PrimaryKey val artistName: String,
    val rating: Int = 0,
    val customTagsCsv: String = ""
)

@Entity(tableName = "tag_overrides")
data class TagOverrideEntity(
    @PrimaryKey val trackId: Long,
    val cleanTitle: String,
    val cleanArtist: String,
    val cleanAlbum: String,
    val isLive: Boolean,
    val isCoverOrRemix: Boolean,
    val updatedAt: Long
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val isAutoLiked: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "playlist_tracks",
    primaryKeys = ["playlistId", "trackId"]
)
data class PlaylistTrackEntity(
    val playlistId: Long,
    val trackId: Long,
    val position: Int
)

@Entity(tableName = "track_lyrics")
data class LyricsEntity(
    @PrimaryKey val trackId: Long,
    val rawContent: String,
    val isSyncedLrc: Boolean,
    val updatedAt: Long
)

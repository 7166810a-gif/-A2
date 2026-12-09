package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface RhythmDao {
    @Query("SELECT * FROM track_analysis")
    fun observeAllAnalysis(): Flow<List<TrackAnalysisEntity>>

    @Query("SELECT * FROM track_analysis")
    suspend fun getAllAnalysisOnce(): List<TrackAnalysisEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAnalysis(entity: TrackAnalysisEntity)

    @Query("SELECT * FROM track_behavior")
    fun observeAllBehavior(): Flow<List<TrackBehaviorEntity>>

    @Query("SELECT * FROM track_behavior WHERE trackId = :trackId")
    suspend fun getBehavior(trackId: Long): TrackBehaviorEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBehavior(entity: TrackBehaviorEntity)

    @Query("SELECT * FROM artist_prefs")
    fun observeArtistPrefs(): Flow<List<ArtistPrefEntity>>

    @Query("SELECT * FROM artist_prefs WHERE artistName = :artistName")
    suspend fun getArtistPref(artistName: String): ArtistPrefEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertArtistPref(entity: ArtistPrefEntity)

    @Query("SELECT * FROM tag_overrides")
    fun observeTagOverrides(): Flow<List<TagOverrideEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTagOverride(entity: TagOverrideEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTagOverrides(entities: List<TagOverrideEntity>)

    @Query("SELECT * FROM playlists ORDER BY isAutoLiked DESC, createdAt DESC")
    fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(entity: PlaylistEntity): Long

    @Query("DELETE FROM playlists WHERE id = :playlistId AND isAutoLiked = 0")
    suspend fun deletePlaylist(playlistId: Long)

    @Query("SELECT * FROM playlist_tracks ORDER BY position ASC")
    fun observeAllPlaylistTracks(): Flow<List<PlaylistTrackEntity>>

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun getNextPlaylistPosition(playlistId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addTrackToPlaylist(entry: PlaylistTrackEntity)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId AND trackId = :trackId")
    suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: Long)

    @Query("SELECT * FROM track_lyrics")
    fun observeAllLyrics(): Flow<List<LyricsEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLyrics(entity: LyricsEntity)
}

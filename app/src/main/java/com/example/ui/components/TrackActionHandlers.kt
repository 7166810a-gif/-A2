package com.example.ui.components

import com.example.data.model.Track

data class TrackActionHandlers(
    val onPlayTrack: (Track, List<Track>) -> Unit,
    val onPlayNext: (Track) -> Unit,
    val onAddToQueue: (Track) -> Unit,
    val onToggleLike: (Track) -> Unit,
    val onAddToPlaylist: (Track) -> Unit,
    val onRateArtistAndTags: (Track) -> Unit,
    val onEditTags: (Track) -> Unit,
    val onImportLyrics: (Track) -> Unit,
    val onToggleDislike: (Track) -> Unit = {},
    val onInspectAudio: (Track) -> Unit = {}
)

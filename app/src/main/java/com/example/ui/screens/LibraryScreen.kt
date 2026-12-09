package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AlbumSummary
import com.example.data.model.ArtistProfile
import com.example.data.model.FolderNode
import com.example.data.model.Playlist
import com.example.data.model.Track
import com.example.ui.components.ArtworkImage
import com.example.ui.components.ArtistRatingAndTagsDialog
import com.example.ui.components.TrackActionHandlers

enum class LibraryTab(val titleHe: String) {
    SONGS("שירים"),
    ARTISTS("אמנים"),
    ALBUMS("אלבומים"),
    FOLDERS("תיקיות"),
    PLAYLISTS("פלייליסטים")
}

sealed interface LibraryDetail {
    data class Artist(val name: String) : LibraryDetail
    data class Album(val name: String) : LibraryDetail
    data class Folder(val path: String) : LibraryDetail
    data class PlaylistDetail(val id: Long) : LibraryDetail
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LibraryScreen(
    tracks: List<Track>,
    artists: List<ArtistProfile>,
    albums: List<AlbumSummary>,
    folders: List<FolderNode>,
    playlists: List<Playlist>,
    currentPlayingTrackId: Long?,
    activeDetail: LibraryDetail?,
    onSetActiveDetail: (LibraryDetail?) -> Unit,
    handlers: TrackActionHandlers,
    onPlayAll: (List<Track>) -> Unit,
    onShuffleAll: (List<Track>) -> Unit,
    onRateArtist: (String, Int) -> Unit,
    onUpdateArtistTags: (String, List<String>) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onRemoveFromPlaylist: (Long, Track) -> Unit,
    onExportPlaylistM3u: (Playlist) -> Unit,
    onExportPlaylistJson: (Playlist) -> Unit,
    onImportPlaylist: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var sortMode by remember { mutableIntStateOf(0) } // 0=added, 1=title, 2=bpm
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }

    if (activeDetail != null) {
        BackHandler { onSetActiveDetail(null) }
        when (activeDetail) {
            is LibraryDetail.Artist -> {
                val artist = artists.firstOrNull { it.name == activeDetail.name }
                if (artist == null) {
                    onSetActiveDetail(null)
                } else {
                    var showRateDialog by remember { mutableStateOf(false) }
                    DetailContainer(
                        title = artist.name,
                        subtitle = "${artist.tracks.size} שירים · ${artist.totalPlays} השמעות",
                        onBack = { onSetActiveDetail(null) },
                        onPlayAll = { onPlayAll(artist.tracks) },
                        onShuffle = { onShuffleAll(artist.tracks) },
                        extraHeaderContent = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(onClick = { showRateDialog = true }) {
                                    Icon(Icons.Filled.Star, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (artist.rating > 0) "דירוג: ${artist.rating}/5" else "דרג והוסף סגנון")
                                }
                            }
                            if (artist.styleTags.isNotEmpty()) {
                                Spacer(Modifier.height(8.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    artist.styleTags.forEach { tag ->
                                        AssistChip(onClick = { showRateDialog = true }, label = { Text(tag) })
                                    }
                                }
                            }
                            if (showRateDialog) {
                                ArtistRatingAndTagsDialog(
                                    artistName = artist.name,
                                    initialRating = artist.rating,
                                    initialTags = artist.styleTags,
                                    onDismiss = { showRateDialog = false },
                                    onSave = { rating, tags ->
                                        onRateArtist(artist.name, rating)
                                        onUpdateArtistTags(artist.name, tags)
                                    }
                                )
                            }
                        },
                        tracks = artist.tracks,
                        currentPlayingTrackId = currentPlayingTrackId,
                        handlers = handlers,
                        modifier = modifier
                    )
                }
            }

            is LibraryDetail.Album -> {
                val album = albums.firstOrNull { it.name == activeDetail.name }
                if (album == null) {
                    onSetActiveDetail(null)
                } else {
                    DetailContainer(
                        title = album.name,
                        subtitle = "${album.primaryArtist} · ${album.tracks.size} שירים",
                        onBack = { onSetActiveDetail(null) },
                        onPlayAll = { onPlayAll(album.tracks) },
                        onShuffle = { onShuffleAll(album.tracks) },
                        tracks = album.tracks,
                        currentPlayingTrackId = currentPlayingTrackId,
                        handlers = handlers,
                        modifier = modifier
                    )
                }
            }

            is LibraryDetail.Folder -> {
                val folder = folders.firstOrNull { it.path == activeDetail.path }
                if (folder == null) {
                    onSetActiveDetail(null)
                } else {
                    DetailContainer(
                        title = folder.name,
                        subtitle = "${folder.path} · ${folder.tracks.size} שירים",
                        onBack = { onSetActiveDetail(null) },
                        onPlayAll = { onPlayAll(folder.tracks) },
                        onShuffle = { onShuffleAll(folder.tracks) },
                        tracks = folder.tracks,
                        currentPlayingTrackId = currentPlayingTrackId,
                        handlers = handlers,
                        modifier = modifier
                    )
                }
            }

            is LibraryDetail.PlaylistDetail -> {
                val playlist = playlists.firstOrNull { it.id == activeDetail.id }
                if (playlist == null) {
                    onSetActiveDetail(null)
                } else {
                    DetailContainer(
                        title = playlist.name,
                        subtitle = if (playlist.isAutoLiked) {
                            "פלייליסט אוטומטי · ${playlist.tracks.size} שירים"
                        } else {
                            "${playlist.tracks.size} שירים"
                        },
                        onBack = { onSetActiveDetail(null) },
                        onPlayAll = { onPlayAll(playlist.tracks) },
                        onShuffle = { onShuffleAll(playlist.tracks) },
                        extraHeaderContent = {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { onExportPlaylistM3u(playlist) }) {
                                    Icon(Icons.Filled.Download, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("ייצא M3U")
                                }
                                OutlinedButton(onClick = { onExportPlaylistJson(playlist) }) {
                                    Icon(Icons.Filled.Download, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("ייצא JSON")
                                }
                                if (!playlist.isAutoLiked) {
                                    IconButton(onClick = {
                                        onDeletePlaylist(playlist.id)
                                        onSetActiveDetail(null)
                                    }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "מחק פלייליסט")
                                    }
                                }
                            }
                        },
                        tracks = playlist.tracks,
                        currentPlayingTrackId = currentPlayingTrackId,
                        handlers = handlers,
                        extraTrackMenuLabel = "הסר מהפלייליסט",
                        onExtraTrackMenu = { track -> onRemoveFromPlaylist(playlist.id, track) },
                        modifier = modifier
                    )
                }
            }
        }
        return
    }

    Column(modifier = modifier.fillMaxSize()) {
        ScrollableTabRow(
            selectedTabIndex = selectedTab,
            edgePadding = 12.dp
        ) {
            LibraryTab.entries.forEachIndexed { idx, tab ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(tab.titleHe) },
                    modifier = Modifier.testTag("library_tab_${tab.name.lowercase()}")
                )
            }
        }

        when (LibraryTab.entries[selectedTab]) {
            LibraryTab.SONGS -> {
                val sorted = remember(tracks, sortMode) {
                    when (sortMode) {
                        1 -> tracks.sortedBy { it.title }
                        2 -> tracks.sortedByDescending { it.bpm ?: 0f }
                        else -> tracks
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${sorted.size} שירים", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AssistChip(
                            onClick = { sortMode = (sortMode + 1) % 3 },
                            label = {
                                Text(
                                    when (sortMode) {
                                        1 -> "מיון: א-ת"
                                        2 -> "מיון: קצב BPM"
                                        else -> "מיון: אחרונים"
                                    }
                                )
                            }
                        )
                        AssistChip(
                            onClick = { onShuffleAll(sorted) },
                            leadingIcon = { Icon(Icons.Filled.Shuffle, null, modifier = Modifier.size(16.dp)) },
                            label = { Text("ערבב") }
                        )
                    }
                }
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 110.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(sorted, key = { it.id }) { track ->
                        TrackRowFromHandlers(
                            track = track,
                            contextList = sorted,
                            isPlaying = track.id == currentPlayingTrackId,
                            handlers = handlers
                        )
                    }
                }
            }

            LibraryTab.ARTISTS -> {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 110.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(artists, key = { it.name }) { artist ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSetActiveDetail(LibraryDetail.Artist(artist.name)) }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ArtworkImage(
                                    albumId = artist.tracks.firstOrNull { it.albumId > 0L }?.albumId ?: 0L,
                                    contentDescription = artist.name,
                                    modifier = Modifier.size(54.dp),
                                    cornerRadius = 27.dp
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        artist.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        "${artist.tracks.size} שירים · ${artist.totalPlays} השמעות",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (artist.styleTags.isNotEmpty()) {
                                        Text(
                                            artist.styleTags.take(3).joinToString(" · "),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                if (artist.rating > 0) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Filled.Star,
                                            null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text("${artist.rating}", style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            LibraryTab.ALBUMS -> {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(150.dp),
                    contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 110.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(albums, key = { it.name }) { album ->
                        Column(
                            modifier = Modifier.clickable { onSetActiveDetail(LibraryDetail.Album(album.name)) }
                        ) {
                            ArtworkImage(
                                albumId = album.albumId,
                                contentDescription = album.name,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(145.dp),
                                cornerRadius = 16.dp
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                album.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "${album.primaryArtist} · ${album.tracks.size}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            LibraryTab.FOLDERS -> {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 110.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(folders, key = { it.path }) { folder ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSetActiveDetail(LibraryDetail.Folder(folder.path)) }
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Folder,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(34.dp)
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        folder.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        folder.path,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    "${folder.tracks.size} שירים",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            LibraryTab.PLAYLISTS -> {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 110.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { showCreatePlaylistDialog = true },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Add, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("פלייליסט חדש")
                            }
                            OutlinedButton(
                                onClick = onImportPlaylist,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.UploadFile, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("ייבוא M3U / JSON")
                            }
                        }
                    }
                    items(playlists, key = { it.id }) { pl ->
                        Surface(
                            color = if (pl.isAutoLiked) {
                                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSetActiveDetail(LibraryDetail.PlaylistDetail(pl.id)) }
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (pl.isAutoLiked) {
                                    Icon(
                                        Icons.Filled.Favorite,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(36.dp)
                                    )
                                } else {
                                    ArtworkImage(
                                        albumId = pl.tracks.firstOrNull { it.albumId > 0L }?.albumId ?: 0L,
                                        contentDescription = pl.name,
                                        modifier = Modifier.size(48.dp),
                                        cornerRadius = 10.dp
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        pl.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        if (pl.isAutoLiked) "פלייליסט אוטומטי · ${pl.tracks.size} שירים" else "${pl.tracks.size} שירים",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { onPlayAll(pl.tracks) }) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = "נגן פלייליסט")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreatePlaylistDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreatePlaylistDialog = false },
            title = { Text("יצירת פלייליסט חדש") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("שם הפלייליסט") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isNotBlank()) onCreatePlaylist(name)
                        showCreatePlaylistDialog = false
                    },
                    enabled = name.isNotBlank()
                ) { Text("צור") }
            },
            dismissButton = {
                TextButton(onClick = { showCreatePlaylistDialog = false }) { Text("ביטול") }
            }
        )
    }
}

@Composable
private fun DetailContainer(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    tracks: List<Track>,
    currentPlayingTrackId: Long?,
    handlers: TrackActionHandlers,
    modifier: Modifier = Modifier,
    extraHeaderContent: (@Composable () -> Unit)? = null,
    extraTrackMenuLabel: String? = null,
    onExtraTrackMenu: ((Track) -> Unit)? = null
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 110.dp)
    ) {
        item {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "חזרה")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text(
                            subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = onPlayAll, enabled = tracks.isNotEmpty()) {
                        Icon(Icons.Filled.PlayArrow, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("נגן הכל")
                    }
                    OutlinedButton(onClick = onShuffle, enabled = tracks.isNotEmpty()) {
                        Icon(Icons.Filled.Shuffle, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("אקראי")
                    }
                }
                if (extraHeaderContent != null) {
                    Spacer(Modifier.height(10.dp))
                    extraHeaderContent()
                }
            }
        }

        items(tracks, key = { it.id }) { track ->
            TrackRowFromHandlers(
                track = track,
                contextList = tracks,
                isPlaying = track.id == currentPlayingTrackId,
                handlers = handlers,
                extraMenuActionLabel = extraTrackMenuLabel,
                onExtraMenuAction = onExtraTrackMenu?.let { cb -> { cb(track) } }
            )
        }
    }
}

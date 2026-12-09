package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.Playlist
import com.example.data.model.Track
import com.example.ui.components.AddToPlaylistDialog
import com.example.ui.components.ArtistRatingAndTagsDialog
import com.example.ui.components.ManualTagEditDialog
import com.example.ui.components.MiniPlayerBar
import com.example.ui.components.TrackActionHandlers
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.CrashDiagnosticsScreen
import com.example.ui.screens.EqualizerScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LibraryDetail
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.NowPlayingScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TagFixerScreen
import com.example.ui.screens.TasteInsightsScreen
import com.example.ui.theme.RhythmTheme
import com.example.viewmodel.RhythmViewModel

enum class MainDestination(
    val labelHe: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("בית", Icons.Filled.Home, Icons.Outlined.Home),
    SEARCH("חיפוש", Icons.Filled.Search, Icons.Outlined.Search),
    LIBRARY("ספרייה", Icons.Filled.LibraryMusic, Icons.Outlined.LibraryMusic),
    SETTINGS("הגדרות", Icons.Filled.Settings, Icons.Outlined.Settings)
}

enum class OverlayScreen {
    NONE, NOW_PLAYING, EQUALIZER, TAG_FIXER, CRASH_DIAGNOSTICS, ABOUT, TASTE_INSIGHTS
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: RhythmViewModel = viewModel()
            RhythmAppRoot(viewModel = viewModel)
        }
    }
}

@Composable
fun RhythmAppRoot(viewModel: RhythmViewModel) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val tracks by viewModel.visibleTracks.collectAsStateWithLifecycle()
    val duplicateCount by viewModel.duplicateCount.collectAsStateWithLifecycle()
    val artists by viewModel.artistProfiles.collectAsStateWithLifecycle()
    val albums by viewModel.albums.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val homeRecommendations by viewModel.homeRecommendations.collectAsStateWithLifecycle()
    val selectedMood by viewModel.selectedMood.collectAsStateWithLifecycle()
    val moodTracks by viewModel.moodTracks.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
    val tagProposals by viewModel.tagProposals.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val analysisProgress by viewModel.analysisProgress.collectAsStateWithLifecycle()
    val crashRecords by viewModel.crashRecords.collectAsStateWithLifecycle()

    val audioPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = result[audioPermission] == true ||
            ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED
        hasAudioPermission = granted
        if (granted) {
            viewModel.scanLibrary()
        }
    }

    LaunchedEffect(hasAudioPermission) {
        if (hasAudioPermission) {
            viewModel.scanLibrary()
        }
    }

    // File pickers
    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        viewModel.importAudioUris(uris)
    }

    var pendingLyricsTrack by remember { mutableStateOf<Track?>(null) }
    val lyricsPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val track = pendingLyricsTrack
        if (uri != null && track != null) {
            viewModel.importLyricsForTrack(track.id, uri)
        }
        pendingLyricsTrack = null
    }

    val importPlaylistLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importPlaylistFromUri(uri)
        }
    }

    var pendingExportPlaylist by remember { mutableStateOf<Pair<Playlist, Boolean>?>(null) }
    val exportM3uLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("audio/x-mpegurl")
    ) { uri ->
        val pair = pendingExportPlaylist
        if (uri != null && pair != null) {
            viewModel.exportPlaylistToUri(pair.first, uri, asJson = false)
        }
        pendingExportPlaylist = null
    }
    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val pair = pendingExportPlaylist
        if (uri != null && pair != null) {
            viewModel.exportPlaylistToUri(pair.first, uri, asJson = true)
        }
        pendingExportPlaylist = null
    }

    // Navigation & Overlay states
    var currentDest by rememberSaveable { mutableStateOf(MainDestination.HOME) }
    var activeOverlay by rememberSaveable { mutableStateOf(OverlayScreen.NONE) }
    var libraryDetail by remember { mutableStateOf<LibraryDetail?>(null) }

    // Global context menu dialogs
    var dialogAddToPlaylistTrack by remember { mutableStateOf<Track?>(null) }
    var dialogRateArtistTrack by remember { mutableStateOf<Track?>(null) }
    var dialogEditTagsTrack by remember { mutableStateOf<Track?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        viewModel.snackbarMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val trackHandlers = remember(viewModel) {
        TrackActionHandlers(
            onPlayTrack = { track, list -> viewModel.playTrack(track, list) },
            onPlayNext = { track -> viewModel.playbackManager.playNext(track) },
            onAddToQueue = { track -> viewModel.playbackManager.addToQueue(track) },
            onToggleLike = { track -> viewModel.toggleLike(track) },
            onAddToPlaylist = { track -> dialogAddToPlaylistTrack = track },
            onRateArtistAndTags = { track -> dialogRateArtistTrack = track },
            onEditTags = { track -> dialogEditTagsTrack = track },
            onImportLyrics = { track ->
                pendingLyricsTrack = track
                lyricsPickerLauncher.launch(arrayOf("text/*", "application/octet-stream", "*/*"))
            }
        )
    }

    RhythmTheme(darkTheme = settings.darkTheme) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWideScreen = maxWidth >= 680.dp

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (!isWideScreen && activeOverlay == OverlayScreen.NONE) {
                        Column(modifier = Modifier.navigationBarsPadding()) {
                            val curTrack = playbackState.currentTrack
                            if (curTrack != null) {
                                val dur = playbackState.durationMs.coerceAtLeast(1L)
                                MiniPlayerBar(
                                    track = curTrack,
                                    isPlaying = playbackState.isPlaying,
                                    progressFraction = (playbackState.positionMs.toFloat() / dur.toFloat()),
                                    onOpenNowPlaying = { activeOverlay = OverlayScreen.NOW_PLAYING },
                                    onTogglePlayPause = { viewModel.playbackManager.togglePlayPause() },
                                    onNext = { viewModel.playbackManager.next(userInitiated = true) },
                                    onPrevious = { viewModel.playbackManager.previous() }
                                )
                            }
                            NavigationBar {
                                MainDestination.entries.forEach { dest ->
                                    val selected = currentDest == dest
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = {
                                            currentDest = dest
                                            if (dest != MainDestination.LIBRARY) libraryDetail = null
                                        },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = dest.labelHe
                                            )
                                        },
                                        label = { Text(dest.labelHe) },
                                        modifier = Modifier.testTag("nav_${dest.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (isWideScreen && activeOverlay == OverlayScreen.NONE) {
                        NavigationRail(modifier = Modifier.fillMaxHeight()) {
                            MainDestination.entries.forEach { dest ->
                                val selected = currentDest == dest
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = {
                                        currentDest = dest
                                        if (dest != MainDestination.LIBRARY) libraryDetail = null
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.labelHe
                                        )
                                    },
                                    label = { Text(dest.labelHe) },
                                    modifier = Modifier.testTag("rail_${dest.name.lowercase()}")
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        val contentModifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = if (isWideScreen) 1040.dp else 600.dp)
                            .align(Alignment.TopCenter)

                        when (currentDest) {
                            MainDestination.HOME -> HomeScreen(
                                hasAudioPermission = hasAudioPermission,
                                tracks = tracks,
                                recommendations = homeRecommendations,
                                visibleShelves = settings.visibleHomeShelves,
                                selectedMood = selectedMood,
                                moodTracks = moodTracks,
                                currentPlayingTrackId = playbackState.currentTrack?.id,
                                analysisProgress = analysisProgress,
                                pendingTagFixesCount = tagProposals.size,
                                handlers = trackHandlers,
                                onRequestAudioPermission = {
                                    val perms = buildList {
                                        add(audioPermission)
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            add(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                    }.toTypedArray()
                                    permissionLauncher.launch(perms)
                                },
                                onImportAudioFiles = { audioPickerLauncher.launch(arrayOf("audio/*")) },
                                onSelectMood = { viewModel.selectMood(it) },
                                onPlayMix = { mixTracks -> viewModel.playAll(mixTracks) },
                                onShuffleAll = { viewModel.playShuffled(tracks) },
                                onOpenAlbum = { album ->
                                    libraryDetail = LibraryDetail.Album(album.name)
                                    currentDest = MainDestination.LIBRARY
                                },
                                onOpenArtist = { artist ->
                                    libraryDetail = LibraryDetail.Artist(artist.name)
                                    currentDest = MainDestination.LIBRARY
                                },
                                onOpenTagFixer = { activeOverlay = OverlayScreen.TAG_FIXER },
                                onOpenEqualizer = { activeOverlay = OverlayScreen.EQUALIZER },
                                onRescan = { viewModel.scanLibrary() },
                                modifier = contentModifier
                            )

                            MainDestination.SEARCH -> SearchScreen(
                                query = searchQuery,
                                results = searchResults,
                                currentPlayingTrackId = playbackState.currentTrack?.id,
                                handlers = trackHandlers,
                                onQueryChange = { viewModel.updateSearchQuery(it) },
                                modifier = contentModifier
                            )

                            MainDestination.LIBRARY -> LibraryScreen(
                                tracks = tracks,
                                artists = artists,
                                albums = albums,
                                folders = folders,
                                playlists = playlists,
                                currentPlayingTrackId = playbackState.currentTrack?.id,
                                activeDetail = libraryDetail,
                                onSetActiveDetail = { libraryDetail = it },
                                handlers = trackHandlers,
                                onPlayAll = { viewModel.playAll(it) },
                                onShuffleAll = { viewModel.playShuffled(it) },
                                onRateArtist = { name, rating -> viewModel.rateArtist(name, rating) },
                                onUpdateArtistTags = { name, tags -> viewModel.updateArtistTags(name, tags) },
                                onCreatePlaylist = { name -> viewModel.createPlaylist(name) },
                                onDeletePlaylist = { id -> viewModel.deletePlaylist(id) },
                                onRemoveFromPlaylist = { plId, track -> viewModel.removeTrackFromPlaylist(plId, track) },
                                onExportPlaylistM3u = { pl ->
                                    pendingExportPlaylist = pl to false
                                    exportM3uLauncher.launch("${pl.name}.m3u8")
                                },
                                onExportPlaylistJson = { pl ->
                                    pendingExportPlaylist = pl to true
                                    exportJsonLauncher.launch("${pl.name}.json")
                                },
                                onImportPlaylist = {
                                    importPlaylistLauncher.launch(arrayOf("*/*"))
                                },
                                modifier = contentModifier
                            )

                            MainDestination.SETTINGS -> SettingsScreen(
                                settings = settings,
                                pendingTagFixesCount = tagProposals.size,
                                duplicateCount = duplicateCount,
                                crashCount = crashRecords.size,
                                onToggleHomeShelf = { shelf, visible -> viewModel.toggleHomeShelf(shelf, visible) },
                                onSetVolumeNormalization = { viewModel.setVolumeNormalization(it) },
                                onSetPauseAtZeroVolume = { viewModel.setPauseAtZeroVolume(it) },
                                onSetShowSeekButtons = { viewModel.setShowSeekButtons(it) },
                                onSetWriteTagsToFiles = { viewModel.setWriteTagsToFiles(it) },
                                onSetDarkTheme = { viewModel.setDarkTheme(it) },
                                onOpenEqualizer = { activeOverlay = OverlayScreen.EQUALIZER },
                                onOpenTagFixer = { activeOverlay = OverlayScreen.TAG_FIXER },
                                onOpenCrashDiagnostics = { activeOverlay = OverlayScreen.CRASH_DIAGNOSTICS },
                                onOpenTasteInsights = { activeOverlay = OverlayScreen.TASTE_INSIGHTS },
                                onOpenAbout = { activeOverlay = OverlayScreen.ABOUT },
                                onRescanLibrary = { viewModel.scanLibrary() },
                                onImportAudioFiles = { audioPickerLauncher.launch(arrayOf("audio/*")) },
                                modifier = contentModifier
                            )
                        }

                        // MiniPlayer on wide screens
                        if (isWideScreen && activeOverlay == OverlayScreen.NONE) {
                            val curTrack = playbackState.currentTrack
                            if (curTrack != null) {
                                val dur = playbackState.durationMs.coerceAtLeast(1L)
                                MiniPlayerBar(
                                    track = curTrack,
                                    isPlaying = playbackState.isPlaying,
                                    progressFraction = (playbackState.positionMs.toFloat() / dur.toFloat()),
                                    onOpenNowPlaying = { activeOverlay = OverlayScreen.NOW_PLAYING },
                                    onTogglePlayPause = { viewModel.playbackManager.togglePlayPause() },
                                    onNext = { viewModel.playbackManager.next(userInitiated = true) },
                                    onPrevious = { viewModel.playbackManager.previous() },
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .widthIn(max = 640.dp)
                                        .padding(bottom = 8.dp)
                                )
                            }
                        }

                        // Overlay screens
                        androidx.compose.animation.AnimatedVisibility(
                            visible = activeOverlay == OverlayScreen.NOW_PLAYING,
                            enter = slideInVertically { it },
                            exit = slideOutVertically { it }
                        ) {
                            NowPlayingScreen(
                                playbackState = playbackState,
                                showSeekButtons = settings.showSeekButtons,
                                isExpandedWidth = isWideScreen,
                                handlers = trackHandlers,
                                onClose = { activeOverlay = OverlayScreen.NONE },
                                onTogglePlayPause = { viewModel.playbackManager.togglePlayPause() },
                                onNext = { viewModel.playbackManager.next(userInitiated = true) },
                                onPrevious = { viewModel.playbackManager.previous() },
                                onSeekTo = { viewModel.playbackManager.seekTo(it) },
                                onSeekBy = { viewModel.playbackManager.seekBy(it) },
                                onToggleShuffle = { viewModel.playbackManager.toggleShuffle() },
                                onCycleRepeat = { viewModel.playbackManager.cycleRepeat() },
                                onSetPlaybackSpeed = { viewModel.playbackManager.setPlaybackSpeed(it) },
                                onStartSleepTimer = { viewModel.playbackManager.startSleepTimer(it) },
                                onCancelSleepTimer = { viewModel.playbackManager.cancelSleepTimer() },
                                onToggleLike = { viewModel.toggleLike(it) },
                                onMoveQueueItem = { from, to -> viewModel.playbackManager.moveQueueItem(from, to) },
                                onRemoveQueueItem = { idx -> viewModel.playbackManager.removeQueueItem(idx) },
                                onJumpToQueueIndex = { idx -> viewModel.playbackManager.jumpToQueueIndex(idx) },
                                onImportLyricsFile = { track ->
                                    pendingLyricsTrack = track
                                    lyricsPickerLauncher.launch(arrayOf("text/*", "application/octet-stream", "*/*"))
                                },
                                onSavePlainLyrics = { trackId, text -> viewModel.savePlainLyrics(trackId, text) },
                                onOpenEqualizer = { activeOverlay = OverlayScreen.EQUALIZER }
                            )
                        }

                        androidx.compose.animation.AnimatedVisibility(
                            visible = activeOverlay == OverlayScreen.EQUALIZER,
                            enter = slideInVertically { it },
                            exit = slideOutVertically { it }
                        ) {
                            EqualizerScreen(
                                settings = settings,
                                onBack = { activeOverlay = OverlayScreen.NONE },
                                onUpdateEq = { enabled, preset, bands, bass, virt, reverb ->
                                    viewModel.updateEqualizer(enabled, preset, bands, bass, virt, reverb)
                                },
                                onToggleNormalization = { viewModel.setVolumeNormalization(it) }
                            )
                        }

                        androidx.compose.animation.AnimatedVisibility(
                            visible = activeOverlay == OverlayScreen.TAG_FIXER,
                            enter = slideInVertically { it },
                            exit = slideOutVertically { it }
                        ) {
                            TagFixerScreen(
                                proposals = tagProposals,
                                writeTagsToFiles = settings.writeTagsToFiles,
                                onBack = { activeOverlay = OverlayScreen.NONE },
                                onApplySelected = { viewModel.applyTagProposals(it) }
                            )
                        }

                        androidx.compose.animation.AnimatedVisibility(
                            visible = activeOverlay == OverlayScreen.CRASH_DIAGNOSTICS,
                            enter = slideInVertically { it },
                            exit = slideOutVertically { it }
                        ) {
                            CrashDiagnosticsScreen(
                                records = crashRecords,
                                onBack = { activeOverlay = OverlayScreen.NONE },
                                onClearLogs = { viewModel.clearCrashLogs() }
                            )
                        }

                        androidx.compose.animation.AnimatedVisibility(
                            visible = activeOverlay == OverlayScreen.TASTE_INSIGHTS,
                            enter = slideInVertically { it },
                            exit = slideOutVertically { it }
                        ) {
                            TasteInsightsScreen(
                                tracks = tracks,
                                artists = artists,
                                recommendations = homeRecommendations,
                                onBack = { activeOverlay = OverlayScreen.NONE }
                            )
                        }

                        androidx.compose.animation.AnimatedVisibility(
                            visible = activeOverlay == OverlayScreen.ABOUT,
                            enter = slideInVertically { it },
                            exit = slideOutVertically { it }
                        ) {
                            AboutScreen(
                                onBack = { activeOverlay = OverlayScreen.NONE }
                            )
                        }
                    }
                }
            }
        }

        // Global Dialogs
        dialogAddToPlaylistTrack?.let { track ->
            AddToPlaylistDialog(
                track = track,
                playlists = playlists,
                onDismiss = { dialogAddToPlaylistTrack = null },
                onSelectPlaylist = { plId -> viewModel.addTrackToPlaylist(plId, track) },
                onCreatePlaylist = { name -> viewModel.createPlaylist(name, track) }
            )
        }

        dialogRateArtistTrack?.let { track ->
            val primaryArtist = track.splitArtists.firstOrNull() ?: track.artist
            val profile = artists.firstOrNull { it.name == primaryArtist }
            ArtistRatingAndTagsDialog(
                artistName = primaryArtist,
                initialRating = profile?.rating ?: 0,
                initialTags = (profile?.styleTags ?: track.allStyleTags).distinct(),
                onDismiss = { dialogRateArtistTrack = null },
                onSave = { rating, tags ->
                    viewModel.rateArtist(primaryArtist, rating)
                    viewModel.updateArtistTags(primaryArtist, tags)
                    viewModel.updateTrackTags(track.id, tags)
                }
            )
        }

        dialogEditTagsTrack?.let { track ->
            ManualTagEditDialog(
                track = track,
                onDismiss = { dialogEditTagsTrack = null },
                onSave = { title, artist, album, isLive ->
                    viewModel.editTrackTagsManually(track, title, artist, album, isLive)
                }
            )
        }
    }
}

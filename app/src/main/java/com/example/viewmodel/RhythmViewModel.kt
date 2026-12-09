package com.example.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.AudioAnalyzer
import com.example.audio.Id3TagWriter
import com.example.audio.LrcParser
import com.example.audio.PlaylistSerializer
import com.example.audio.TagFixer
import com.example.crash.CrashRecord
import com.example.crash.CrashReporter
import com.example.data.MediaLibraryScanner
import com.example.data.ScannedAudioFile
import com.example.data.local.ArtistPrefEntity
import com.example.data.local.LyricsEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistTrackEntity
import com.example.data.local.RhythmDatabase
import com.example.data.local.SettingsRepository
import com.example.data.local.TagOverrideEntity
import com.example.data.local.TrackAnalysisEntity
import com.example.data.local.TrackBehaviorEntity
import com.example.data.model.AlbumSummary
import com.example.data.model.AppSettings
import com.example.data.model.ArtistProfile
import com.example.data.model.FolderNode
import com.example.data.model.HomeShelfType
import com.example.data.model.MoodType
import com.example.data.model.Playlist
import com.example.data.model.ScaleFamily
import com.example.data.model.SearchResultItem
import com.example.data.model.TagFixProposal
import com.example.data.model.Track
import com.example.playback.PlaybackManager
import com.example.playback.PlaybackUiState
import com.example.recommendation.HomeRecommendations
import com.example.recommendation.RecommendationEngine
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AnalysisProgress(
    val isRunning: Boolean = false,
    val analyzedCount: Int = 0,
    val totalCount: Int = 0
)

class RhythmViewModel(application: Application) : AndroidViewModel(application) {

    private val context = application.applicationContext
    private val dao = RhythmDatabase.getInstance(context).rhythmDao()
    private val settingsRepo = SettingsRepository(context)
    private val audioAnalyzer = AudioAnalyzer(context)

    private val scannedFiles = MutableStateFlow<List<ScannedAudioFile>>(emptyList())
    private val pickedAudioFiles = MutableStateFlow<List<ScannedAudioFile>>(emptyList())

    private val _selectedMood = MutableStateFlow(MoodType.UPBEAT)
    val selectedMood: StateFlow<MoodType> = _selectedMood.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _analysisProgress = MutableStateFlow(AnalysisProgress())
    val analysisProgress: StateFlow<AnalysisProgress> = _analysisProgress.asStateFlow()

    private val _snackbarMessage = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarMessage = _snackbarMessage.asSharedFlow()

    private var analysisJob: Job? = null

    val crashRecords: StateFlow<List<CrashRecord>> = CrashReporter.records

    val settings: StateFlow<AppSettings> = settingsRepo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    val playbackManager = PlaybackManager(
        context = context,
        scope = viewModelScope,
        onTrackPlayed = { track -> recordPlay(track.id) },
        onTrackSkipped = { track -> recordSkip(track.id) }
    )

    val playbackState: StateFlow<PlaybackUiState> = playbackManager.state

    private val combinedRawTracks: StateFlow<List<Track>> = combine(
        scannedFiles,
        pickedAudioFiles,
        dao.observeAllAnalysis(),
        dao.observeAllBehavior(),
        dao.observeTagOverrides(),
        dao.observeAllLyrics()
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        val media = arr[0] as List<ScannedAudioFile>
        @Suppress("UNCHECKED_CAST")
        val picked = arr[1] as List<ScannedAudioFile>
        @Suppress("UNCHECKED_CAST")
        val analyses = (arr[2] as List<TrackAnalysisEntity>).associateBy { it.trackId }
        @Suppress("UNCHECKED_CAST")
        val behaviors = (arr[3] as List<TrackBehaviorEntity>).associateBy { it.trackId }
        @Suppress("UNCHECKED_CAST")
        val overrides = (arr[4] as List<TagOverrideEntity>).associateBy { it.trackId }
        @Suppress("UNCHECKED_CAST")
        val lyricsMap = (arr[5] as List<LyricsEntity>).associateBy { it.trackId }

        val allRaw = (media + picked).distinctBy { it.contentUri }
        val built = allRaw.map { file ->
            val analysis = analyses[file.id]
            val behavior = behaviors[file.id]
            val override = overrides[file.id]
            val lyricsEntry = lyricsMap[file.id]

            val title = override?.cleanTitle ?: file.rawTitle
            val artist = override?.cleanArtist ?: file.rawArtist.ifBlank { "אמן לא ידוע" }
            val album = override?.cleanAlbum ?: file.album.ifBlank { "ללא אלבום" }
            val isLive = override?.isLive ?: TagFixer.detectIsLive(title, album)
            val (coverRemixDetected, variantLabel) = TagFixer.detectCoverOrRemix(title, album)
            val isCoverOrRemix = override?.isCoverOrRemix ?: coverRemixDetected

            val splitArtists = TagFixer.splitArtists(artist)
            val rawLyrics = lyricsEntry?.rawContent ?: file.companionLrcText
            val isSynced = lyricsEntry?.isSyncedLrc ?: (rawLyrics != null && LrcParser.isSyncedLrc(rawLyrics))

            val scaleFamily = analysis?.scaleFamilyName?.let {
                runCatching { ScaleFamily.valueOf(it) }.getOrNull()
            }
            val detectedTags = analysis?.detectedTagsCsv
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotBlank() }
                ?: emptyList()
            val userTags = behavior?.userTagsCsv
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotBlank() }
                ?: emptyList()

            val dupKey = TagFixer.buildDuplicateKey(title, splitArtists, isLive, isCoverOrRemix, file.durationMs)

            Track(
                id = file.id,
                contentUri = file.contentUri,
                filePath = file.filePath,
                folderPath = file.folderPath,
                folderName = file.folderName,
                title = title,
                rawTitle = file.rawTitle,
                artist = artist,
                rawArtist = file.rawArtist,
                splitArtists = splitArtists,
                album = album,
                albumId = file.albumId,
                durationMs = file.durationMs,
                sizeBytes = file.sizeBytes,
                dateAddedSec = file.dateAddedSec,
                isLive = isLive,
                isCoverOrRemix = isCoverOrRemix,
                variantLabel = if (isLive) "הופעה חיה" else variantLabel,
                bpm = analysis?.bpm,
                energy = analysis?.energy,
                toneColorBrightness = analysis?.toneColorBrightness,
                vocalRatio = analysis?.vocalRatio,
                loudnessDb = analysis?.loudnessDb,
                internalScaleRoot = analysis?.scaleRoot,
                internalScaleFamily = scaleFamily,
                scaleConfidence = analysis?.scaleConfidence,
                detectedStyleTags = detectedTags,
                userStyleTags = userTags,
                isLiked = behavior?.isLiked ?: false,
                isDisliked = behavior?.isDisliked ?: false,
                affinityScore = 50,
                playCount = behavior?.playCount ?: 0,
                skipCount = behavior?.skipCount ?: 0,
                lastPlayedAt = behavior?.lastPlayedAt ?: 0L,
                lyricsText = rawLyrics,
                hasSyncedLyrics = isSynced,
                isAnalyzed = analysis != null,
                duplicateGroupKey = dupKey
            )
        }
        val centroid = RecommendationEngine.computeTasteCentroid(built)
        val withAffinity = built.map { t ->
            val aff = RecommendationEngine.calculateAffinityScore(t, centroid)
            t.copy(affinityScore = aff)
        }
        TagFixer.markDuplicates(withAffinity)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allTracksWithDuplicates: StateFlow<List<Track>> = combinedRawTracks

    val visibleTracks: StateFlow<List<Track>> = combine(
        combinedRawTracks,
        settings
    ) { tracks, setts ->
        playbackManager.updateTrackCatalog(tracks)
        tracks.filter { !it.isDuplicateHidden && (!setts.hideDislikedFromLibrary || !it.isDisliked) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val duplicateCount: StateFlow<Int> = combinedRawTracks
        .combine(MutableStateFlow(Unit)) { tracks, _ -> tracks.count { it.isDuplicateHidden } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val artistProfiles: StateFlow<List<ArtistProfile>> = combine(
        visibleTracks,
        dao.observeArtistPrefs()
    ) { tracks, prefs ->
        val prefMap = prefs.associateBy { it.artistName }
        // Multi-artist splitting: each track appears under every split artist!
        val grouped = mutableMapOf<String, MutableList<Track>>()
        for (track in tracks) {
            for (artistName in track.splitArtists) {
                grouped.getOrPut(artistName) { mutableListOf() }.add(track)
            }
        }
        grouped.map { (name, artistTracks) ->
            val pref = prefMap[name]
            val customTags = pref?.customTagsCsv
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotBlank() }
                ?: emptyList()
            val artTrack = artistTracks.firstOrNull { it.albumId > 0L }
            ArtistProfile(
                name = name,
                tracks = artistTracks,
                rating = pref?.rating ?: 0,
                styleTags = (customTags + artistTracks.flatMap { it.allStyleTags }).distinct(),
                totalPlays = artistTracks.sumOf { it.playCount },
                totalLikes = artistTracks.count { it.isLiked },
                artworkUri = artTrack?.let { "content://media/external/audio/albumart/${it.albumId}" }
            )
        }.sortedByDescending { it.totalPlays * 2 + it.totalLikes * 3 + it.tracks.size }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val albums: StateFlow<List<AlbumSummary>> = visibleTracks
        .combine(MutableStateFlow(Unit)) { tracks, _ ->
            tracks.groupBy { it.album }.map { (albumName, albumTracks) ->
                val artTrack = albumTracks.firstOrNull { it.albumId > 0L } ?: albumTracks.first()
                AlbumSummary(
                    name = albumName,
                    primaryArtist = albumTracks.first().splitArtists.firstOrNull() ?: albumTracks.first().artist,
                    tracks = albumTracks,
                    albumId = artTrack.albumId,
                    artworkUri = if (artTrack.albumId > 0L) "content://media/external/audio/albumart/${artTrack.albumId}" else null,
                    score = albumTracks.sumOf { it.playCount + if (it.isLiked) 3 else 0 }.toFloat()
                )
            }.sortedByDescending { it.tracks.size }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val folders: StateFlow<List<FolderNode>> = visibleTracks
        .combine(MutableStateFlow(Unit)) { tracks, _ ->
            tracks.groupBy { it.folderPath }.map { (path, folderTracks) ->
                FolderNode(
                    path = path,
                    name = folderTracks.firstOrNull()?.folderName ?: path,
                    tracks = folderTracks.sortedBy { it.title }
                )
            }.sortedBy { it.name }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playlists: StateFlow<List<Playlist>> = combine(
        visibleTracks,
        dao.observePlaylists(),
        dao.observeAllPlaylistTracks()
    ) { tracks, entities, crossRefs ->
        val trackById = tracks.associateBy { it.id }
        val likedTracks = tracks.filter { it.isLiked }

        val customPlaylists = entities.filter { !it.isAutoLiked }.map { entity ->
            val pTracks = crossRefs
                .filter { it.playlistId == entity.id }
                .sortedBy { it.position }
                .mapNotNull { trackById[it.trackId] }
            Playlist(
                id = entity.id,
                name = entity.name,
                isAutoLiked = false,
                tracks = pTracks,
                createdAt = entity.createdAt
            )
        }

        val likedPlaylist = Playlist(
            id = -1L,
            name = "שירים שאהבתי",
            isAutoLiked = true,
            tracks = likedTracks,
            createdAt = 0L
        )
        listOf(likedPlaylist) + customPlaylists
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val homeRecommendations: StateFlow<HomeRecommendations> = combine(
        visibleTracks,
        artistProfiles,
        settings
    ) { tracks, artists, setts ->
        val vibes = setts.preferredVibesCsv.split(",")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .toSet()
        RecommendationEngine.buildHomeRecommendations(tracks, artists, vibes, setts.preferredBpmCategory)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        HomeRecommendations(emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), null, emptyList())
    )

    val moodTracks: StateFlow<List<Track>> = combine(
        visibleTracks,
        _selectedMood
    ) { tracks, mood ->
        RecommendationEngine.filterByMood(tracks, mood)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val searchResults: StateFlow<List<SearchResultItem>> = combine(
        visibleTracks,
        _searchQuery
    ) { tracks, query ->
        val q = query.trim()
        if (q.isBlank()) {
            tracks.take(25).map { SearchResultItem(it, null) }
        } else {
            val lower = q.lowercase()
            tracks.mapNotNull { track ->
                val titleMatch = track.title.lowercase().contains(lower)
                val artistMatch = track.artist.lowercase().contains(lower) ||
                    track.splitArtists.any { it.lowercase().contains(lower) }
                val albumMatch = track.album.lowercase().contains(lower)
                val tagMatch = track.allStyleTags.any { it.lowercase().contains(lower) }
                val lyricSnippet = track.lyricsText?.let { LrcParser.findMatchingSnippet(it, q) }

                if (titleMatch || artistMatch || albumMatch || tagMatch || lyricSnippet != null) {
                    SearchResultItem(track, lyricSnippet)
                } else null
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val tagProposals: StateFlow<List<TagFixProposal>> = visibleTracks
        .combine(MutableStateFlow(Unit)) { tracks, _ ->
            tracks.mapNotNull { TagFixer.analyzeProposal(it) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        playbackManager.connect()
        viewModelScope.launch {
            ensureAutoLikedPlaylistRow()
        }
    }

    override fun onCleared() {
        playbackManager.disconnect()
        super.onCleared()
    }

    private suspend fun ensureAutoLikedPlaylistRow() {
        val current = dao.observePlaylists().first()
        if (current.none { it.isAutoLiked }) {
            dao.insertPlaylist(PlaylistEntity(name = "שירים שאהבתי", isAutoLiked = true))
        }
    }

    fun scanLibrary() {
        viewModelScope.launch {
            val files = MediaLibraryScanner.scanDeviceAudio(context)
            scannedFiles.value = files
            startBackgroundAnalysis(files + pickedAudioFiles.value)
        }
    }

    fun importAudioUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val added = uris.mapNotNull { uri ->
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
                MediaLibraryScanner.inspectPickedUri(context, uri)
            }
            if (added.isNotEmpty()) {
                pickedAudioFiles.value = (pickedAudioFiles.value + added).distinctBy { it.contentUri }
                startBackgroundAnalysis(scannedFiles.value + pickedAudioFiles.value)
                _snackbarMessage.tryEmit("נוספו ${added.size} קבצי שמע לספרייה")
            }
        }
    }

    private fun startBackgroundAnalysis(files: List<ScannedAudioFile>) {
        if (files.isEmpty()) return
        analysisJob?.cancel()
        val handler = CoroutineExceptionHandler { _, throwable ->
            CrashReporter.recordNonFatal("AnalysisWorker", throwable)
            _analysisProgress.value = _analysisProgress.value.copy(isRunning = false)
        }
        analysisJob = viewModelScope.launch(Dispatchers.Default + handler) {
            val existingIds = dao.getAllAnalysisOnce().map { it.trackId }.toSet()
            val pending = files.filter { it.id !in existingIds }
            val total = files.size
            var done = total - pending.size

            if (pending.isEmpty()) {
                _analysisProgress.value = AnalysisProgress(false, total, total)
                return@launch
            }

            _analysisProgress.value = AnalysisProgress(true, done, total)
            for (file in pending) {
                val res = audioAnalyzer.analyzeTrack(
                    contentUri = file.contentUri,
                    title = file.rawTitle,
                    artist = file.rawArtist,
                    durationMs = file.durationMs
                )
                dao.upsertAnalysis(
                    TrackAnalysisEntity(
                        trackId = file.id,
                        bpm = res.bpm,
                        energy = res.energy,
                        toneColorBrightness = res.toneColorBrightness,
                        vocalRatio = res.vocalRatio,
                        loudnessDb = res.loudnessDb,
                        scaleRoot = res.scaleEstimate.rootPitchClass,
                        scaleFamilyName = res.scaleEstimate.family.name,
                        scaleConfidence = res.scaleEstimate.confidence,
                        detectedTagsCsv = res.detectedStyleTags.joinToString(","),
                        analyzedAt = System.currentTimeMillis()
                    )
                )
                done++
                _analysisProgress.value = AnalysisProgress(true, done, total)
            }
            _analysisProgress.value = AnalysisProgress(false, total, total)
        }
    }

    fun selectMood(mood: MoodType) {
        _selectedMood.value = mood
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun playTrack(track: Track, contextList: List<Track> = visibleTracks.value) {
        val list = if (contextList.any { it.id == track.id }) contextList else listOf(track) + contextList
        val idx = list.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        playbackManager.playTracks(list, idx)
    }

    fun playAll(tracks: List<Track>) {
        if (tracks.isNotEmpty()) playbackManager.playTracks(tracks, 0)
    }

    fun playShuffled(tracks: List<Track>) {
        if (tracks.isNotEmpty()) playbackManager.playTracks(tracks.shuffled(), 0)
    }

    fun toggleLike(track: Track) {
        viewModelScope.launch {
            val current = dao.getBehavior(track.id) ?: TrackBehaviorEntity(trackId = track.id)
            val nextLiked = !current.isLiked
            dao.upsertBehavior(current.copy(isLiked = nextLiked, isDisliked = if (nextLiked) false else current.isDisliked))
            _snackbarMessage.tryEmit(if (nextLiked) "נוסף לשירים שאהבתם" else "הוסר מהאהובים")
        }
    }

    fun toggleDislike(track: Track) {
        viewModelScope.launch {
            val current = dao.getBehavior(track.id) ?: TrackBehaviorEntity(trackId = track.id)
            val nextDisliked = !current.isDisliked
            dao.upsertBehavior(current.copy(isDisliked = nextDisliked, isLiked = if (nextDisliked) false else current.isLiked))
            _snackbarMessage.tryEmit(if (nextDisliked) "סומן כפחות מתאים — יופחת מהמלצות" else "בוטל הסימון כפחות מתאים")
        }
    }

    private fun recordPlay(trackId: Long) {
        viewModelScope.launch {
            val current = dao.getBehavior(trackId) ?: TrackBehaviorEntity(trackId = trackId)
            dao.upsertBehavior(
                current.copy(
                    playCount = current.playCount + 1,
                    lastPlayedAt = System.currentTimeMillis()
                )
            )
        }
    }

    private fun recordSkip(trackId: Long) {
        viewModelScope.launch {
            val current = dao.getBehavior(trackId) ?: TrackBehaviorEntity(trackId = trackId)
            dao.upsertBehavior(current.copy(skipCount = current.skipCount + 1))
        }
    }

    fun rateArtist(artistName: String, rating: Int) {
        viewModelScope.launch {
            val existing = dao.getArtistPref(artistName) ?: ArtistPrefEntity(artistName = artistName)
            dao.upsertArtistPref(existing.copy(rating = rating.coerceIn(0, 5)))
            _snackbarMessage.tryEmit("דירוג נשמר עבור $artistName")
        }
    }

    fun updateArtistTags(artistName: String, tags: List<String>) {
        viewModelScope.launch {
            val existing = dao.getArtistPref(artistName) ?: ArtistPrefEntity(artistName = artistName)
            dao.upsertArtistPref(existing.copy(customTagsCsv = tags.distinct().joinToString(",")))
        }
    }

    fun updateTrackTags(trackId: Long, tags: List<String>) {
        viewModelScope.launch {
            val existing = dao.getBehavior(trackId) ?: TrackBehaviorEntity(trackId = trackId)
            dao.upsertBehavior(existing.copy(userTagsCsv = tags.distinct().joinToString(",")))
        }
    }

    fun createPlaylist(name: String, initialTrack: Track? = null) {
        val clean = name.trim()
        if (clean.isBlank()) return
        viewModelScope.launch {
            val id = dao.insertPlaylist(PlaylistEntity(name = clean, isAutoLiked = false))
            if (initialTrack != null) {
                dao.addTrackToPlaylist(PlaylistTrackEntity(playlistId = id, trackId = initialTrack.id, position = 0))
            }
            _snackbarMessage.tryEmit("נוצר פלייליסט \"$clean\"")
        }
    }

    fun addTrackToPlaylist(playlistId: Long, track: Track) {
        viewModelScope.launch {
            if (playlistId <= 0L) {
                if (!track.isLiked) toggleLike(track)
                return@launch
            }
            val pos = dao.getNextPlaylistPosition(playlistId)
            dao.addTrackToPlaylist(PlaylistTrackEntity(playlistId = playlistId, trackId = track.id, position = pos))
            _snackbarMessage.tryEmit("נוסף לפלייליסט")
        }
    }

    fun removeTrackFromPlaylist(playlistId: Long, track: Track) {
        viewModelScope.launch {
            if (playlistId <= 0L) {
                if (track.isLiked) toggleLike(track)
            } else {
                dao.removeTrackFromPlaylist(playlistId, track.id)
            }
        }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            dao.deletePlaylist(playlistId)
        }
    }

    fun exportPlaylistToUri(playlist: Playlist, uri: Uri, asJson: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val content = if (asJson) {
                PlaylistSerializer.exportToJson(playlist)
            } else {
                PlaylistSerializer.exportToM3u(playlist)
            }
            val ok = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(content.toByteArray(Charsets.UTF_8))
                }
                true
            }.getOrDefault(false)
            _snackbarMessage.tryEmit(if (ok) "הפלייליסט יוצא בהצלחה" else "ייצוא הפלייליסט נכשל")
        }
    }

    fun importPlaylistFromUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val raw = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            }.getOrNull()
            if (raw.isNullOrBlank()) {
                _snackbarMessage.tryEmit("לא ניתן לקרוא את קובץ הפלייליסט")
                return@launch
            }
            val (name, matched) = PlaylistSerializer.importPlaylist(raw, "פלייליסט מיובא", visibleTracks.value)
            val id = dao.insertPlaylist(PlaylistEntity(name = name, isAutoLiked = false))
            matched.forEachIndexed { idx, track ->
                dao.addTrackToPlaylist(PlaylistTrackEntity(playlistId = id, trackId = track.id, position = idx))
            }
            _snackbarMessage.tryEmit("יובא \"$name\" (${matched.size} שירים)")
        }
    }

    fun applyTagProposals(proposals: List<TagFixProposal>) {
        if (proposals.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val writeFiles = settings.value.writeTagsToFiles
            val trackMap = combinedRawTracks.value.associateBy { it.id }
            val entities = proposals.map { p ->
                if (writeFiles) {
                    val track = trackMap[p.trackId]
                    if (track != null) {
                        Id3TagWriter.writeTagsToUri(
                            context = context,
                            uri = Uri.parse(track.contentUri),
                            filePath = track.filePath,
                            title = p.proposedTitle,
                            artist = p.proposedArtist,
                            album = p.proposedAlbum
                        )
                    }
                }
                TagOverrideEntity(
                    trackId = p.trackId,
                    cleanTitle = p.proposedTitle,
                    cleanArtist = p.proposedArtist,
                    cleanAlbum = p.proposedAlbum,
                    isLive = p.isLive,
                    isCoverOrRemix = p.isCoverOrRemix,
                    updatedAt = System.currentTimeMillis()
                )
            }
            dao.upsertTagOverrides(entities)
            _snackbarMessage.tryEmit("תוקנו תגיות עבור ${entities.size} שירים")
        }
    }

    fun editTrackTagsManually(
        track: Track,
        newTitle: String,
        newArtist: String,
        newAlbum: String,
        isLive: Boolean
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val cleanTitle = newTitle.trim().ifBlank { track.title }
            val cleanArtist = newArtist.trim().ifBlank { track.artist }
            val cleanAlbum = newAlbum.trim().ifBlank { track.album }
            if (settings.value.writeTagsToFiles) {
                Id3TagWriter.writeTagsToUri(
                    context = context,
                    uri = Uri.parse(track.contentUri),
                    filePath = track.filePath,
                    title = cleanTitle,
                    artist = cleanArtist,
                    album = cleanAlbum
                )
            }
            dao.upsertTagOverride(
                TagOverrideEntity(
                    trackId = track.id,
                    cleanTitle = cleanTitle,
                    cleanArtist = cleanArtist,
                    cleanAlbum = cleanAlbum,
                    isLive = isLive,
                    isCoverOrRemix = track.isCoverOrRemix,
                    updatedAt = System.currentTimeMillis()
                )
            )
            _snackbarMessage.tryEmit("התגיות עודכנו")
        }
    }

    fun importLyricsForTrack(trackId: Long, uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val raw = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            }.getOrNull()
            if (raw.isNullOrBlank()) {
                _snackbarMessage.tryEmit("קובץ המילים ריק או לא קריא")
                return@launch
            }
            val isSynced = LrcParser.isSyncedLrc(raw)
            dao.upsertLyrics(
                LyricsEntity(
                    trackId = trackId,
                    rawContent = raw,
                    isSyncedLrc = isSynced,
                    updatedAt = System.currentTimeMillis()
                )
            )
            _snackbarMessage.tryEmit(if (isSynced) "נטענו מילים מסונכרנות (LRC)" else "מילות השיר נשמרו")
        }
    }

    fun savePlainLyrics(trackId: Long, text: String) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.upsertLyrics(
                LyricsEntity(
                    trackId = trackId,
                    rawContent = text,
                    isSyncedLrc = LrcParser.isSyncedLrc(text),
                    updatedAt = System.currentTimeMillis()
                )
            )
            _snackbarMessage.tryEmit("המילים נשמרו")
        }
    }

    fun setVolumeNormalization(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setVolumeNormalization(enabled) }
    }

    fun setPauseAtZeroVolume(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setPauseAtZeroVolume(enabled) }
    }

    fun setShowSeekButtons(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setShowSeekButtons(enabled) }
    }

    fun setWriteTagsToFiles(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setWriteTagsToFiles(enabled) }
    }

    fun setDarkTheme(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setDarkTheme(enabled) }
    }

    fun toggleHomeShelf(shelf: HomeShelfType, visible: Boolean) {
        viewModelScope.launch { settingsRepo.toggleHomeShelf(shelf, visible) }
    }

    fun updateEqualizer(
        enabled: Boolean,
        presetName: String,
        bandsMb: List<Int>,
        bassBoost: Int,
        virtualizer: Int,
        reverbPreset: Int
    ) {
        viewModelScope.launch {
            settingsRepo.updateEqualizer(enabled, presetName, bandsMb, bassBoost, virtualizer, reverbPreset)
        }
    }

    fun clearCrashLogs() {
        CrashReporter.clearAllLogs(context)
        _snackbarMessage.tryEmit("יומן הקריסות נוקה")
    }

    fun setAccentTheme(themeId: String) {
        viewModelScope.launch { settingsRepo.setAccentTheme(themeId) }
    }

    fun setLyricsFontSize(fontSizeId: String) {
        viewModelScope.launch { settingsRepo.setLyricsFontSize(fontSizeId) }
    }

    fun setStopAtTrackEnd(enabled: Boolean) {
        playbackManager.setStopAtTrackEnd(enabled)
        viewModelScope.launch { settingsRepo.setStopAtTrackEnd(enabled) }
    }

    fun setHideDislikedFromLibrary(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setHideDislikedFromLibrary(enabled) }
    }

    fun setPreferredVibes(vibes: List<String>) {
        viewModelScope.launch {
            settingsRepo.setPreferredVibes(vibes)
            _snackbarMessage.tryEmit("העדפות הטעם עודכנו בהצלחה")
        }
    }

    fun setPreferredBpmCategory(category: String) {
        viewModelScope.launch { settingsRepo.setPreferredBpmCategory(category) }
    }
}

package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AlbumSummary
import com.example.data.model.ArtistProfile
import com.example.data.model.HomeMix
import com.example.data.model.HomeShelfType
import com.example.data.model.MoodType
import com.example.data.model.Track
import com.example.recommendation.HomeRecommendations
import com.example.ui.components.ArtworkImage
import com.example.ui.components.MiniPlayingBars
import com.example.ui.components.TrackActionHandlers
import com.example.ui.components.TrackRow
import com.example.viewmodel.AnalysisProgress

private enum class HomeVibeFilter(val labelHe: String, val moodType: MoodType?) {
    ALL("הכל", null),
    UPBEAT("קצבי", MoodType.UPBEAT),
    CALM("מרגיע", MoodType.CALM),
    HAPPY("שמח", MoodType.HAPPY),
    FOCUS("ריכוז", MoodType.FOCUS),
    NIGUNIM("נשמה וניגונים", MoodType.CALM),
    RAP_ISRAELI("ראפ וישראלי", MoodType.UPBEAT)
}

@Composable
fun HomeScreen(
    hasAudioPermission: Boolean,
    tracks: List<Track>,
    recommendations: HomeRecommendations,
    visibleShelves: Set<HomeShelfType>,
    selectedMood: MoodType,
    moodTracks: List<Track>,
    currentPlayingTrackId: Long?,
    analysisProgress: AnalysisProgress,
    pendingTagFixesCount: Int,
    handlers: TrackActionHandlers,
    onRequestAudioPermission: () -> Unit,
    onImportAudioFiles: () -> Unit,
    onSelectMood: (MoodType) -> Unit,
    onPlayMix: (List<Track>) -> Unit,
    onShuffleAll: () -> Unit,
    onOpenAlbum: (AlbumSummary) -> Unit,
    onOpenArtist: (ArtistProfile) -> Unit,
    onOpenTagFixer: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onRescan: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!hasAudioPermission && tracks.isEmpty()) {
        EmptyOrPermissionHome(
            hasPermission = false,
            onRequestPermission = onRequestAudioPermission,
            onImportAudioFiles = onImportAudioFiles,
            onRescan = onRescan,
            modifier = modifier
        )
        return
    }

    if (tracks.isEmpty()) {
        EmptyOrPermissionHome(
            hasPermission = true,
            onRequestPermission = onRequestAudioPermission,
            onImportAudioFiles = onImportAudioFiles,
            onRescan = onRescan,
            modifier = modifier
        )
        return
    }

    var selectedTopFilter by rememberSaveable { mutableStateOf(HomeVibeFilter.ALL) }

    val quickPickSource = remember(selectedTopFilter, tracks, recommendations.quickPicks, moodTracks) {
        when (selectedTopFilter) {
            HomeVibeFilter.ALL -> recommendations.quickPicks
            HomeVibeFilter.NIGUNIM -> {
                val filtered = tracks.filter { t ->
                    t.internalScaleFamily?.isJewishOrOriental == true ||
                        t.allStyleTags.any { tag ->
                            "חסידי" in tag || "נשמה" in tag || "מזרחי" in tag || "פיוט" in tag
                        }
                }
                (filtered + moodTracks + recommendations.quickPicks).distinctBy { it.id }
            }
            HomeVibeFilter.RAP_ISRAELI -> {
                val filtered = tracks.filter { t ->
                    t.allStyleTags.any { tag ->
                        "ראפ" in tag || "ישראלי" in tag || "היפ" in tag
                    }
                }
                (filtered + moodTracks + recommendations.quickPicks).distinctBy { it.id }
            }
            else -> {
                if (moodTracks.isEmpty()) recommendations.quickPicks
                else (moodTracks + recommendations.quickPicks).distinctBy { it.id }
            }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 114.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Atmospheric Studio Hero Header
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                        shape = RoundedCornerShape(26.dp)
                    )
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_hero_soundwave),
                    contentDescription = "Rhythm Studio Banner",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.20f),
                                    MaterialTheme.colorScheme.background.copy(alpha = 0.94f)
                                )
                            )
                        )
                        .padding(16.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.align(Alignment.TopEnd)
                    ) {
                        Text(
                            text = "Offline AI · ${tracks.count { it.isAnalyzed }}/${tracks.size} נותחו",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }

                    Column(
                        modifier = Modifier.align(Alignment.BottomStart),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Rhythm — המוזיקה שלך, בקצב שלך",
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${tracks.size} שירים במכשיר · זיהוי קצב, גוון ואופי האזנה",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            Button(
                                onClick = onShuffleAll,
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("home_shuffle_button")
                            ) {
                                Icon(Icons.Filled.Shuffle, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("הפעל הכל באקראי")
                            }
                            OutlinedButton(
                                onClick = onOpenEqualizer,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = Color.White.copy(alpha = 0.08f)
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Icon(Icons.Filled.GraphicEq, null, tint = Color.White, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("אקולייזר", color = Color.White)
                            }
                        }
                    }
                }
            }
        }

        // Top YouTube Music-style Filter Pills
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.testTag("home_vibe_filter_row")
            ) {
                items(HomeVibeFilter.entries) { filter ->
                    val selected = filter == selectedTopFilter
                    FilterChip(
                        selected = selected,
                        onClick = {
                            selectedTopFilter = filter
                            filter.moodType?.let(onSelectMood)
                        },
                        label = {
                            Text(
                                filter.labelHe,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            }
        }

        // Analysis & Tag Fixer Status Strip
        if (analysisProgress.isRunning || pendingTagFixesCount > 0) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (analysisProgress.isRunning && analysisProgress.totalCount > 0) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        "מנתח קצב, אנרגיה וגוון צליל במכשיר...",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                    Text(
                                        "${analysisProgress.analyzedCount}/${analysisProgress.totalCount}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                LinearProgressIndicator(
                                    progress = {
                                        analysisProgress.analyzedCount.toFloat() /
                                            analysisProgress.totalCount.coerceAtLeast(1)
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    if (pendingTagFixesCount > 0) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onOpenTagFixer)
                                .testTag("banner_tag_fixer")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AutoFixHigh,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "זוהו $pendingTagFixesCount שירים לתיקון תגיות אוטומטי",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        "לחצו לתצוגה מקדימה לפני החלה",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                TextButton(onClick = onOpenTagFixer) { Text("בדוק") }
                            }
                        }
                    }
                }
            }
        }

        // Shelf 1: Speed Dial Quick Picks (חיוג מהיר - גריד עטיפות 3 בעמודה)
        if (HomeShelfType.QUICK_PICKS in visibleShelves && quickPickSource.isNotEmpty()) {
            item {
                ShelfHeader(
                    title = if (selectedTopFilter == HomeVibeFilter.ALL) "חיוג מהיר" else "חיוג מהיר · ${selectedTopFilter.labelHe}",
                    subtitle = "לחיצה אחת להפעלה מיידית מהספרייה שלך"
                )
                val gridTracks = quickPickSource.take(6)
                val rows = gridTracks.chunked(3)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rows.forEach { rowTracks ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowTracks.forEach { track ->
                                SpeedDialTile(
                                    track = track,
                                    contextList = quickPickSource,
                                    isPlaying = track.id == currentPlayingTrackId,
                                    handlers = handlers,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(3 - rowTracks.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        // Shelf 2: Mixes (מיקסים בשבילך עם קולאז' עטיפות 2x2)
        if (HomeShelfType.MIXES in visibleShelves && recommendations.mixes.isNotEmpty()) {
            item {
                ShelfHeader(title = "מיקסים בשבילך", subtitle = "נבנו מההאזנות, הקצב והטעם שלך")
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(recommendations.mixes, key = { it.id }) { mix ->
                        MixCard(mix = mix, onClick = { onPlayMix(mix.tracks) })
                    }
                }
            }
        }

        // Shelf 3: Moods (מצב רוח לרגע)
        if (HomeShelfType.MOODS in visibleShelves) {
            item {
                ShelfHeader(title = "מוזיקה שמתאימה לרגע", subtitle = selectedMood.subtitleHe)
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(MoodType.entries) { mood ->
                        val selected = mood == selectedMood
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectMood(mood) },
                            label = { Text(mood.labelHe) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Column(modifier = Modifier.padding(horizontal = 4.dp)) {
                    moodTracks.take(4).forEach { track ->
                        TrackRowFromHandlers(
                            track = track,
                            contextList = moodTracks,
                            isPlaying = track.id == currentPlayingTrackId,
                            handlers = handlers
                        )
                    }
                }
            }
        }

        // Shelf 4: Albums For You (אלבומים בשבילך)
        if (HomeShelfType.ALBUMS_FOR_YOU in visibleShelves && recommendations.albumsForYou.isNotEmpty()) {
            item {
                ShelfHeader(title = "אלבומים בשבילך", subtitle = "לפי היסטוריית ההאזנה שלך")
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(recommendations.albumsForYou, key = { it.name }) { album ->
                        AlbumCard(album = album, onClick = { onOpenAlbum(album) })
                    }
                }
            }
        }

        // Shelf 5: Top Artist Shelf (מדף לאמן שאתם הכי מאזינים לו)
        if (HomeShelfType.TOP_ARTIST in visibleShelves && recommendations.topArtist != null) {
            val topArtist = recommendations.topArtist
            item {
                ShelfHeader(
                    title = "האמן שאתם הכי מאזינים לו",
                    subtitle = "${topArtist.name} · ${topArtist.tracks.size} שירים"
                )
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clickable { onOpenArtist(topArtist) }
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ArtworkImage(
                                albumId = topArtist.tracks.firstOrNull { it.albumId > 0L }?.albumId ?: 0L,
                                contentDescription = topArtist.name,
                                modifier = Modifier.size(64.dp),
                                cornerRadius = 32.dp
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = topArtist.name,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (topArtist.rating > 0) {
                                        Icon(
                                            Icons.Filled.Star,
                                            null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(3.dp))
                                        Text("${topArtist.rating}/5 · ", style = MaterialTheme.typography.bodySmall)
                                    }
                                    Text(
                                        "${topArtist.totalPlays} השמעות · ${topArtist.totalLikes} לייקים",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Button(
                                onClick = { onPlayMix(topArtist.tracks) },
                                shape = CircleShape,
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = "נגן אמן")
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        topArtist.tracks.take(3).forEach { track ->
                            TrackRowFromHandlers(
                                track = track,
                                contextList = topArtist.tracks,
                                isPlaying = track.id == currentPlayingTrackId,
                                handlers = handlers
                            )
                        }
                    }
                }
            }
        }

        // Shelf 6: Live Performances (הופעות חיות)
        if (HomeShelfType.LIVE_PERFORMANCES in visibleShelves && recommendations.liveTracks.isNotEmpty()) {
            item {
                ShelfHeader(
                    title = "הופעות חיות",
                    subtitle = "הקלטות במה ומופעים מופרדים מאלבומי אולפן"
                )
                HorizontalTrackShelf(
                    tracks = recommendations.liveTracks,
                    currentPlayingTrackId = currentPlayingTrackId,
                    handlers = handlers
                )
            }
        }

        // Shelf 7: Covers & Remixes (גרסאות כיסוי ורמיקסים)
        if (HomeShelfType.COVERS_AND_REMIXES in visibleShelves && recommendations.coverAndRemixTracks.isNotEmpty()) {
            item {
                ShelfHeader(
                    title = "גרסאות כיסוי ורמיקסים",
                    subtitle = "קאברים, רמיקסים ועיבודים שזוהו בספרייה"
                )
                HorizontalTrackShelf(
                    tracks = recommendations.coverAndRemixTracks,
                    currentPlayingTrackId = currentPlayingTrackId,
                    handlers = handlers
                )
            }
        }

        // Shelf 8: Forgotten Gems (פנינים שטרם התגלו)
        if (HomeShelfType.FORGOTTEN_GEMS in visibleShelves && recommendations.forgottenGems.isNotEmpty()) {
            item {
                ShelfHeader(
                    title = "פנינים שעוד לא קיבלו מספיק תשומת לב",
                    subtitle = "מוזיקה מהספרייה שלך שכדאי לגלות מחדש"
                )
                HorizontalTrackShelf(
                    tracks = recommendations.forgottenGems,
                    currentPlayingTrackId = currentPlayingTrackId,
                    handlers = handlers
                )
            }
        }
    }
}

@Composable
private fun SpeedDialTile(
    track: Track,
    contextList: List<Track>,
    isPlaying: Boolean,
    handlers: TrackActionHandlers,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier
            .aspectRatio(0.92f)
            .border(
                width = if (isPlaying) 1.5.dp else 0.dp,
                color = if (isPlaying) MaterialTheme.colorScheme.primary else Color.Transparent,
                shape = RoundedCornerShape(16.dp)
            )
            .clickable { handlers.onPlayTrack(track, contextList) }
            .testTag("speed_dial_${track.id}")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            ArtworkImage(
                albumId = track.albumId,
                contentDescription = track.title,
                modifier = Modifier.fillMaxSize(),
                cornerRadius = 16.dp
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.30f),
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.88f)
                            )
                        )
                    )
            )
            Box(modifier = Modifier.align(Alignment.TopEnd)) {
                TrackRowCompactMore(track = track, contextList = contextList, handlers = handlers)
            }
            if (isPlaying) {
                Surface(
                    color = MaterialTheme.colorScheme.primary,
                    shape = CircleShape,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .size(26.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        MiniPlayingBars(
                            isPlaying = true,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 8.dp, vertical = 7.dp)
            ) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = track.artist,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ShelfHeader(title: String, subtitle: String) {
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun MixCard(mix: HomeMix, onClick: () -> Unit) {
    val gradients = listOf(
        listOf(Color(0xFF422713), Color(0xFF161826)),
        listOf(Color(0xFF4B162C), Color(0xFF171826)),
        listOf(Color(0xFF103F35), Color(0xFF151824)),
        listOf(Color(0xFF2B2152), Color(0xFF151724))
    )
    val colors = gradients[mix.accentIndex % gradients.size]
    val collageAlbums = remember(mix.tracks) {
        val distinct = mix.tracks.map { it.albumId }.distinct().take(4)
        if (distinct.isEmpty()) listOf(0L, 0L, 0L, 0L)
        else List(4) { idx -> distinct[idx % distinct.size] }
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .width(196.dp)
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
    ) {
        Box(
            modifier = Modifier
                .background(Brush.linearGradient(colors))
                .padding(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(112.dp)
                        .clip(RoundedCornerShape(14.dp))
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            ArtworkImage(
                                albumId = collageAlbums[0],
                                contentDescription = mix.title,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxSize(),
                                cornerRadius = 4.dp
                            )
                            ArtworkImage(
                                albumId = collageAlbums[1],
                                contentDescription = "",
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxSize(),
                                cornerRadius = 4.dp
                            )
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            ArtworkImage(
                                albumId = collageAlbums[2],
                                contentDescription = "",
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxSize(),
                                cornerRadius = 4.dp
                            )
                            ArtworkImage(
                                albumId = collageAlbums[3],
                                contentDescription = "",
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxSize(),
                                cornerRadius = 4.dp
                            )
                        }
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        shape = CircleShape,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                            .size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Filled.PlayArrow,
                                contentDescription = "נגן מיקס",
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }
                Text(
                    text = mix.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = mix.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.78f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${mix.tracks.size} שירים",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun AlbumCard(album: AlbumSummary, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(142.dp)
            .clickable(onClick = onClick)
    ) {
        ArtworkImage(
            albumId = album.albumId,
            contentDescription = album.name,
            modifier = Modifier.size(142.dp),
            cornerRadius = 16.dp
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = album.name,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "${album.primaryArtist} · ${album.tracks.size} שירים",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun HorizontalTrackShelf(
    tracks: List<Track>,
    currentPlayingTrackId: Long?,
    handlers: TrackActionHandlers
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(tracks.take(12), key = { it.id }) { track ->
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .width(230.dp)
                    .clickable { handlers.onPlayTrack(track, tracks) }
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ArtworkImage(
                            albumId = track.albumId,
                            contentDescription = track.title,
                            modifier = Modifier.size(56.dp),
                            cornerRadius = 12.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (track.id == currentPlayingTrackId) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = track.artist,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (track.variantLabel != null) {
                                Text(
                                    text = track.variantLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TrackRowCompactMore(track = track, contextList = tracks, handlers = handlers)
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackRowCompactMore(
    track: Track,
    contextList: List<Track>,
    handlers: TrackActionHandlers
) {
    // Reuses TrackOverflowMenu via compact icon button so 3-dots menu appears everywhere!
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(
            onClick = { expanded = true },
            modifier = Modifier.size(40.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.MoreVert,
                contentDescription = "אפשרויות",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        com.example.ui.components.TrackOverflowMenu(
            expanded = expanded,
            onDismiss = { expanded = false },
            isLiked = track.isLiked,
            onPlay = { handlers.onPlayTrack(track, contextList) },
            onPlayNext = { handlers.onPlayNext(track) },
            onAddToQueue = { handlers.onAddToQueue(track) },
            onToggleLike = { handlers.onToggleLike(track) },
            onAddToPlaylist = { handlers.onAddToPlaylist(track) },
            onRateArtistAndTags = { handlers.onRateArtistAndTags(track) },
            onEditTags = { handlers.onEditTags(track) },
            onImportLyrics = { handlers.onImportLyrics(track) }
        )
    }
}

@Composable
fun TrackRowFromHandlers(
    track: Track,
    contextList: List<Track>,
    isPlaying: Boolean,
    handlers: TrackActionHandlers,
    lyricSnippet: String? = null,
    extraMenuActionLabel: String? = null,
    onExtraMenuAction: (() -> Unit)? = null
) {
    TrackRow(
        track = track,
        isPlaying = isPlaying,
        onClick = { handlers.onPlayTrack(track, contextList) },
        onPlayNext = { handlers.onPlayNext(track) },
        onAddToQueue = { handlers.onAddToQueue(track) },
        onToggleLike = { handlers.onToggleLike(track) },
        onAddToPlaylist = { handlers.onAddToPlaylist(track) },
        onRateArtistAndTags = { handlers.onRateArtistAndTags(track) },
        onEditTags = { handlers.onEditTags(track) },
        onImportLyrics = { handlers.onImportLyrics(track) },
        lyricSnippet = lyricSnippet,
        extraMenuActionLabel = extraMenuActionLabel,
        onExtraMenuAction = onExtraMenuAction
    )
}

@Composable
private fun EmptyOrPermissionHome(
    hasPermission: Boolean,
    onRequestPermission: () -> Unit,
    onImportAudioFiles: () -> Unit,
    onRescan: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_empty_library),
            contentDescription = "Rhythm ספרייה מקומית",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .clip(RoundedCornerShape(24.dp))
        )
        Spacer(Modifier.height(20.dp))
        Text(
            text = if (hasPermission) "לא נמצאו קבצי מוזיקה עדיין" else "ברוכים הבאים ל-Rhythm",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = if (hasPermission) {
                "אפשר לסרוק מחדש את המכשיר או לייבא קבצי שמע (MP3 / M4A / FLAC / WAV) ישירות מכל תיקייה."
            } else {
                "Rhythm מאזין למוזיקה שעל המכשיר, מנתח קצב, סולמות (כולל שטייגערים ומקאמים) ובונה עבורך דף בית מותאם — בלי אינטרנט ובלי חשבון."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(20.dp))
        if (!hasPermission) {
            Button(
                onClick = onRequestPermission,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("grant_audio_permission_btn")
            ) {
                Icon(Icons.Filled.MusicNote, null)
                Spacer(Modifier.width(8.dp))
                Text("אפשר גישה לקבצי השמע במכשיר")
            }
            Spacer(Modifier.height(10.dp))
        } else {
            Button(
                onClick = onRescan,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.Refresh, null)
                Spacer(Modifier.width(8.dp))
                Text("סרוק מוזיקה במכשיר")
            }
            Spacer(Modifier.height(10.dp))
        }
        OutlinedButton(
            onClick = onImportAudioFiles,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("import_audio_files_btn")
        ) {
            Icon(Icons.Filled.FolderOpen, null)
            Spacer(Modifier.width(8.dp))
            Text("בחר קבצי שמע מתיקייה")
        }
    }
}

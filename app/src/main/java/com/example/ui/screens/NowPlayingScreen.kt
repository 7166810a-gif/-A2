package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Switch
import androidx.compose.ui.unit.sp
import com.example.data.model.LyricsFontSize
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.media3.common.Player
import com.example.audio.LrcParser
import com.example.data.model.Track
import com.example.playback.PlaybackUiState
import com.example.ui.components.ArtworkImage
import com.example.ui.components.DynamicArtPalette
import com.example.ui.components.KineticSpectrumVisualizer
import com.example.ui.components.TrackActionHandlers
import com.example.ui.components.TrackOverflowMenu
import com.example.ui.components.formatDurationMs
import com.example.ui.components.rememberAnimatedArtworkPalette
import kotlin.math.roundToInt

@Composable
fun NowPlayingScreen(
    playbackState: PlaybackUiState,
    showSeekButtons: Boolean,
    isExpandedWidth: Boolean,
    handlers: TrackActionHandlers,
    onClose: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekBy: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSetPlaybackSpeed: (Float) -> Unit,
    onSetPitchSemitones: (Int) -> Unit = {},
    onStartSleepTimer: (Int) -> Unit,
    onCancelSleepTimer: () -> Unit,
    onToggleStopAtTrackEnd: (Boolean) -> Unit = {},
    lyricsFontSizeId: String = "medium",
    onToggleLike: (Track) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit,
    onRemoveQueueItem: (Int) -> Unit,
    onJumpToQueueIndex: (Int) -> Unit,
    onImportLyricsFile: (Track) -> Unit,
    onSavePlainLyrics: (Long, String) -> Unit,
    onOpenEqualizer: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onClose() }

    val track = playbackState.currentTrack
    if (track == null) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("אין שיר מתנגן כרגע", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(12.dp))
            Button(onClick = onClose) { Text("חזרה") }
        }
        return
    }

    val artPalette = rememberAnimatedArtworkPalette(track.albumId)
    var compactTab by remember { mutableIntStateOf(0) } // 0=Player, 1=Lyrics, 2=Queue
    var sideTab by remember { mutableIntStateOf(0) } // 0=Lyrics, 1=Queue for tablets
    var showSleepTimerDialog by remember { mutableStateOf(false) }
    var showAcousticDnaDialog by remember { mutableStateOf(false) }
    var showPitchDialog by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        artPalette.primaryGlow.copy(alpha = 0.34f),
                        artPalette.secondaryGlow.copy(alpha = 0.14f),
                        MaterialTheme.colorScheme.background
                    )
                )
            )
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "מזער נגן")
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "מתנגן כעת",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (playbackState.sleepTimerRemainingMs != null) {
                        Text(
                            text = "טיימר שינה: ${formatDurationMs(playbackState.sleepTimerRemainingMs)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = artPalette.primaryGlow
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { showAcousticDnaDialog = true }, modifier = Modifier.size(44.dp)) {
                        Icon(Icons.Filled.Info, contentDescription = "פרופיל שמע")
                    }
                    IconButton(onClick = onOpenEqualizer, modifier = Modifier.size(44.dp)) {
                        Icon(Icons.Filled.GraphicEq, contentDescription = "אקולייזר")
                    }
                    var menuOpen by remember { mutableStateOf(false) }
                    Box {
                        IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(44.dp)) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "תפריט שיר")
                        }
                        TrackOverflowMenu(
                            expanded = menuOpen,
                            onDismiss = { menuOpen = false },
                            isLiked = track.isLiked,
                            onPlay = {},
                            onPlayNext = { handlers.onPlayNext(track) },
                            onAddToQueue = { handlers.onAddToQueue(track) },
                            onToggleLike = { onToggleLike(track) },
                            onAddToPlaylist = { handlers.onAddToPlaylist(track) },
                            onRateArtistAndTags = { handlers.onRateArtistAndTags(track) },
                            onEditTags = { handlers.onEditTags(track) },
                            onImportLyrics = { onImportLyricsFile(track) }
                        )
                    }
                }
            }

            if (isExpandedWidth) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        PlayerControlsPane(
                            track = track,
                            playbackState = playbackState,
                            artPalette = artPalette,
                            showSeekButtons = showSeekButtons,
                            onTogglePlayPause = onTogglePlayPause,
                            onNext = onNext,
                            onPrevious = onPrevious,
                            onSeekTo = onSeekTo,
                            onSeekBy = onSeekBy,
                            onToggleShuffle = onToggleShuffle,
                            onCycleRepeat = onCycleRepeat,
                            onSetPlaybackSpeed = onSetPlaybackSpeed,
                            onOpenPitchDialog = { showPitchDialog = true },
                            onOpenSleepTimer = { showSleepTimerDialog = true },
                            onOpenAcousticDna = { showAcousticDnaDialog = true },
                            onToggleLike = { onToggleLike(track) },
                            onShowLyrics = { sideTab = 0 },
                            onShowQueue = { sideTab = 1 }
                        )
                    }
                    Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        TabRow(selectedTabIndex = sideTab, containerColor = Color.Transparent) {
                            Tab(
                                selected = sideTab == 0,
                                onClick = { sideTab = 0 },
                                text = { Text("מילות שיר") },
                                icon = { Icon(Icons.Filled.Lyrics, null, modifier = Modifier.size(18.dp)) }
                            )
                            Tab(
                                selected = sideTab == 1,
                                onClick = { sideTab = 1 },
                                text = { Text("תור ניגון (${playbackState.queue.size})") },
                                icon = { Icon(Icons.AutoMirrored.Filled.QueueMusic, null, modifier = Modifier.size(18.dp)) }
                            )
                        }
                        if (sideTab == 0) {
                            LyricsPane(
                                track = track,
                                positionMs = playbackState.positionMs,
                                artPalette = artPalette,
                                lyricsFontSizeId = lyricsFontSizeId,
                                onSeekTo = onSeekTo,
                                onImportLyricsFile = { onImportLyricsFile(track) },
                                onSavePlainLyrics = { text -> onSavePlainLyrics(track.id, text) }
                            )
                        } else {
                            QueuePane(
                                queue = playbackState.queue,
                                currentIndex = playbackState.currentIndex,
                                handlers = handlers,
                                onJumpToIndex = onJumpToQueueIndex,
                                onMoveItem = onMoveQueueItem,
                                onRemoveItem = onRemoveQueueItem
                            )
                        }
                    }
                }
            } else {
                TabRow(selectedTabIndex = compactTab, containerColor = Color.Transparent) {
                    Tab(
                        selected = compactTab == 0,
                        onClick = { compactTab = 0 },
                        text = { Text("נגן") }
                    )
                    Tab(
                        selected = compactTab == 1,
                        onClick = { compactTab = 1 },
                        text = { Text("מילים") }
                    )
                    Tab(
                        selected = compactTab == 2,
                        onClick = { compactTab = 2 },
                        text = { Text("תור (${playbackState.queue.size})") }
                    )
                }

                when (compactTab) {
                    0 -> PlayerControlsPane(
                        track = track,
                        playbackState = playbackState,
                        artPalette = artPalette,
                        showSeekButtons = showSeekButtons,
                        onTogglePlayPause = onTogglePlayPause,
                        onNext = onNext,
                        onPrevious = onPrevious,
                        onSeekTo = onSeekTo,
                        onSeekBy = onSeekBy,
                        onToggleShuffle = onToggleShuffle,
                        onCycleRepeat = onCycleRepeat,
                        onSetPlaybackSpeed = onSetPlaybackSpeed,
                        onOpenPitchDialog = { showPitchDialog = true },
                        onOpenSleepTimer = { showSleepTimerDialog = true },
                        onOpenAcousticDna = { showAcousticDnaDialog = true },
                        onToggleLike = { onToggleLike(track) },
                        onShowLyrics = { compactTab = 1 },
                        onShowQueue = { compactTab = 2 }
                    )
                    1 -> LyricsPane(
                        track = track,
                        positionMs = playbackState.positionMs,
                        artPalette = artPalette,
                        lyricsFontSizeId = lyricsFontSizeId,
                        onSeekTo = onSeekTo,
                        onImportLyricsFile = { onImportLyricsFile(track) },
                        onSavePlainLyrics = { text -> onSavePlainLyrics(track.id, text) }
                    )
                    else -> QueuePane(
                        queue = playbackState.queue,
                        currentIndex = playbackState.currentIndex,
                        handlers = handlers,
                        onJumpToIndex = onJumpToQueueIndex,
                        onMoveItem = onMoveQueueItem,
                        onRemoveItem = onRemoveQueueItem
                    )
                }
            }
        }
    }

    if (showSleepTimerDialog) {
        SleepTimerDialog(
            remainingMs = playbackState.sleepTimerRemainingMs,
            stopAtTrackEnd = playbackState.stopAtTrackEnd,
            onDismiss = { showSleepTimerDialog = false },
            onSelectMinutes = { mins ->
                onStartSleepTimer(mins)
                showSleepTimerDialog = false
            },
            onCancelTimer = {
                onCancelSleepTimer()
                showSleepTimerDialog = false
            },
            onToggleStopAtTrackEnd = onToggleStopAtTrackEnd
        )
    }

    if (showPitchDialog) {
        PitchShiftDialog(
            currentSemitones = playbackState.pitchSemitones,
            onSetPitch = onSetPitchSemitones,
            onDismiss = { showPitchDialog = false }
        )
    }

    if (showAcousticDnaDialog) {
        AcousticDnaDialog(
            track = track,
            onDismiss = { showAcousticDnaDialog = false }
        )
    }
}

@Composable
private fun PlayerControlsPane(
    track: Track,
    playbackState: PlaybackUiState,
    artPalette: DynamicArtPalette,
    showSeekButtons: Boolean,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekBy: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSetPlaybackSpeed: (Float) -> Unit,
    onOpenPitchDialog: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenAcousticDna: () -> Unit,
    onToggleLike: () -> Unit,
    onShowLyrics: () -> Unit,
    onShowQueue: () -> Unit
) {
    val duration = playbackState.durationMs.coerceAtLeast(1L)
    var sliderDragging by remember { mutableStateOf(false) }
    var sliderPosition by remember { mutableFloatStateOf(0f) }

    val displayPos = if (sliderDragging) {
        (sliderPosition * duration).toLong()
    } else {
        playbackState.positionMs.coerceIn(0L, duration)
    }
    val sliderVal = if (sliderDragging) sliderPosition else (displayPos.toFloat() / duration.toFloat()).coerceIn(0f, 1f)

    val artScale by animateFloatAsState(
        targetValue = if (playbackState.isPlaying) 1.0f else 0.92f,
        animationSpec = spring(dampingRatio = 0.7f),
        label = "art_breathing"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.scale(artScale)
        ) {
            ArtworkImage(
                albumId = track.albumId,
                contentDescription = track.title,
                modifier = Modifier
                    .widthIn(max = 290.dp)
                    .fillMaxWidth(0.82f)
                    .size(255.dp)
                    .shadow(22.dp, RoundedCornerShape(26.dp), ambientColor = artPalette.primaryGlow, spotColor = artPalette.primaryGlow),
                cornerRadius = 26.dp
            )
        }

        Spacer(Modifier.height(10.dp))

        // Live kinetic spectrum visualizer tuned to song BPM & energy
        KineticSpectrumVisualizer(
            isPlaying = playbackState.isPlaying,
            bpm = track.bpm ?: 112f,
            energy = track.energy ?: 0.55f,
            primaryColor = artPalette.primaryGlow,
            secondaryColor = artPalette.secondaryGlow,
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .padding(horizontal = 12.dp)
        )

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = track.artist,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (track.variantLabel != null || track.bpm != null) {
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (track.variantLabel != null) {
                            Surface(
                                color = artPalette.secondaryGlow.copy(alpha = 0.22f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    track.variantLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        if (track.bpm != null) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.clickable(onClick = onOpenAcousticDna)
                            ) {
                                Text(
                                    "${track.bpm.roundToInt()} BPM · פרופיל שמע",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
            }
            IconButton(
                onClick = onToggleLike,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = if (track.isLiked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    contentDescription = "לייק",
                    tint = if (track.isLiked) artPalette.secondaryGlow else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(28.dp)
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        Slider(
            value = sliderVal,
            onValueChange = {
                sliderDragging = true
                sliderPosition = it
            },
            onValueChangeFinished = {
                onSeekTo((sliderPosition * duration).toLong())
                sliderDragging = false
            },
            colors = SliderDefaults.colors(
                thumbColor = artPalette.primaryGlow,
                activeTrackColor = artPalette.primaryGlow
            ),
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(formatDurationMs(displayPos), style = MaterialTheme.typography.labelSmall)
            Text(formatDurationMs(duration), style = MaterialTheme.typography.labelSmall)
        }

        Spacer(Modifier.height(8.dp))

        // Main transport controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onToggleShuffle, modifier = Modifier.size(48.dp)) {
                Icon(
                    Icons.Filled.Shuffle,
                    contentDescription = "ערבוב",
                    tint = if (playbackState.shuffleEnabled) artPalette.primaryGlow else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onPrevious, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Filled.SkipPrevious, contentDescription = "הקודם", modifier = Modifier.size(32.dp))
            }
            if (showSeekButtons) {
                IconButton(
                    onClick = { onSeekBy(-10_000L) },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("seek_backward_10s")
                ) {
                    Icon(Icons.Filled.Replay10, contentDescription = "הרץ 10 שניות אחורה", modifier = Modifier.size(28.dp))
                }
            }
            Box(
                modifier = Modifier
                    .size(68.dp)
                    .shadow(14.dp, CircleShape, ambientColor = artPalette.primaryGlow, spotColor = artPalette.primaryGlow)
                    .clip(CircleShape)
                    .background(artPalette.primaryGlow)
                    .clickable(onClick = onTogglePlayPause)
                    .testTag("now_playing_play_pause"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (playbackState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (playbackState.isPlaying) "השהה" else "נגן",
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(36.dp)
                )
            }
            if (showSeekButtons) {
                IconButton(
                    onClick = { onSeekBy(10_000L) },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("seek_forward_10s")
                ) {
                    Icon(Icons.Filled.Forward10, contentDescription = "הרץ 10 שניות קדימה", modifier = Modifier.size(28.dp))
                }
            }
            IconButton(onClick = onNext, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Filled.SkipNext, contentDescription = "הבא", modifier = Modifier.size(32.dp))
            }
            IconButton(onClick = onCycleRepeat, modifier = Modifier.size(48.dp)) {
                val icon = if (playbackState.repeatMode == Player.REPEAT_MODE_ONE) {
                    Icons.Filled.RepeatOne
                } else {
                    Icons.Filled.Repeat
                }
                Icon(
                    icon,
                    contentDescription = "חזרה",
                    tint = if (playbackState.repeatMode != Player.REPEAT_MODE_OFF) artPalette.primaryGlow else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Speed & Sleep Timer & Lyrics/Queue chips
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
        ) {
            val speeds = listOf(0.8f, 1.0f, 1.15f, 1.25f, 1.5f)
            AssistChip(
                onClick = {
                    val idx = speeds.indexOfFirst { kotlin.math.abs(it - playbackState.playbackSpeed) < 0.05f }
                    val nextSpeed = speeds[(idx + 1) % speeds.size]
                    onSetPlaybackSpeed(nextSpeed)
                },
                leadingIcon = { Icon(Icons.Filled.Speed, null, modifier = Modifier.size(16.dp)) },
                label = { Text("${playbackState.playbackSpeed}x") },
                modifier = Modifier.testTag("playback_speed_chip")
            )
            val pitchSemi = playbackState.pitchSemitones
            AssistChip(
                onClick = onOpenPitchDialog,
                leadingIcon = { Icon(Icons.Filled.Tune, null, modifier = Modifier.size(16.dp)) },
                label = {
                    Text(
                        if (pitchSemi == 0) "סולם 0"
                        else if (pitchSemi > 0) "+$pitchSemi טון"
                        else "$pitchSemi טון"
                    )
                },
                colors = if (pitchSemi != 0) {
                    AssistChipDefaults.assistChipColors(
                        labelColor = MaterialTheme.colorScheme.primary,
                        leadingIconContentColor = MaterialTheme.colorScheme.primary
                    )
                } else AssistChipDefaults.assistChipColors(),
                modifier = Modifier.testTag("pitch_shifter_chip")
            )
            AssistChip(
                onClick = onOpenSleepTimer,
                leadingIcon = { Icon(Icons.Filled.Bedtime, null, modifier = Modifier.size(16.dp)) },
                label = {
                    Text(
                        if (playbackState.sleepTimerRemainingMs != null) {
                            formatDurationMs(playbackState.sleepTimerRemainingMs)
                        } else "טיימר שינה"
                    )
                },
                modifier = Modifier.testTag("sleep_timer_chip")
            )
        }

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(onClick = onShowLyrics, modifier = Modifier.weight(1f)) {
                Icon(Icons.Filled.Lyrics, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("מילות שיר")
            }
            OutlinedButton(onClick = onShowQueue, modifier = Modifier.weight(1f)) {
                Icon(Icons.AutoMirrored.Filled.QueueMusic, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("תור הניגון")
            }
        }
    }
}

@Composable
private fun SleepTimerDialog(
    remainingMs: Long?,
    stopAtTrackEnd: Boolean,
    onDismiss: () -> Unit,
    onSelectMinutes: (Int) -> Unit,
    onCancelTimer: () -> Unit,
    onToggleStopAtTrackEnd: (Boolean) -> Unit
) {
    val options = listOf(10, 15, 30, 45, 60)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.Bedtime, null, tint = MaterialTheme.colorScheme.primary)
                Text("טיימר שינה וכיבוי")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    color = if (stopAtTrackEnd) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleStopAtTrackEnd(!stopAtTrackEnd) }
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "עצור בסיום שיר זה",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "משהה את הנגן מיד בסיום השיר המתנגן כעת",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = stopAtTrackEnd,
                            onCheckedChange = { onToggleStopAtTrackEnd(it) }
                        )
                    }
                }

                HorizontalDivider()

                if (remainingMs != null) {
                    Text(
                        "טיימר פעיל: נותרו ${formatDurationMs(remainingMs)}",
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text("כיבוי לפי זמן:", style = MaterialTheme.typography.labelMedium)
                options.forEach { mins ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectMinutes(mins) }
                    ) {
                        Text(
                            text = "$mins דקות",
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (remainingMs != null) {
                Button(onClick = onCancelTimer) { Text("בטל טיימר זמן") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("סגור") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PitchShiftDialog(
    currentSemitones: Int,
    onSetPitch: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var semitones by remember { mutableIntStateOf(currentSemitones) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.Tune, null, tint = MaterialTheme.colorScheme.primary)
                Text("שינוי סולם / טון בנגן (Key Pitch)")
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = if (semitones == 0) "סולם מקורי (0)"
                    else if (semitones > 0) "+$semitones חצאי טונים (#)"
                    else "$semitones חצאי טונים (♭)",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (semitones != 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "משנה את גובה הצליל (Key Shifter) ללא פגיעה במהירות השיר. מעולה לשירה בצוותא ולהתאמת סולם קולי.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { if (semitones > -6) semitones-- },
                        enabled = semitones > -6,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.RemoveCircleOutline,
                            contentDescription = "הנמך חצי טון",
                            modifier = Modifier.size(32.dp)
                        )
                    }

                    Text(
                        text = if (semitones > 0) "+$semitones" else "$semitones",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold
                    )

                    IconButton(
                        onClick = { if (semitones < 6) semitones++ },
                        enabled = semitones < 6,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AddCircleOutline,
                            contentDescription = "הגבה חצי טון",
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    (-6..6).forEach { semi ->
                        FilterChip(
                            selected = semi == semitones,
                            onClick = { semitones = semi },
                            label = {
                                Text(
                                    when {
                                        semi > 0 -> "+$semi"
                                        semi == 0 -> "0"
                                        else -> "$semi"
                                    }
                                )
                            }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onSetPitch(semitones)
                onDismiss()
            }) {
                Text("החל")
            }
        },
        dismissButton = {
            TextButton(onClick = {
                onSetPitch(0)
                onDismiss()
            }) {
                Text("איפוס למקורי")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AcousticDnaDialog(
    track: Track,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("פרופיל השמע של השיר") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(track.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                if (track.isAnalyzed) {
                    MetricBar("קצב משוער", "${(track.bpm ?: 110f).roundToInt()} BPM", ((track.bpm ?: 110f) - 60f) / 130f)
                    MetricBar("אנרגיה", "${((track.energy ?: 0.5f) * 100).roundToInt()}%", track.energy ?: 0.5f)
                    MetricBar("בהירות גוון צליל", "${((track.toneColorBrightness ?: 0.5f) * 100).roundToInt()}%", track.toneColorBrightness ?: 0.5f)
                    MetricBar("דומיננטיות שירה", "${((track.vocalRatio ?: 0.5f) * 100).roundToInt()}%", track.vocalRatio ?: 0.5f)
                    if (track.loudnessDb != null) {
                        Text(
                            "עוצמה נמדדת: ${"%.1f".format(track.loudnessDb)} dBFS",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    Text("השיר עדיין ממתין לניתוח אודיו מקומי.", style = MaterialTheme.typography.bodySmall)
                }
                if (track.allStyleTags.isNotEmpty()) {
                    Text("סגנונות:", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        track.allStyleTags.forEach { tag ->
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    tag,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text("סגור") }
        }
    )
}

@Composable
private fun MetricBar(label: String, valueText: String, fraction: Float) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall)
            Text(valueText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        }
        LinearProgressIndicator(
            progress = { fraction.coerceIn(0.05f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
        )
    }
}

@Composable
private fun LyricsPane(
    track: Track,
    positionMs: Long,
    artPalette: DynamicArtPalette,
    lyricsFontSizeId: String = "medium",
    onSeekTo: (Long) -> Unit,
    onImportLyricsFile: () -> Unit,
    onSavePlainLyrics: (String) -> Unit
) {
    val raw = track.lyricsText.orEmpty()
    val syncedLines = remember(raw) { LrcParser.parseLrc(raw) }
    val activeIdx = remember(syncedLines, positionMs) {
        LrcParser.findActiveLineIndex(syncedLines, positionMs)
    }
    val listState = rememberLazyListState()
    var showEditDialog by remember { mutableStateOf(false) }
    val baseFontSizeSp = remember(lyricsFontSizeId) {
        LyricsFontSize.fromId(lyricsFontSizeId).spSize
    }

    LaunchedEffect(activeIdx) {
        if (activeIdx >= 0 && syncedLines.isNotEmpty()) {
            listState.animateScrollToItem((activeIdx - 2).coerceAtLeast(0))
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onImportLyricsFile,
                modifier = Modifier
                    .weight(1f)
                    .testTag("import_lyrics_button")
            ) {
                Icon(Icons.Filled.UploadFile, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("ייבא קובץ (.lrc / .txt)")
            }
            OutlinedButton(onClick = { showEditDialog = true }) {
                Icon(Icons.Filled.Edit, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("ערוך")
            }
        }

        Spacer(Modifier.height(12.dp))

        when {
            syncedLines.isNotEmpty() -> {
                Text(
                    "מילים מסונכרנות — לחצו על שורה לקפיצה לזמן בשיר",
                    style = MaterialTheme.typography.labelSmall,
                    color = artPalette.primaryGlow
                )
                Spacer(Modifier.height(8.dp))
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(vertical = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(syncedLines) { idx, line ->
                        val isActive = idx == activeIdx
                        val scale by animateFloatAsState(
                            targetValue = if (isActive) 1.06f else 0.96f,
                            animationSpec = spring(dampingRatio = 0.75f),
                            label = "lyric_line_scale"
                        )
                        Text(
                            text = line.text,
                            style = if (isActive) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyLarge,
                            fontSize = (if (isActive) (baseFontSizeSp + 4) else baseFontSizeSp).sp,
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                            color = if (isActive) artPalette.primaryGlow else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .scale(scale)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isActive) artPalette.primaryGlow.copy(alpha = 0.12f) else Color.Transparent
                                )
                                .clickable { onSeekTo(line.timeMs) }
                                .padding(vertical = 8.dp, horizontal = 10.dp)
                        )
                    }
                }
            }
            raw.isNotBlank() -> {
                LazyColumn(
                    contentPadding = PaddingValues(vertical = 12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item {
                        Text(
                            text = LrcParser.extractPlainLyrics(raw),
                            style = MaterialTheme.typography.bodyLarge,
                            fontSize = baseFontSizeSp.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
            else -> {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        Icons.Filled.Lyrics,
                        null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("אין מילות שיר עדיין", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "ייבאו קובץ LRC והאפליקציה תסנכרן את השורות בזמן אמת לניגון.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }

    if (showEditDialog) {
        var draft by remember { mutableStateOf(raw) }
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text("עריכת מילות שיר (תומך LRC)") },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    placeholder = { Text("[00:12.50] שורה ראשונה...") },
                    minLines = 6,
                    maxLines = 10,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    onSavePlainLyrics(draft)
                    showEditDialog = false
                }) { Text("שמור") }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) { Text("ביטול") }
            }
        )
    }
}

@Composable
private fun QueuePane(
    queue: List<Track>,
    currentIndex: Int,
    handlers: TrackActionHandlers,
    onJumpToIndex: (Int) -> Unit,
    onMoveItem: (Int, Int) -> Unit,
    onRemoveItem: (Int) -> Unit
) {
    val itemHeightPx = with(LocalDensity.current) { 68.dp.toPx() }
    var draggingIdx by remember { mutableIntStateOf(-1) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = "גררו באמצעות ידית הגרירה כדי לסדר מחדש את התור",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
        LazyColumn(
            contentPadding = PaddingValues(bottom = 32.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            itemsIndexed(queue, key = { idx, t -> "${t.id}_$idx" }) { index, track ->
                val isDragging = index == draggingIdx
                val isCurrent = index == currentIndex
                var menuOpen by remember { mutableStateOf(false) }

                Surface(
                    color = when {
                        isDragging -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        isCurrent -> MaterialTheme.colorScheme.surfaceVariant
                        else -> MaterialTheme.colorScheme.background.copy(alpha = 0.4f)
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 3.dp)
                        .zIndex(if (isDragging) 1f else 0f)
                        .offset {
                            IntOffset(0, if (isDragging) dragOffsetY.roundToInt() else 0)
                        }
                        .clickable { onJumpToIndex(index) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .pointerInput(queue.size, index) {
                                    detectVerticalDragGestures(
                                        onDragStart = {
                                            draggingIdx = index
                                            dragOffsetY = 0f
                                        },
                                        onDragEnd = {
                                            draggingIdx = -1
                                            dragOffsetY = 0f
                                        },
                                        onDragCancel = {
                                            draggingIdx = -1
                                            dragOffsetY = 0f
                                        },
                                        onVerticalDrag = { _, dragAmount ->
                                            dragOffsetY += dragAmount
                                            if (dragOffsetY > itemHeightPx * 0.75f && draggingIdx < queue.lastIndex) {
                                                val target = draggingIdx + 1
                                                onMoveItem(draggingIdx, target)
                                                draggingIdx = target
                                                dragOffsetY -= itemHeightPx
                                            } else if (dragOffsetY < -itemHeightPx * 0.75f && draggingIdx > 0) {
                                                val target = draggingIdx - 1
                                                onMoveItem(draggingIdx, target)
                                                draggingIdx = target
                                                dragOffsetY += itemHeightPx
                                            }
                                        }
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Filled.DragHandle,
                                contentDescription = "גרור לסידור",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        ArtworkImage(
                            albumId = track.albumId,
                            contentDescription = track.title,
                            modifier = Modifier.size(44.dp),
                            cornerRadius = 10.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                track.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                track.artist,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Box {
                            IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(40.dp)) {
                                Icon(Icons.Filled.MoreVert, contentDescription = "אפשרויות")
                            }
                            TrackOverflowMenu(
                                expanded = menuOpen,
                                onDismiss = { menuOpen = false },
                                isLiked = track.isLiked,
                                onPlay = { onJumpToIndex(index) },
                                onPlayNext = { handlers.onPlayNext(track) },
                                onAddToQueue = { handlers.onAddToQueue(track) },
                                onToggleLike = { handlers.onToggleLike(track) },
                                onAddToPlaylist = { handlers.onAddToPlaylist(track) },
                                onRateArtistAndTags = { handlers.onRateArtistAndTags(track) },
                                onEditTags = { handlers.onEditTags(track) },
                                onImportLyrics = { handlers.onImportLyrics(track) },
                                extraActionLabel = "הסר מהתור",
                                onExtraAction = { onRemoveItem(index) }
                            )
                        }

                        IconButton(onClick = { onRemoveItem(index) }, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.Filled.Close, contentDescription = "הסר", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

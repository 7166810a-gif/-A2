package com.example.playback

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.data.model.Track
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PlaybackUiState(
    val currentTrack: Track? = null,
    val queue: List<Track> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val playbackSpeed: Float = 1.0f,
    val pitchSemitones: Int = 0, // -6..+6 semitones
    val sleepTimerRemainingMs: Long? = null,
    val stopAtTrackEnd: Boolean = false
)

class PlaybackManager(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onTrackPlayed: (Track) -> Unit,
    private val onTrackSkipped: (Track) -> Unit
) {
    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var tickerJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var trackMap: Map<Long, Track> = emptyMap()
    private var lastObservedTrack: Track? = null
    private var maxObservedPositionMs: Long = 0L
    private var playRecordedForCurrent = false

    fun connect() {
        if (controllerFuture != null) return
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        controllerFuture = future
        future.addListener({
            runCatching {
                val ctrl = future.get()
                controller = ctrl
                attachPlayerListener(ctrl)
                syncFromController(ctrl)
                startTicker()
            }
        }, ContextCompat.getMainExecutor(context))
    }

    fun disconnect() {
        tickerJob?.cancel()
        tickerJob = null
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        controller = null
    }

    fun updateTrackCatalog(tracks: List<Track>) {
        trackMap = tracks.associateBy { it.id }
        _state.update { st ->
            val updatedQueue = st.queue.mapNotNull { trackMap[it.id] ?: it }
            val updatedCurrent = st.currentTrack?.let { trackMap[it.id] ?: it }
            st.copy(queue = updatedQueue, currentTrack = updatedCurrent)
        }
    }

    fun playTracks(tracks: List<Track>, startIndex: Int = 0) {
        if (tracks.isEmpty()) return
        val safeIndex = startIndex.coerceIn(0, tracks.lastIndex)
        val ctrl = controller ?: return

        val mediaItems = tracks.map { it.toMediaItem() }
        ctrl.setMediaItems(mediaItems, safeIndex, 0L)
        ctrl.prepare()
        ctrl.play()

        lastObservedTrack = tracks[safeIndex]
        maxObservedPositionMs = 0L
        playRecordedForCurrent = false

        _state.update {
            it.copy(
                queue = tracks,
                currentIndex = safeIndex,
                currentTrack = tracks[safeIndex],
                isPlaying = true,
                durationMs = tracks[safeIndex].durationMs,
                positionMs = 0L
            )
        }
    }

    fun playNext(track: Track) {
        val ctrl = controller
        val currentQueue = _state.value.queue.toMutableList()
        if (ctrl == null || currentQueue.isEmpty()) {
            playTracks(listOf(track), 0)
            return
        }
        val insertIdx = (_state.value.currentIndex + 1).coerceIn(0, currentQueue.size)
        currentQueue.add(insertIdx, track)
        ctrl.addMediaItem(insertIdx, track.toMediaItem())
        _state.update { it.copy(queue = currentQueue) }
    }

    fun addToQueue(track: Track) {
        val ctrl = controller
        val currentQueue = _state.value.queue.toMutableList()
        if (ctrl == null || currentQueue.isEmpty()) {
            playTracks(listOf(track), 0)
            return
        }
        currentQueue.add(track)
        ctrl.addMediaItem(track.toMediaItem())
        _state.update { it.copy(queue = currentQueue) }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val ctrl = controller ?: return
        val currentQueue = _state.value.queue.toMutableList()
        if (fromIndex !in currentQueue.indices || toIndex !in currentQueue.indices || fromIndex == toIndex) return

        val item = currentQueue.removeAt(fromIndex)
        currentQueue.add(toIndex, item)
        ctrl.moveMediaItem(fromIndex, toIndex)

        _state.update {
            it.copy(
                queue = currentQueue,
                currentIndex = ctrl.currentMediaItemIndex
            )
        }
    }

    fun removeQueueItem(index: Int) {
        val ctrl = controller ?: return
        val currentQueue = _state.value.queue.toMutableList()
        if (index !in currentQueue.indices) return
        currentQueue.removeAt(index)
        ctrl.removeMediaItem(index)
        _state.update {
            val newIndex = ctrl.currentMediaItemIndex
            it.copy(
                queue = currentQueue,
                currentIndex = newIndex,
                currentTrack = currentQueue.getOrNull(newIndex)
            )
        }
    }

    fun jumpToQueueIndex(index: Int) {
        val ctrl = controller ?: return
        if (index !in _state.value.queue.indices) return
        ctrl.seekToDefaultPosition(index)
        ctrl.play()
    }

    fun togglePlayPause() {
        val ctrl = controller ?: return
        if (ctrl.isPlaying) ctrl.pause() else ctrl.play()
    }

    fun next(userInitiated: Boolean = true) {
        val ctrl = controller ?: return
        if (userInitiated) {
            checkAndRecordSkip()
        }
        if (ctrl.hasNextMediaItem()) {
            ctrl.seekToNextMediaItem()
            ctrl.play()
        }
    }

    fun previous() {
        val ctrl = controller ?: return
        if (ctrl.currentPosition > 3500L || !ctrl.hasPreviousMediaItem()) {
            ctrl.seekTo(0L)
        } else {
            ctrl.seekToPreviousMediaItem()
        }
    }

    fun seekTo(positionMs: Long) {
        controller?.seekTo(positionMs.coerceAtLeast(0L))
        _state.update { it.copy(positionMs = positionMs.coerceAtLeast(0L)) }
    }

    fun seekBy(deltaMs: Long) {
        val ctrl = controller ?: return
        val target = (ctrl.currentPosition + deltaMs).coerceIn(0L, ctrl.duration.coerceAtLeast(0L))
        ctrl.seekTo(target)
        _state.update { it.copy(positionMs = target) }
    }

    fun toggleShuffle() {
        val ctrl = controller ?: return
        ctrl.shuffleModeEnabled = !ctrl.shuffleModeEnabled
        _state.update { it.copy(shuffleEnabled = ctrl.shuffleModeEnabled) }
    }

    fun cycleRepeat() {
        val ctrl = controller ?: return
        ctrl.repeatMode = when (ctrl.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        _state.update { it.copy(repeatMode = ctrl.repeatMode) }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        val pitchFactor = java.lang.Math.pow(2.0, _state.value.pitchSemitones / 12.0).toFloat()
        controller?.playbackParameters = androidx.media3.common.PlaybackParameters(clamped, pitchFactor)
        _state.update { it.copy(playbackSpeed = clamped) }
    }

    fun setPitchSemitones(semitones: Int) {
        val clamped = semitones.coerceIn(-6, 6)
        val pitchFactor = java.lang.Math.pow(2.0, clamped / 12.0).toFloat()
        val curSpeed = _state.value.playbackSpeed
        controller?.playbackParameters = androidx.media3.common.PlaybackParameters(curSpeed, pitchFactor)
        _state.update { it.copy(pitchSemitones = clamped) }
    }

    fun setStopAtTrackEnd(stop: Boolean) {
        _state.update { it.copy(stopAtTrackEnd = stop) }
    }

    fun startSleepTimer(minutes: Int) {
        sleepTimerJob?.cancel()
        if (minutes <= 0) {
            _state.update { it.copy(sleepTimerRemainingMs = null) }
            return
        }
        val totalMs = minutes * 60_000L
        _state.update { it.copy(sleepTimerRemainingMs = totalMs) }
        sleepTimerJob = scope.launch(Dispatchers.Main) {
            var remaining = totalMs
            while (remaining > 0L && isActive) {
                delay(1000L)
                remaining = (remaining - 1000L).coerceAtLeast(0L)
                _state.update { it.copy(sleepTimerRemainingMs = remaining) }
            }
            if (isActive && remaining == 0L) {
                controller?.pause()
                _state.update { it.copy(sleepTimerRemainingMs = null, isPlaying = false) }
            }
        }
    }

    fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        _state.update { it.copy(sleepTimerRemainingMs = null) }
    }

    private fun checkAndRecordSkip() {
        val prev = lastObservedTrack ?: return
        val dur = prev.durationMs.coerceAtLeast(1L)
        if (!playRecordedForCurrent && maxObservedPositionMs in 1500L until minOf(25_000L, (dur * 0.35f).toLong())) {
            onTrackSkipped(prev)
        }
    }

    private fun attachPlayerListener(ctrl: MediaController) {
        ctrl.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _state.update { it.copy(isPlaying = isPlaying) }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_SEEK) {
                    checkAndRecordSkip()
                } else if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO && _state.value.stopAtTrackEnd) {
                    ctrl.pause()
                    _state.update { it.copy(isPlaying = false, stopAtTrackEnd = false) }
                }
                syncFromController(ctrl)
                lastObservedTrack = _state.value.currentTrack
                maxObservedPositionMs = 0L
                playRecordedForCurrent = false
            }

            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                _state.update { it.copy(shuffleEnabled = shuffleModeEnabled) }
            }

            override fun onRepeatModeChanged(repeatMode: Int) {
                _state.update { it.copy(repeatMode = repeatMode) }
            }
        })
    }

    private fun syncFromController(ctrl: MediaController) {
        val idx = ctrl.currentMediaItemIndex
        val currentId = ctrl.currentMediaItem?.mediaId?.toLongOrNull()
        val resolvedCurrent = currentId?.let { trackMap[it] } ?: _state.value.queue.getOrNull(idx)
        _state.update {
            it.copy(
                currentIndex = idx,
                currentTrack = resolvedCurrent,
                isPlaying = ctrl.isPlaying,
                durationMs = ctrl.duration.takeIf { d -> d > 0 } ?: resolvedCurrent?.durationMs ?: 0L,
                positionMs = ctrl.currentPosition.coerceAtLeast(0L),
                shuffleEnabled = ctrl.shuffleModeEnabled,
                repeatMode = ctrl.repeatMode
            )
        }
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch(Dispatchers.Main) {
            while (isActive) {
                val ctrl = controller
                if (ctrl != null && ctrl.isPlaying) {
                    val pos = ctrl.currentPosition.coerceAtLeast(0L)
                    val dur = ctrl.duration.takeIf { d -> d > 0 } ?: _state.value.currentTrack?.durationMs ?: 0L
                    if (pos > maxObservedPositionMs) maxObservedPositionMs = pos

                    val activeTrack = _state.value.currentTrack
                    if (!playRecordedForCurrent && activeTrack != null &&
                        (pos >= 22_000L || (dur > 0 && pos >= dur * 0.45f))
                    ) {
                        playRecordedForCurrent = true
                        onTrackPlayed(activeTrack)
                    }

                    _state.update { it.copy(positionMs = pos, durationMs = dur) }
                }
                delay(350L)
            }
        }
    }

    private fun Track.toMediaItem(): MediaItem {
        val artUri = if (albumId > 0L) Uri.parse("content://media/external/audio/albumart/$albumId") else null
        val extras = Bundle().apply {
            putLong(PlaybackService.EXTRA_TRACK_ID, id)
            if (loudnessDb != null) {
                putFloat(PlaybackService.EXTRA_LOUDNESS_DB, loudnessDb)
            }
        }
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .setArtworkUri(artUri)
            .setExtras(extras)
            .build()

        return MediaItem.Builder()
            .setMediaId(id.toString())
            .setUri(contentUri)
            .setMediaMetadata(metadata)
            .build()
    }
}

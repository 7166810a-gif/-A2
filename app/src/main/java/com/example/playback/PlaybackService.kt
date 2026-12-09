package com.example.playback

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioManager
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.glance.appwidget.updateAll
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.example.MainActivity
import com.example.data.local.RhythmDatabase
import com.example.data.local.SettingsRepository
import com.example.data.model.AppSettings
import com.example.widget.RhythmWidget
import com.example.widget.RhythmWidgetStateStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream

class PlaybackService : MediaSessionService() {

    companion object {
        const val ACTION_WIDGET_PLAY_PAUSE = "com.example.rhythm.ACTION_WIDGET_PLAY_PAUSE"
        const val ACTION_WIDGET_NEXT = "com.example.rhythm.ACTION_WIDGET_NEXT"
        const val ACTION_WIDGET_PREV = "com.example.rhythm.ACTION_WIDGET_PREV"
        const val EXTRA_LOUDNESS_DB = "extra_loudness_db"
        const val EXTRA_TRACK_ID = "extra_track_id"
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var player: ExoPlayer
    private var mediaSession: MediaSession? = null
    private val effectsController = AudioEffectsController()
    private lateinit var settingsRepository: SettingsRepository
    private var currentSettings: AppSettings = AppSettings()

    private lateinit var audioManager: AudioManager
    private var pausedByZeroVolume = false
    private var volumeReceiverRegistered = false

    private val volumeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            handleVolumeCheck()
        }
    }

    private val volumeObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            super.onChange(selfChange)
            handleVolumeCheck()
        }
    }

    override fun onCreate() {
        super.onCreate()
        settingsRepository = SettingsRepository(this)
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        player = ExoPlayer.Builder(this)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val sessionActivityPendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivityPendingIntent)
            .build()

        player.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                effectsController.attachToSession(audioSessionId)
                applyCurrentEffects()
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                applyVolumeNormalizationForCurrentItem()
                syncWidgetState()
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying) {
                    pausedByZeroVolume = false
                }
                syncWidgetState()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    if (player.audioSessionId > 0) {
                        effectsController.attachToSession(player.audioSessionId)
                        applyCurrentEffects()
                    }
                    applyVolumeNormalizationForCurrentItem()
                }
            }
        })

        serviceScope.launch {
            settingsRepository.settingsFlow.collectLatest { settings ->
                currentSettings = settings
                applyCurrentEffects()
                applyVolumeNormalizationForCurrentItem()
            }
        }

        registerVolumeMonitors()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_WIDGET_PLAY_PAUSE -> {
                if (player.isPlaying) player.pause() else if (player.mediaItemCount > 0) player.play()
                syncWidgetState()
            }
            ACTION_WIDGET_NEXT -> {
                if (player.hasNextMediaItem()) player.seekToNextMediaItem()
                syncWidgetState()
            }
            ACTION_WIDGET_PREV -> {
                if (player.currentPosition > 3500L || !player.hasPreviousMediaItem()) {
                    player.seekTo(0L)
                } else {
                    player.seekToPreviousMediaItem()
                }
                syncWidgetState()
            }
        }
        return super.onStartCommand(intent, flags, startId)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onDestroy() {
        unregisterVolumeMonitors()
        effectsController.release()
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun applyCurrentEffects() {
        effectsController.applyEqualizer(
            enabled = currentSettings.eqEnabled,
            bandsMb = currentSettings.eqBandLevelsMb,
            bassBoostStrength = currentSettings.bassBoostStrength,
            virtualizerStrength = currentSettings.virtualizerStrength,
            reverbPreset = currentSettings.reverbPreset
        )
    }

    private fun applyVolumeNormalizationForCurrentItem() {
        val extras = player.currentMediaItem?.mediaMetadata?.extras
        val trackId = extras?.getLong(EXTRA_TRACK_ID, -1L) ?: -1L
        val directLoudness = if (extras != null && extras.containsKey(EXTRA_LOUDNESS_DB)) {
            extras.getFloat(EXTRA_LOUDNESS_DB)
        } else null

        if (directLoudness != null) {
            effectsController.applyVolumeNormalization(
                player = player,
                enabled = currentSettings.volumeNormalizationEnabled,
                trackLoudnessDb = directLoudness
            )
        } else if (trackId > 0L) {
            serviceScope.launch(Dispatchers.IO) {
                val analysis = RhythmDatabase.getInstance(applicationContext)
                    .rhythmDao()
                    .getAllAnalysisOnce()
                    .firstOrNull { it.trackId == trackId }
                launch(Dispatchers.Main) {
                    effectsController.applyVolumeNormalization(
                        player = player,
                        enabled = currentSettings.volumeNormalizationEnabled,
                        trackLoudnessDb = analysis?.loudnessDb
                    )
                }
            }
        } else {
            effectsController.applyVolumeNormalization(player, currentSettings.volumeNormalizationEnabled, null)
        }
    }

    private fun registerVolumeMonitors() {
        val filter = IntentFilter("android.media.VOLUME_CHANGED_ACTION")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(volumeReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(volumeReceiver, filter)
        }
        volumeReceiverRegistered = true
        contentResolver.registerContentObserver(
            Settings.System.CONTENT_URI,
            true,
            volumeObserver
        )
    }

    private fun unregisterVolumeMonitors() {
        if (volumeReceiverRegistered) {
            runCatching { unregisterReceiver(volumeReceiver) }
            volumeReceiverRegistered = false
        }
        runCatching { contentResolver.unregisterContentObserver(volumeObserver) }
    }

    private fun handleVolumeCheck() {
        if (!currentSettings.pauseAtZeroVolume) {
            pausedByZeroVolume = false
            return
        }
        val vol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        if (vol == 0 && player.isPlaying) {
            pausedByZeroVolume = true
            player.pause()
        } else if (vol > 0 && pausedByZeroVolume && !player.isPlaying && player.mediaItemCount > 0) {
            pausedByZeroVolume = false
            player.play()
        }
    }

    private fun syncWidgetState() {
        val item = player.currentMediaItem
        val title = item?.mediaMetadata?.title?.toString().orEmpty().ifBlank { "Rhythm" }
        val artist = item?.mediaMetadata?.artist?.toString().orEmpty().ifBlank { "בחר שיר להאזנה" }
        val artworkUri = item?.mediaMetadata?.artworkUri?.toString()
        val mediaUri = item?.localConfiguration?.uri?.toString()
        val isPlaying = player.isPlaying

        serviceScope.launch(Dispatchers.IO) {
            val cachedArtPath = cacheWidgetArtwork(artworkUri, mediaUri)
            RhythmWidgetStateStore.saveState(
                context = applicationContext,
                title = title,
                artist = artist,
                isPlaying = isPlaying,
                artworkPath = cachedArtPath
            )
            RhythmWidget().updateAll(applicationContext)
        }
    }

    private fun cacheWidgetArtwork(artworkUri: String?, mediaUri: String?): String? {
        val outFile = File(cacheDir, "widget_art.jpg")
        val bitmap: Bitmap? = runCatching {
            if (!artworkUri.isNullOrBlank()) {
                contentResolver.openInputStream(Uri.parse(artworkUri))?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
            } else null
        }.getOrNull() ?: runCatching {
            if (!mediaUri.isNullOrBlank()) {
                val retriever = MediaMetadataRetriever()
                retriever.setDataSource(applicationContext, Uri.parse(mediaUri))
                val bytes = retriever.embeddedPicture
                retriever.release()
                if (bytes != null) BitmapFactory.decodeByteArray(bytes, 0, bytes.size) else null
            } else null
        }.getOrNull()

        return if (bitmap != null) {
            val scaled = Bitmap.createScaledBitmap(bitmap, 240, 240, true)
            FileOutputStream(outFile).use { fos ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 85, fos)
            }
            outFile.absolutePath
        } else {
            if (outFile.exists()) outFile.delete()
            null
        }
    }
}

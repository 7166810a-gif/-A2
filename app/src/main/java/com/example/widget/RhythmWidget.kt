package com.example.widget

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.example.MainActivity
import com.example.R
import com.example.playback.PlaybackService
import kotlinx.coroutines.flow.first
import java.io.File

private val Context.widgetDataStore by preferencesDataStore(name = "rhythm_widget_state")

data class WidgetPlaybackSnapshot(
    val title: String,
    val artist: String,
    val isPlaying: Boolean,
    val artworkPath: String?
)

object RhythmWidgetStateStore {
    private val KEY_TITLE = stringPreferencesKey("widget_title")
    private val KEY_ARTIST = stringPreferencesKey("widget_artist")
    private val KEY_PLAYING = booleanPreferencesKey("widget_playing")
    private val KEY_ART_PATH = stringPreferencesKey("widget_art_path")

    suspend fun saveState(
        context: Context,
        title: String,
        artist: String,
        isPlaying: Boolean,
        artworkPath: String?
    ) {
        context.widgetDataStore.edit { prefs ->
            prefs[KEY_TITLE] = title
            prefs[KEY_ARTIST] = artist
            prefs[KEY_PLAYING] = isPlaying
            if (artworkPath != null) prefs[KEY_ART_PATH] = artworkPath else prefs.remove(KEY_ART_PATH)
        }
    }

    suspend fun loadState(context: Context): WidgetPlaybackSnapshot {
        val prefs = context.widgetDataStore.data.first()
        return WidgetPlaybackSnapshot(
            title = prefs[KEY_TITLE] ?: "Rhythm",
            artist = prefs[KEY_ARTIST] ?: "לחצו לפתיחת הנגן",
            isPlaying = prefs[KEY_PLAYING] ?: false,
            artworkPath = prefs[KEY_ART_PATH]
        )
    }
}

class RhythmWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = RhythmWidgetStateStore.loadState(context)
        val bitmap = snapshot.artworkPath
            ?.takeIf { File(it).exists() }
            ?.let { runCatching { BitmapFactory.decodeFile(it) }.getOrNull() }

        provideContent {
            WidgetContent(snapshot = snapshot, artBitmap = bitmap)
        }
    }

    @Composable
    private fun WidgetContent(snapshot: WidgetPlaybackSnapshot, artBitmap: android.graphics.Bitmap?) {
        val bgColor = ColorProvider(Color(0xFF141724))
        val textPrimary = ColorProvider(Color(0xFFF6F7FB))
        val textSecondary = ColorProvider(Color(0xFFB3B9CC))
        val accentColor = ColorProvider(Color(0xFFF5A623))
        val controlBg = ColorProvider(Color(0xFF23283D))

        Row(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(bgColor)
                .cornerRadius(20.dp)
                .padding(12.dp)
                .clickable(actionStartActivity<MainActivity>()),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val artProvider = if (artBitmap != null) {
                ImageProvider(artBitmap)
            } else {
                ImageProvider(R.drawable.img_default_album_art)
            }

            Image(
                provider = artProvider,
                contentDescription = "עטיפת השיר",
                contentScale = ContentScale.Crop,
                modifier = GlanceModifier
                    .size(64.dp)
                    .cornerRadius(14.dp)
            )

            Spacer(modifier = GlanceModifier.width(12.dp))

            Column(
                modifier = GlanceModifier.defaultWeight(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = snapshot.title,
                    maxLines = 1,
                    style = TextStyle(
                        color = textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
                Spacer(modifier = GlanceModifier.height(2.dp))
                Text(
                    text = snapshot.artist,
                    maxLines = 1,
                    style = TextStyle(
                        color = textSecondary,
                        fontSize = 12.sp
                    )
                )
                Spacer(modifier = GlanceModifier.height(8.dp))
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = GlanceModifier
                            .size(34.dp)
                            .background(controlBg)
                            .cornerRadius(17.dp)
                            .clickable(actionRunCallback<PrevTrackAction>()),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "⏮",
                            style = TextStyle(color = textPrimary, fontSize = 13.sp)
                        )
                    }
                    Spacer(modifier = GlanceModifier.width(8.dp))
                    Box(
                        modifier = GlanceModifier
                            .size(38.dp)
                            .background(accentColor)
                            .cornerRadius(19.dp)
                            .clickable(actionRunCallback<PlayPauseAction>()),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (snapshot.isPlaying) "⏸" else "▶",
                            style = TextStyle(
                                color = ColorProvider(Color(0xFF11131C)),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                    Spacer(modifier = GlanceModifier.width(8.dp))
                    Box(
                        modifier = GlanceModifier
                            .size(34.dp)
                            .background(controlBg)
                            .cornerRadius(17.dp)
                            .clickable(actionRunCallback<NextTrackAction>()),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "⏭",
                            style = TextStyle(color = textPrimary, fontSize = 13.sp)
                        )
                    }
                }
            }
        }
    }
}

class RhythmWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = RhythmWidget()
}

class PlayPauseAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val intent = Intent(context, PlaybackService::class.java).apply {
            action = PlaybackService.ACTION_WIDGET_PLAY_PAUSE
        }
        runCatching { context.startService(intent) }
    }
}

class NextTrackAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val intent = Intent(context, PlaybackService::class.java).apply {
            action = PlaybackService.ACTION_WIDGET_NEXT
        }
        runCatching { context.startService(intent) }
    }
}

class PrevTrackAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val intent = Intent(context, PlaybackService::class.java).apply {
            action = PlaybackService.ACTION_WIDGET_PREV
        }
        runCatching { context.startService(intent) }
    }
}

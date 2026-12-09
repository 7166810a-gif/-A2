package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppSettings
import com.example.data.model.HomeShelfType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "rhythm_settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val VOLUME_NORMALIZATION = booleanPreferencesKey("volume_normalization")
        val PAUSE_AT_ZERO_VOLUME = booleanPreferencesKey("pause_at_zero_volume")
        val SHOW_SEEK_BUTTONS = booleanPreferencesKey("show_seek_buttons")
        val WRITE_TAGS_TO_FILES = booleanPreferencesKey("write_tags_to_files")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val VISIBLE_HOME_SHELVES = stringSetPreferencesKey("visible_home_shelves")
        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val EQ_PRESET_NAME = stringPreferencesKey("eq_preset_name")
        val EQ_BANDS_CSV = stringPreferencesKey("eq_bands_csv")
        val BASS_BOOST = intPreferencesKey("bass_boost")
        val VIRTUALIZER = intPreferencesKey("virtualizer")
        val REVERB_PRESET = intPreferencesKey("reverb_preset")
        val ACCENT_THEME_ID = stringPreferencesKey("accent_theme_id")
        val LYRICS_FONT_SIZE_ID = stringPreferencesKey("lyrics_font_size_id")
        val STOP_AT_TRACK_END = booleanPreferencesKey("stop_at_track_end")
        val HIDE_DISLIKED = booleanPreferencesKey("hide_disliked")
        val PREFERRED_VIBES_CSV = stringPreferencesKey("preferred_vibes_csv")
        val PREFERRED_BPM_CATEGORY = stringPreferencesKey("preferred_bpm_category")
    }

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        val shelfNames = prefs[Keys.VISIBLE_HOME_SHELVES]
        val shelves = if (shelfNames == null) {
            HomeShelfType.entries.toSet()
        } else {
            shelfNames.mapNotNull { runCatching { HomeShelfType.valueOf(it) }.getOrNull() }.toSet()
        }

        val bandsCsv = prefs[Keys.EQ_BANDS_CSV] ?: "0,0,0,0,0"
        val bands = bandsCsv.split(",").mapNotNull { it.trim().toIntOrNull() }
            .ifEmpty { listOf(0, 0, 0, 0, 0) }

        AppSettings(
            volumeNormalizationEnabled = prefs[Keys.VOLUME_NORMALIZATION] ?: true,
            pauseAtZeroVolume = prefs[Keys.PAUSE_AT_ZERO_VOLUME] ?: true,
            showSeekButtons = prefs[Keys.SHOW_SEEK_BUTTONS] ?: true,
            writeTagsToFiles = prefs[Keys.WRITE_TAGS_TO_FILES] ?: false,
            darkTheme = prefs[Keys.DARK_THEME] ?: true,
            visibleHomeShelves = shelves,
            eqEnabled = prefs[Keys.EQ_ENABLED] ?: false,
            eqPresetName = prefs[Keys.EQ_PRESET_NAME] ?: "רגיל",
            eqBandLevelsMb = bands,
            bassBoostStrength = prefs[Keys.BASS_BOOST] ?: 0,
            virtualizerStrength = prefs[Keys.VIRTUALIZER] ?: 0,
            reverbPreset = prefs[Keys.REVERB_PRESET] ?: 0,
            accentThemeId = prefs[Keys.ACCENT_THEME_ID] ?: "gold",
            lyricsFontSizeId = prefs[Keys.LYRICS_FONT_SIZE_ID] ?: "MEDIUM",
            stopAtTrackEnd = prefs[Keys.STOP_AT_TRACK_END] ?: false,
            hideDislikedFromLibrary = prefs[Keys.HIDE_DISLIKED] ?: false,
            preferredVibesCsv = prefs[Keys.PREFERRED_VIBES_CSV] ?: "",
            preferredBpmCategory = prefs[Keys.PREFERRED_BPM_CATEGORY] ?: "ALL"
        )
    }

    suspend fun setVolumeNormalization(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.VOLUME_NORMALIZATION] = enabled }
    }

    suspend fun setPauseAtZeroVolume(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.PAUSE_AT_ZERO_VOLUME] = enabled }
    }

    suspend fun setShowSeekButtons(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.SHOW_SEEK_BUTTONS] = enabled }
    }

    suspend fun setWriteTagsToFiles(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.WRITE_TAGS_TO_FILES] = enabled }
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.DARK_THEME] = enabled }
    }

    suspend fun toggleHomeShelf(shelf: HomeShelfType, visible: Boolean) {
        context.settingsDataStore.edit { prefs ->
            val current = prefs[Keys.VISIBLE_HOME_SHELVES]
                ?.mapNotNull { runCatching { HomeShelfType.valueOf(it) }.getOrNull() }
                ?.toMutableSet()
                ?: HomeShelfType.entries.toMutableSet()
            if (visible) current.add(shelf) else current.remove(shelf)
            prefs[Keys.VISIBLE_HOME_SHELVES] = current.map { it.name }.toSet()
        }
    }

    suspend fun updateEqualizer(
        enabled: Boolean,
        presetName: String,
        bandsMb: List<Int>,
        bassBoost: Int,
        virtualizer: Int,
        reverbPreset: Int = 0
    ) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.EQ_ENABLED] = enabled
            prefs[Keys.EQ_PRESET_NAME] = presetName
            prefs[Keys.EQ_BANDS_CSV] = bandsMb.joinToString(",")
            prefs[Keys.BASS_BOOST] = bassBoost.coerceIn(0, 1000)
            prefs[Keys.VIRTUALIZER] = virtualizer.coerceIn(0, 1000)
            prefs[Keys.REVERB_PRESET] = reverbPreset.coerceIn(0, 4)
        }
    }

    suspend fun setAccentTheme(themeId: String) {
        context.settingsDataStore.edit { it[Keys.ACCENT_THEME_ID] = themeId }
    }

    suspend fun setLyricsFontSize(fontSizeId: String) {
        context.settingsDataStore.edit { it[Keys.LYRICS_FONT_SIZE_ID] = fontSizeId }
    }

    suspend fun setStopAtTrackEnd(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.STOP_AT_TRACK_END] = enabled }
    }

    suspend fun setHideDislikedFromLibrary(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.HIDE_DISLIKED] = enabled }
    }

    suspend fun setPreferredVibes(vibes: List<String>) {
        context.settingsDataStore.edit { it[Keys.PREFERRED_VIBES_CSV] = vibes.distinct().joinToString(",") }
    }

    suspend fun setPreferredBpmCategory(category: String) {
        context.settingsDataStore.edit { it[Keys.PREFERRED_BPM_CATEGORY] = category }
    }
}

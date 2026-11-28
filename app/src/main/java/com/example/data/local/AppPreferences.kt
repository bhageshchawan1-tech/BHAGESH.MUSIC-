package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AudioQuality
import com.example.data.model.RepeatModeOption
import com.example.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "bhagesh_music_prefs")

data class UserSettingsState(
    val lastSongId: String = "",
    val lastPositionMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatModeOption = RepeatModeOption.OFF,
    val volume: Float = 1.0f,
    val eqEnabled: Boolean = true,
    val bassBoostStrength: Int = 350,
    val eqPresetName: String = "Studio Signature",
    val eqBandLevels: List<Int> = listOf(200, 100, 0, 150, 250),
    val crossfadeSeconds: Int = 3,
    val gaplessPlayback: Boolean = true,
    val streamingQuality: AudioQuality = AudioQuality.HIGH,
    val downloadQuality: AudioQuality = AudioQuality.HIGH,
    val wifiOnlyDownloads: Boolean = false,
    val dataSaver: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val preferredLanguage: String = "All Languages",
    val notificationsEnabled: Boolean = true,
    val localMembershipTier: String = "free"
)

class AppPreferences(private val context: Context) {

    private object Keys {
        val LAST_SONG_ID = stringPreferencesKey("last_song_id")
        val LAST_POSITION_MS = longPreferencesKey("last_position_ms")
        val SHUFFLE = booleanPreferencesKey("shuffle_enabled")
        val REPEAT_MODE = stringPreferencesKey("repeat_mode")
        val VOLUME = floatPreferencesKey("volume")
        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val BASS_BOOST = intPreferencesKey("bass_boost")
        val EQ_PRESET = stringPreferencesKey("eq_preset")
        val EQ_BANDS = stringPreferencesKey("eq_bands")
        val CROSSFADE_SEC = intPreferencesKey("crossfade_sec")
        val GAPLESS = booleanPreferencesKey("gapless")
        val STREAMING_QUALITY = stringPreferencesKey("streaming_quality")
        val DOWNLOAD_QUALITY = stringPreferencesKey("download_quality")
        val WIFI_ONLY = booleanPreferencesKey("wifi_only_downloads")
        val DATA_SAVER = booleanPreferencesKey("data_saver")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val PREFERRED_LANGUAGE = stringPreferencesKey("preferred_language")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val LOCAL_MEMBERSHIP = stringPreferencesKey("local_membership_tier")
    }

    val settingsFlow: Flow<UserSettingsState> = context.dataStore.data.map { prefs ->
        val rawBands = prefs[Keys.EQ_BANDS]?.split(",")?.mapNotNull { it.toIntOrNull() }
        UserSettingsState(
            lastSongId = prefs[Keys.LAST_SONG_ID] ?: "",
            lastPositionMs = prefs[Keys.LAST_POSITION_MS] ?: 0L,
            shuffleEnabled = prefs[Keys.SHUFFLE] ?: false,
            repeatMode = enumValues<RepeatModeOption>().firstOrNull {
                it.name == prefs[Keys.REPEAT_MODE]
            } ?: RepeatModeOption.OFF,
            volume = prefs[Keys.VOLUME] ?: 1.0f,
            eqEnabled = prefs[Keys.EQ_ENABLED] ?: true,
            bassBoostStrength = prefs[Keys.BASS_BOOST] ?: 350,
            eqPresetName = prefs[Keys.EQ_PRESET] ?: "Studio Signature",
            eqBandLevels = if (rawBands != null && rawBands.size == 5) rawBands else listOf(200, 100, 0, 150, 250),
            crossfadeSeconds = prefs[Keys.CROSSFADE_SEC] ?: 3,
            gaplessPlayback = prefs[Keys.GAPLESS] ?: true,
            streamingQuality = enumValues<AudioQuality>().firstOrNull {
                it.name == prefs[Keys.STREAMING_QUALITY]
            } ?: AudioQuality.HIGH,
            downloadQuality = enumValues<AudioQuality>().firstOrNull {
                it.name == prefs[Keys.DOWNLOAD_QUALITY]
            } ?: AudioQuality.HIGH,
            wifiOnlyDownloads = prefs[Keys.WIFI_ONLY] ?: false,
            dataSaver = prefs[Keys.DATA_SAVER] ?: false,
            themeMode = enumValues<ThemeMode>().firstOrNull {
                it.name == prefs[Keys.THEME_MODE]
            } ?: ThemeMode.DARK,
            preferredLanguage = prefs[Keys.PREFERRED_LANGUAGE] ?: "All Languages",
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            localMembershipTier = prefs[Keys.LOCAL_MEMBERSHIP] ?: "free"
        )
    }

    suspend fun savePlaybackPosition(songId: String, positionMs: Long) {
        context.dataStore.edit {
            it[Keys.LAST_SONG_ID] = songId
            it[Keys.LAST_POSITION_MS] = positionMs.coerceAtLeast(0L)
        }
    }

    suspend fun setShuffleEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SHUFFLE] = enabled }
    }

    suspend fun setRepeatMode(mode: RepeatModeOption) {
        context.dataStore.edit { it[Keys.REPEAT_MODE] = mode.name }
    }

    suspend fun setVolume(volume: Float) {
        context.dataStore.edit { it[Keys.VOLUME] = volume.coerceIn(0f, 1f) }
    }

    suspend fun setEqualizer(enabled: Boolean, presetName: String, bands: List<Int>, bassStrength: Int) {
        context.dataStore.edit {
            it[Keys.EQ_ENABLED] = enabled
            it[Keys.EQ_PRESET] = presetName
            it[Keys.EQ_BANDS] = bands.joinToString(",")
            it[Keys.BASS_BOOST] = bassStrength.coerceIn(0, 1000)
        }
    }

    suspend fun setCrossfadeSeconds(seconds: Int) {
        context.dataStore.edit { it[Keys.CROSSFADE_SEC] = seconds.coerceIn(0, 12) }
    }

    suspend fun setGaplessPlayback(enabled: Boolean) {
        context.dataStore.edit { it[Keys.GAPLESS] = enabled }
    }

    suspend fun setStreamingQuality(quality: AudioQuality) {
        context.dataStore.edit { it[Keys.STREAMING_QUALITY] = quality.name }
    }

    suspend fun setDownloadQuality(quality: AudioQuality) {
        context.dataStore.edit { it[Keys.DOWNLOAD_QUALITY] = quality.name }
    }

    suspend fun setWifiOnlyDownloads(enabled: Boolean) {
        context.dataStore.edit { it[Keys.WIFI_ONLY] = enabled }
    }

    suspend fun setDataSaver(enabled: Boolean) {
        context.dataStore.edit {
            it[Keys.DATA_SAVER] = enabled
            if (enabled) {
                it[Keys.STREAMING_QUALITY] = AudioQuality.DATA_SAVER.name
            }
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setPreferredLanguage(language: String) {
        context.dataStore.edit { it[Keys.PREFERRED_LANGUAGE] = language }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }
}

package `in`.devh.mymusic.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

data class AppSettings(
    val audioQuality: String = "320kbps",
    val downloadQuality: String = "320kbps",
    val crossfadeDuration: Int = 0,
    val autoDownloadQueue: Boolean = false,
    val wifiOnlyDownload: Boolean = true,
    val cacheSizeLimit: Int = 500, // MB
    val themeMode: String = "system" // system, light, dark
)

class SettingsDataStore(private val context: Context) {

    private object PreferencesKeys {
        val AUDIO_QUALITY = stringPreferencesKey("audio_quality")
        val DOWNLOAD_QUALITY = stringPreferencesKey("download_quality")
        val CROSSFADE_DURATION = intPreferencesKey("crossfade_duration")
        val AUTO_DOWNLOAD_QUEUE = booleanPreferencesKey("auto_download_queue")
        val WIFI_ONLY_DOWNLOAD = booleanPreferencesKey("wifi_only_download")
        val CACHE_SIZE_LIMIT = intPreferencesKey("cache_size_limit")
        val THEME_MODE = stringPreferencesKey("theme_mode")
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            AppSettings(
                audioQuality = preferences[PreferencesKeys.AUDIO_QUALITY] ?: "320kbps",
                downloadQuality = preferences[PreferencesKeys.DOWNLOAD_QUALITY] ?: "320kbps",
                crossfadeDuration = preferences[PreferencesKeys.CROSSFADE_DURATION] ?: 0,
                autoDownloadQueue = preferences[PreferencesKeys.AUTO_DOWNLOAD_QUEUE] ?: false,
                wifiOnlyDownload = preferences[PreferencesKeys.WIFI_ONLY_DOWNLOAD] ?: true,
                cacheSizeLimit = preferences[PreferencesKeys.CACHE_SIZE_LIMIT] ?: 500,
                themeMode = preferences[PreferencesKeys.THEME_MODE] ?: "system"
            )
        }

    suspend fun updateAudioQuality(quality: String) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.AUDIO_QUALITY] = quality
        }
    }

    suspend fun updateDownloadQuality(quality: String) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.DOWNLOAD_QUALITY] = quality
        }
    }

    suspend fun updateCrossfadeDuration(duration: Int) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.CROSSFADE_DURATION] = duration
        }
    }

    suspend fun updateAutoDownloadQueue(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.AUTO_DOWNLOAD_QUEUE] = enabled
        }
    }

    suspend fun updateWifiOnlyDownload(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.WIFI_ONLY_DOWNLOAD] = enabled
        }
    }

    suspend fun updateCacheSizeLimit(limit: Int) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.CACHE_SIZE_LIMIT] = limit
        }
    }

    suspend fun updateThemeMode(mode: String) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.THEME_MODE] = mode
        }
    }
}


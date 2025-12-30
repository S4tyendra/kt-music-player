package `in`.devh.mymusic.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import `in`.devh.mymusic.data.local.AppSettings
import `in`.devh.mymusic.data.local.SettingsDataStore
import `in`.devh.mymusic.data.manager.CacheManager
import `in`.devh.mymusic.player.MusicController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsDataStore: SettingsDataStore,
    private val cacheManager: CacheManager,
    private val musicController: MusicController
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsDataStore.settingsFlow
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            AppSettings()
        )

    private val _cacheSize = MutableStateFlow(0L)
    val cacheSize: StateFlow<Long> = _cacheSize.asStateFlow()

    init {
        updateCacheSize()
    }

    private fun updateCacheSize() {
        viewModelScope.launch {
            _cacheSize.value = cacheManager.getCacheSize()
        }
    }

    fun updateAudioQuality(quality: String) {
        viewModelScope.launch {
            settingsDataStore.updateAudioQuality(quality)
        }
    }

    fun updateCrossfadeDuration(duration: Int) {
        viewModelScope.launch {
            settingsDataStore.updateCrossfadeDuration(duration)
            musicController.refreshCrossfadeSettings()
        }
    }

    fun updateAutoDownloadQueue(enabled: Boolean) {
        viewModelScope.launch {
            settingsDataStore.updateAutoDownloadQueue(enabled)
        }
    }

    fun updateDownloadQuality(quality: String) {
        viewModelScope.launch {
            settingsDataStore.updateDownloadQuality(quality)
        }
    }

    fun updateWifiOnlyDownload(enabled: Boolean) {
        viewModelScope.launch {
            settingsDataStore.updateWifiOnlyDownload(enabled)
        }
    }

    fun updateCacheSizeLimit(limit: Int) {
        viewModelScope.launch {
            settingsDataStore.updateCacheSizeLimit(limit)
        }
    }

    fun updateThemeMode(mode: String) {
        viewModelScope.launch {
            settingsDataStore.updateThemeMode(mode)
        }
    }

    fun clearCache() {
        viewModelScope.launch {
            cacheManager.clearAllCache()
            updateCacheSize()
        }
    }

    fun refreshCacheSize() {
        updateCacheSize()
    }
}


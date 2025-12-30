package `in`.devh.mymusic.player

import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton
import `in`.devh.mymusic.data.local.SettingsDataStore
import `in`.devh.mymusic.data.manager.CacheManager
import `in`.devh.mymusic.data.manager.DownloadManager
import `in`.devh.mymusic.data.model.Song
import `in`.devh.mymusic.data.model.Artist
import `in`.devh.mymusic.data.model.Artists
import `in`.devh.mymusic.data.model.DownloadUrl
import `in`.devh.mymusic.data.model.Image
import `in`.devh.mymusic.data.repository.MusicRepository

@Singleton
class MusicController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settingsDataStore: SettingsDataStore,
    private val cacheManager: CacheManager,
    private val downloadManager: DownloadManager,
    private val repository: MusicRepository
) {

    private var mediaControllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var crossfadeDuration: Int = 0
    private var crossfadeJob: Job? = null

    private val _musicState = MutableStateFlow(MusicState())
    val musicState: StateFlow<MusicState> = _musicState.asStateFlow()
    
    private val prefs: SharedPreferences = context.getSharedPreferences("music_prefs", Context.MODE_PRIVATE)
    private val gson = Gson()

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    init {
        val sessionToken = SessionToken(
            context,
            ComponentName(context, MusicService::class.java)
        )
        mediaControllerFuture = MediaController.Builder(context, sessionToken).buildAsync()
        mediaControllerFuture?.addListener({
            mediaController = mediaControllerFuture?.get()
            restoreQueue()
            setupPlayerListener()
            applyCrossfade()
        }, MoreExecutors.directExecutor())
    }

    private fun setupPlayerListener() {
        mediaController?.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                updateState()
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                updateState()
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                updateState()
                autoDownloadUpcoming()
                // Start crossfade for automatic transitions
                if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO && crossfadeDuration > 0) {
                    startCrossfadeIn()
                }
            }
            
            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int
            ) {
                updateState()
                // Monitor for approaching end of track to start crossfade out
                if (crossfadeDuration > 0) {
                    monitorCrossfade()
                }
            }
            
            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                android.util.Log.e("MusicController", "Playback error: ${error.message}")
                android.util.Log.e("MusicController", "Current song: ${_musicState.value.currentSong?.name}")
                android.util.Log.e("MusicController", "Song ID: ${_musicState.value.currentSong?.id}")
                android.util.Log.e("MusicController", "Download URL: ${_musicState.value.currentSong?.getDownloadUrl()}")
                android.util.Log.e("MusicController", "Song URL: ${_musicState.value.currentSong?.url}")
                updateState()
            }

            override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) {
                 updateState()
                 saveQueue()
            }
        })
        updateState()
        if (crossfadeDuration > 0) {
            monitorCrossfade()
        }
    }

    private fun monitorCrossfade() {
        if (crossfadeDuration <= 0) return

        crossfadeJob?.cancel()
        crossfadeJob = scope.launch {
            while (isActive) {
                mediaController?.let { player ->
                    val remaining = player.duration - player.currentPosition
                    if (remaining in 1..crossfadeDuration.toLong() && player.hasNextMediaItem()) {
                        // Start fade out
                        startCrossfadeOut(remaining)
                        return@launch
                    }
                }
                delay(100) // Check every 100ms
            }
        }
    }

    private fun startCrossfadeOut(remainingMs: Long) {
        scope.launch {
            val steps = 20
            val delayMs = remainingMs / steps
            mediaController?.let { player ->
                for (i in steps downTo 0) {
                    if (!isActive) break
                    val volume = i.toFloat() / steps
                    player.volume = volume
                    delay(delayMs)
                }
            }
        }
    }

    private fun startCrossfadeIn() {
        scope.launch {
            val steps = 20
            val delayMs = crossfadeDuration / steps.toLong()
            mediaController?.let { player ->
                player.volume = 0f
                for (i in 0..steps) {
                    if (!isActive) break
                    val volume = i.toFloat() / steps
                    player.volume = volume
                    delay(delayMs)
                }
            }
        }
    }

    private fun updateState() {
        mediaController?.let { player ->
            val queue = ArrayList<Song>()
            for (i in 0 until player.mediaItemCount) {
                queue.add(mapMediaItemToSong(player.getMediaItemAt(i)))
            }
            
            _musicState.value = _musicState.value.copy(
                currentSong = player.currentMediaItem?.let { mapMediaItemToSong(it) },
                isPlaying = player.isPlaying,
                playbackState = player.playbackState,
                duration = player.duration.takeIf { it > 0 } ?: 0L,
                currentPosition = player.currentPosition,
                queue = queue,
                currentIndex = player.currentMediaItemIndex,
                repeatMode = player.repeatMode,
                shuffleEnabled = player.shuffleModeEnabled
            )
        }
    }
    
    fun updateProgress() {
        mediaController?.let { player ->
             _musicState.value = _musicState.value.copy(
                currentPosition = player.currentPosition,
                duration = player.duration.takeIf { it > 0 } ?: 0L
            )
        }
    }

    private fun applyCrossfade() {
        scope.launch {
            val settings = settingsDataStore.settingsFlow.first()
            crossfadeDuration = settings.crossfadeDuration
            // Restart monitoring if crossfade is enabled
            if (crossfadeDuration > 0) {
                monitorCrossfade()
            } else {
                crossfadeJob?.cancel()
                // Reset volume to normal if crossfade is disabled
                mediaController?.volume = 1f
            }
        }
    }

    fun playSong(song: Song, clearQueue: Boolean = false) {
        scope.launch {
            // Ensure we have valid playback URLs (downloadUrl with audio streams)
            // Note: song.url is just a web page URL, not playable audio
            val playableSong = if (song.downloadUrl.isNullOrEmpty()) {
                // Song from cache without downloadUrl, fetch fresh data from API
                android.util.Log.w("MusicController", "Song ${song.name} has no downloadUrl, fetching from API...")
                try {
                    val result = repository.getSongById(song.id)
                    if (result.isSuccess) {
                        val freshSong = result.getOrNull()
                        if (freshSong != null && !freshSong.downloadUrl.isNullOrEmpty()) {
                            android.util.Log.d("MusicController", "Successfully fetched song with ${freshSong.downloadUrl?.size} download URLs")
                            freshSong
                        } else {
                            android.util.Log.e("MusicController", "Fetched song still has no downloadUrl")
                            song
                        }
                    } else {
                        android.util.Log.e("MusicController", "Failed to fetch song: ${result.exceptionOrNull()?.message}")
                        song
                    }
                } catch (e: Exception) {
                    android.util.Log.e("MusicController", "Error fetching song: ${e.message}")
                    song
                }
            } else {
                song
            }

            val mediaItem = createMediaItem(playableSong)

            mediaController?.let { player ->
                if (clearQueue) {
                    player.clearMediaItems()
                    player.addMediaItem(mediaItem)
                    player.prepare()
                    player.play()
                } else {
                    // Check if song is already in queue
                    var index = -1
                    for (i in 0 until player.mediaItemCount) {
                        if (player.getMediaItemAt(i).mediaId == playableSong.id) {
                            index = i
                            break
                        }
                    }

                    if (index != -1) {
                        player.seekToDefaultPosition(index)
                        player.play()
                    } else {
                        player.addMediaItem(mediaItem)
                        player.seekToDefaultPosition(player.mediaItemCount - 1)
                        player.prepare()
                        player.play()
                    }
                }
            }
        }
    }

    fun playQueue(songs: List<Song>, startIndex: Int = 0) {
        scope.launch {
            val mediaItems = songs.map { createMediaItem(it) }
            mediaController?.let { player ->
                player.setMediaItems(mediaItems, startIndex, 0)
                player.prepare()
                player.play()
            }
        }
    }

    fun addSongToQueue(song: Song) {
        scope.launch {
            val mediaItem = createMediaItem(song)
            mediaController?.addMediaItem(mediaItem)
        }
    }

    fun addNextInQueue(song: Song) {
        scope.launch {
            val mediaItem = createMediaItem(song)
            mediaController?.let { player ->
                val nextIndex = player.currentMediaItemIndex + 1
                player.addMediaItem(nextIndex, mediaItem)
            }
        }
    }

    fun removeSongFromQueue(index: Int) {
        mediaController?.removeMediaItem(index)
    }
    
    fun moveSongInQueue(fromIndex: Int, toIndex: Int) {
        mediaController?.moveMediaItem(fromIndex, toIndex)
    }

    fun togglePlayPause() {
        mediaController?.let {
            if (it.isPlaying) it.pause() else it.play()
        }
    }

    fun seekTo(position: Long) {
        mediaController?.seekTo(position)
    }

    fun skipToNext() {
        mediaController?.seekToNextMediaItem()
    }

    fun skipToPrevious() {
        mediaController?.seekToPreviousMediaItem()
    }
    
    fun setRepeatMode(mode: Int) {
        mediaController?.repeatMode = mode
    }

    fun setShuffleEnabled(enabled: Boolean) {
        mediaController?.shuffleModeEnabled = enabled
    }

    private fun autoDownloadUpcoming() {
        scope.launch {
            val settings = settingsDataStore.settingsFlow.first()
            if (!settings.autoDownloadQueue) return@launch

            mediaController?.let { player ->
                val currentIndex = player.currentMediaItemIndex
                val upcomingSongs = mutableListOf<Song>()

                // Get next 5 songs in queue
                for (i in 1..5) {
                    val nextIndex = currentIndex + i
                    if (nextIndex < player.mediaItemCount) {
                        upcomingSongs.add(mapMediaItemToSong(player.getMediaItemAt(nextIndex)))
                    }
                }

                // Add to download queue with priority
                upcomingSongs.forEachIndexed { index, song ->
                    val cachedPath = cacheManager.getDownloadedOrCachedPath(song.id)
                    if (cachedPath == null) {
                        repository.downloadSong(song, priority = 5 - index)
                    }
                }
            }
        }
    }

    private suspend fun createMediaItem(song: Song): MediaItem {
        // Try to use cached/downloaded file first
        val localPath = cacheManager.getDownloadedOrCachedPath(song.id)

        // Build URI with fallback chain: localPath -> downloadUrl (NEVER use song.url - it's a web page!)
        val uri = when {
            !localPath.isNullOrBlank() -> {
                android.util.Log.d("MusicController", "Using local path for ${song.name}: $localPath")
                localPath
            }
            else -> {
                val downloadUrl = song.getDownloadUrl()
                if (!downloadUrl.isNullOrBlank()) {
                    android.util.Log.d("MusicController", "Using download URL for ${song.name}: $downloadUrl")
                    downloadUrl
                } else {
                    // No valid audio URL - song.url is a web page, not audio!
                    android.util.Log.e("MusicController", "No valid audio URL for: ${song.name} (${song.id})")
                    android.util.Log.e("MusicController", "downloadUrl: ${song.downloadUrl}")
                    android.util.Log.e("MusicController", "song.url (web page): ${song.url}")
                    "" // Empty string will trigger error in player
                }
            }
        }

        return MediaItem.Builder()
            .setUri(uri)
            .setMediaId(song.id)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(song.name)
                    .setArtist(song.getArtistNames())
                    .setArtworkUri(android.net.Uri.parse(song.getImageUrl() ?: ""))
                    .build()
            )
            .build()
    }

    private fun mapMediaItemToSong(mediaItem: MediaItem): Song {
        return Song(
            id = mediaItem.mediaId,
            name = mediaItem.mediaMetadata.title.toString(),
            type = null,
            year = null,
            releaseDate = null,
            duration = null,
            label = null,
            explicitContent = null,
            playCount = null,
            language = null,
            hasLyrics = null,
            url = mediaItem.requestMetadata.mediaUri?.toString(),
            copyright = null,
            album = null,
            artists = Artists(
                primary = listOf(Artist("", mediaItem.mediaMetadata.artist.toString(), null, null, null, null)),
                featured = null,
                all = null
            ),
            image = listOf(Image("high", mediaItem.mediaMetadata.artworkUri.toString())),
            downloadUrl = listOf(
                DownloadUrl(
                    "high",
                    mediaItem.requestMetadata.mediaUri?.toString() ?: ""
                )
            )
        )
    }
    
    private fun saveQueue() {
        mediaController?.let { player ->
            val songs = ArrayList<Song>()
            for (i in 0 until player.mediaItemCount) {
                songs.add(mapMediaItemToSong(player.getMediaItemAt(i)))
            }
            prefs.edit().putString("queue", gson.toJson(songs)).apply()
            prefs.edit().putInt("current_index", player.currentMediaItemIndex).apply()
        }
    }
    
    private fun restoreQueue() {
        val json = prefs.getString("queue", null)
        val currentIndex = prefs.getInt("current_index", 0)
        if (json != null) {
            val type = object : TypeToken<List<Song>>() {}.type
            val songs: List<Song> = gson.fromJson(json, type)
            if (songs.isNotEmpty()) {
                scope.launch {
                    val mediaItems = songs.map { createMediaItem(it) }
                    mediaController?.setMediaItems(mediaItems, currentIndex, 0)
                    mediaController?.prepare()
                }
            }
        }
    }

    fun cleanup() {
        crossfadeJob?.cancel()
        scope.cancel()
    }

    fun refreshCrossfadeSettings() {
        applyCrossfade()
    }
}

data class MusicState(
    val currentSong: Song? = null,
    val isPlaying: Boolean = false,
    val playbackState: Int = Player.STATE_IDLE,
    val currentPosition: Long = 0L,
    val duration: Long = 0L,
    val queue: List<Song> = emptyList(),
    val currentIndex: Int = -1,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val shuffleEnabled: Boolean = false
)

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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton
import `in`.devh.mymusic.data.model.Song
import `in`.devh.mymusic.data.model.Artist
import `in`.devh.mymusic.data.model.Artists
import `in`.devh.mymusic.data.model.DownloadUrl
import `in`.devh.mymusic.data.model.Image

@Singleton
class MusicController @Inject constructor(
    @ApplicationContext private val context: Context
) {

    private var mediaControllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null

    private val _musicState = MutableStateFlow(MusicState())
    val musicState: StateFlow<MusicState> = _musicState.asStateFlow()
    
    private val prefs: SharedPreferences = context.getSharedPreferences("music_prefs", Context.MODE_PRIVATE)
    private val gson = Gson()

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
            }
            
            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int
            ) {
                updateState()
            }
            
            override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) {
                 updateState()
                 saveQueue()
            }
        })
        updateState()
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
                queue = queue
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

    fun playSong(song: Song) {
        val mediaItem = createMediaItem(song)

        mediaController?.let { player ->
            // Check if song is already in queue
            var index = -1
            for (i in 0 until player.mediaItemCount) {
                if (player.getMediaItemAt(i).mediaId == song.id) {
                    index = i
                    break
                }
            }

            if (index != -1) {
                player.seekToDefaultPosition(index)
                player.play()
            } else {
                // Add to queue and play
                // If we want to replace queue or just add?
                // For "Home Song list", usually tapping a song plays it.
                // Let's add it to the end and play it? Or clear queue and play?
                // Requirement: "Queue Add, remove, reorder songs". 
                // Let's implement: Tapping a song adds it to queue (if not present) and plays it.
                // Or maybe clears queue? Let's just add to end and seek to it for now to avoid clearing manual queue.
                player.addMediaItem(mediaItem)
                player.seekToDefaultPosition(player.mediaItemCount - 1)
                player.prepare()
                player.play()
            }
        }
    }
    
    fun addSongToQueue(song: Song) {
        val mediaItem = createMediaItem(song)
        mediaController?.addMediaItem(mediaItem)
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
    
    private fun createMediaItem(song: Song): MediaItem {
        return MediaItem.Builder()
            .setUri(song.getDownloadUrl() ?: song.url ?: "")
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
        }
    }
    
    private fun restoreQueue() {
        val json = prefs.getString("queue", null)
        if (json != null) {
            val type = object : TypeToken<List<Song>>() {}.type
            val songs: List<Song> = gson.fromJson(json, type)
            if (songs.isNotEmpty()) {
                val mediaItems = songs.map { createMediaItem(it) }
                mediaController?.setMediaItems(mediaItems)
                mediaController?.prepare() // Ready to play
            }
        }
    }
}

data class MusicState(
    val currentSong: Song? = null,
    val isPlaying: Boolean = false,
    val playbackState: Int = Player.STATE_IDLE,
    val currentPosition: Long = 0L,
    val duration: Long = 0L,
    val queue: List<Song> = emptyList()
)

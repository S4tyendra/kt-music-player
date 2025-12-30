package `in`.devh.mymusic.data.repository

import `in`.devh.mymusic.data.api.JioSaavnApi
import `in`.devh.mymusic.data.local.*
import `in`.devh.mymusic.data.manager.CacheManager
import `in`.devh.mymusic.data.manager.DownloadManager
import `in`.devh.mymusic.data.model.*
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MusicRepository @Inject constructor(
    private val api: JioSaavnApi,
    private val songDao: SongDao,
    private val playlistDao: PlaylistDao,
    private val downloadQueueDao: DownloadQueueDao,
    private val downloadManager: DownloadManager,
    private val cacheManager: CacheManager
) {

    // Search APIs
    suspend fun globalSearch(query: String): Result<GlobalSearchData> {
        return try {
            val response = api.globalSearch(query)
            if (response.success) {
                // Cache songs
                songDao.insertSongs(response.data.songs.results)
                Result.success(response.data)
            } else {
                Result.failure(Exception("Search failed"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun searchSongs(query: String, page: Int, limit: Int): Result<List<Song>> {
        return try {
            val response = api.searchSongs(query, page, limit)
            if (response.success) {
                songDao.insertSongs(response.data.results)
                Result.success(response.data.results)
            } else {
                Result.failure(Exception("Search failed"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun searchAlbums(query: String, page: Int, limit: Int): Result<List<AlbumResult>> {
        return try {
            val response = api.searchAlbums(query, page, limit)
            if (response.success) {
                Result.success(response.data.results)
            } else {
                Result.failure(Exception("Search failed"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun searchArtists(query: String, page: Int, limit: Int): Result<List<ArtistResult>> {
        return try {
            val response = api.searchArtists(query, page, limit)
            if (response.success) {
                Result.success(response.data.results)
            } else {
                Result.failure(Exception("Search failed"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun searchPlaylists(query: String, page: Int, limit: Int): Result<List<PlaylistResult>> {
        return try {
            val response = api.searchPlaylists(query, page, limit)
            if (response.success) {
                Result.success(response.data.results)
            } else {
                Result.failure(Exception("Search failed"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // Song APIs
    suspend fun getSongById(id: String): Result<Song> {
        return try {
            // First check cache
            val cachedSong = songDao.getSongById(id)
            if (cachedSong != null) {
                return Result.success(cachedSong)
            }

            val response = api.getSongById(id)
            if (response.success && response.data.isNotEmpty()) {
                val song = response.data.first()
                songDao.insertSong(song)
                Result.success(song)
            } else {
                Result.failure(Exception("Song not found"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getSongsByIds(ids: List<String>): Result<List<Song>> {
        return try {
            val idsString = ids.joinToString(",")
            val response = api.getSongsByIds(idsString)
            if (response.success) {
                songDao.insertSongs(response.data)
                Result.success(response.data)
            } else {
                Result.failure(Exception("Failed to get songs"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getSongSuggestions(id: String, limit: Int): Result<List<Song>> {
        return try {
            val response = api.getSongSuggestions(id, limit)
            if (response.success) {
                songDao.insertSongs(response.data)
                Result.success(response.data)
            } else {
                Result.failure(Exception("Failed to get suggestions"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // Album APIs
    suspend fun getAlbumById(id: String): Result<AlbumDetail> {
        return try {
            val response = api.getAlbumByIdOrLink(id = id)
            if (response.success) {
                // Cache all songs from album
                response.data.songs?.let { songDao.insertSongs(it) }
                Result.success(response.data)
            } else {
                Result.failure(Exception("Album not found"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // Playlist APIs
    suspend fun getPlaylistById(id: String): Result<PlaylistDetail> {
        return try {
            val response = api.getPlaylistByIdOrLink(id = id)
            if (response.success) {
                // Cache all songs from playlist
                response.data.songs?.let { songDao.insertSongs(it) }
                Result.success(response.data)
            } else {
                Result.failure(Exception("Playlist not found"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // Local Database Operations
    fun getFavoriteSongs(): Flow<List<Song>> = songDao.getFavoriteSongs()

    fun getDownloadedSongs(): Flow<List<Song>> = songDao.getDownloadedSongs()

    suspend fun toggleFavorite(songId: String) {
        val song = songDao.getSongById(songId)
        if (song != null) {
            songDao.updateFavorite(songId, !song.isFavorite)
        }
    }

    // Playlist Operations
    fun getAllPlaylists(): Flow<List<UserPlaylist>> = playlistDao.getAllPlaylists()

    suspend fun createPlaylist(name: String, description: String? = null): Long {
        val playlist = UserPlaylist(
            name = name,
            description = description
        )
        return playlistDao.insertPlaylist(playlist)
    }

    suspend fun addSongToPlaylist(playlistId: Long, songId: String) {
        val playlist = playlistDao.getPlaylistById(playlistId) ?: return
        val updatedSongIds = playlist.songIds.toMutableList()
        if (!updatedSongIds.contains(songId)) {
            updatedSongIds.add(songId)
            playlistDao.updatePlaylist(
                playlist.copy(
                    songIds = updatedSongIds,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun removeSongFromPlaylist(playlistId: Long, songId: String) {
        val playlist = playlistDao.getPlaylistById(playlistId) ?: return
        val updatedSongIds = playlist.songIds.toMutableList()
        updatedSongIds.remove(songId)
        playlistDao.updatePlaylist(
            playlist.copy(
                songIds = updatedSongIds,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deletePlaylist(playlistId: Long) {
        playlistDao.deletePlaylistById(playlistId)
    }

    suspend fun getPlaylistSongs(playlistId: Long): List<Song> {
        val playlist = playlistDao.getPlaylistById(playlistId) ?: return emptyList()
        return songDao.getSongsByIds(playlist.songIds)
    }

    suspend fun getPlaylistWithSongs(playlistId: Long): Pair<UserPlaylist?, List<Song>> {
        val playlist = playlistDao.getPlaylistById(playlistId)
        if (playlist == null) {
            return Pair(null, emptyList())
        }
        val songs = songDao.getSongsByIds(playlist.songIds)
        return Pair(playlist, songs)
    }

    // Download Operations
    suspend fun downloadSong(song: Song, priority: Int = 0) {
        downloadManager.addToDownloadQueue(song, priority)
    }

    suspend fun cancelDownload(songId: String) {
        downloadManager.removeFromDownloadQueue(songId)
    }

    fun getDownloadProgress(): Flow<Map<String, Int>> = downloadManager.downloadProgress

    suspend fun getDownloadedOrCachedPath(songId: String): String? {
        return cacheManager.getDownloadedOrCachedPath(songId)
    }

    // Initialize default favorites playlist
    suspend fun initializeDefaultPlaylists() {
        val favPlaylist = playlistDao.getPlaylistByName("Favorites")
        if (favPlaylist == null) {
            createPlaylist("Favorites", "Your favorite songs")
        }
    }
}

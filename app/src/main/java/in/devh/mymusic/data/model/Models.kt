package `in`.devh.mymusic.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import com.google.gson.reflect.TypeToken

data class ApiResponse<T>(
    val success: Boolean,
    val data: T
)

data class SearchResponse<T>(
    val total: Int,
    val start: Int,
    val results: List<T>
)

@Entity(tableName = "songs")
@TypeConverters(Converters::class)
data class Song(
    @PrimaryKey
    val id: String,
    val name: String,
    val type: String?,
    val year: String?,
    val releaseDate: String?,
    val duration: Long?, // In seconds usually, need to check if ms or s. JSON says number.
    val label: String?,
    val explicitContent: Boolean?,
    val playCount: Long?,
    val language: String?,
    val hasLyrics: Boolean?,
    val url: String?,
    val copyright: String?,
    val album: Album?,
    val artists: Artists?,
    val image: List<Image>?,
    val downloadUrl: List<DownloadUrl>?,
    val isFavorite: Boolean = false,
    val isDownloaded: Boolean = false,
    val localPath: String? = null,
    val downloadedAt: Long? = null
) {
    fun getImageUrl(quality: String = "high"): String? {
        return image?.lastOrNull()?.url
    }
    
    fun getDownloadUrl(quality: String = "320kbps"): String? {
        return try {
            if (downloadUrl == null) return null

            // Cast to List<Any> to handle runtime type mismatch
            // At runtime, downloadUrl might contain Image objects instead of DownloadUrl
            @Suppress("UNCHECKED_CAST")
            val anyList = downloadUrl as? List<Any> ?: return null

            // Find by quality
            var foundUrl: String? = null
            for (item in anyList) {
                try {
                    // Try to access as DownloadUrl
                    val itemQuality = when (item) {
                        is DownloadUrl -> item.quality
                        is Image -> item.quality
                        else -> {
                            // Use reflection as last resort
                            item.javaClass.getMethod("getQuality").invoke(item) as? String
                        }
                    }

                    if (itemQuality == quality) {
                        foundUrl = when (item) {
                            is DownloadUrl -> item.url
                            is Image -> item.url
                            else -> item.javaClass.getMethod("getUrl").invoke(item) as? String
                        }
                        break
                    }
                } catch (e: Exception) {
                    continue
                }
            }

            // If not found, get last item
            if (foundUrl == null && anyList.isNotEmpty()) {
                val lastItem = anyList.last()
                foundUrl = when (lastItem) {
                    is DownloadUrl -> lastItem.url
                    is Image -> lastItem.url
                    else -> lastItem.javaClass.getMethod("getUrl").invoke(lastItem) as? String
                }
            }

            // Verify it's an audio URL
            if (foundUrl != null && (foundUrl.contains(".mp4") || foundUrl.contains(".m4a") || foundUrl.contains("aac.saavncdn.com"))) {
                foundUrl
            } else {
                null
            }
        } catch (e: Exception) {
            android.util.Log.e("Song", "Exception in getDownloadUrl for $name: ${e.message}")
            android.util.Log.e("Song", "downloadUrl type: ${downloadUrl?.javaClass?.name}")
            if (downloadUrl != null && downloadUrl.isNotEmpty()) {
                android.util.Log.e("Song", "First item type: ${downloadUrl.first().javaClass.name}")
            }
            null
        }
    }
    
    fun getArtistNames(): String {
        return artists?.primary?.joinToString(", ") { it.name } ?: ""
    }
}

data class Album(
    val id: String?,
    val name: String?,
    val url: String?
)

data class Artists(
    val primary: List<Artist>?,
    val featured: List<Artist>?,
    val all: List<Artist>?
)

data class Artist(
    val id: String,
    val name: String,
    val role: String?,
    val type: String?,
    val image: List<Image>?,
    val url: String?
)

data class Image(
    @SerializedName("quality")
    val quality: String,
    @SerializedName("url")
    val url: String
)

data class DownloadUrl(
    @SerializedName("quality")
    val quality: String,
    @SerializedName("url")
    val url: String
)

data class GlobalSearchData(
    val songs: SearchContent<Song>,
    val albums: SearchContent<AlbumResult>,
    val artists: SearchContent<ArtistResult>,
    val playlists: SearchContent<PlaylistResult>
)

data class SearchContent<T>(
    val results: List<T>,
    val position: Int
)

// Simplified results for global search as per API spec
data class AlbumResult(
    val id: String,
    val title: String,
    val image: List<Image>?,
    val artist: String?,
    val url: String?,
    val description: String?,
    val year: String?,
    val songCount: Int?,
    val language: String?
)

data class ArtistResult(
    val id: String,
    val title: String,
    val image: List<Image>?,
    val description: String?,
    val type: String?
)

data class PlaylistResult(
    val id: String,
    val title: String,
    val image: List<Image>?,
    val language: String?,
    val description: String?,
    val url: String?,
    val songCount: Int?
)

data class PlaylistDetail(
    val id: String,
    val name: String,
    val description: String?,
    val type: String?,
    val year: String?,
    val playCount: Long?,
    val language: String?,
    val explicitContent: Boolean?,
    val songCount: Int?,
    val url: String?,
    val image: List<Image>?,
    val songs: List<Song>?
)

data class AlbumDetail(
    val id: String,
    val name: String,
    val description: String?,
    val year: String?,
    val type: String?,
    val playCount: Long?,
    val language: String?,
    val explicitContent: Boolean?,
    val songCount: Int?,
    val url: String?,
    val primaryArtists: List<Artist>?,
    val featuredArtists: List<Artist>?,
    val artists: List<Artist>?,
    val image: List<Image>?,
    val songs: List<Song>?
)

@Entity(tableName = "playlists")
@TypeConverters(Converters::class)
data class UserPlaylist(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val description: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val songIds: List<String> = emptyList(),
    val coverImageUrl: String? = null
)

@Entity(tableName = "download_queue")
data class DownloadQueueItem(
    @PrimaryKey
    val songId: String,
    val priority: Int = 0,
    val status: DownloadStatus = DownloadStatus.PENDING,
    val progress: Int = 0,
    val addedAt: Long = System.currentTimeMillis(),
    val quality: String = "320kbps"
)

enum class DownloadStatus {
    PENDING, DOWNLOADING, COMPLETED, FAILED, PAUSED
}

// Type converters for Room
class Converters {
    private val gson = Gson()

    @TypeConverter
    fun fromImageList(value: List<Image>?): String? {
        return gson.toJson(value)
    }

    @TypeConverter
    fun toImageList(value: String?): List<Image>? {
        if (value == null) return null
        val type = object : TypeToken<List<Image>>() {}.type
        return gson.fromJson(value, type)
    }

    @TypeConverter
    fun fromDownloadUrlList(value: List<DownloadUrl>?): String? {
        return gson.toJson(value)
    }

    @TypeConverter
    fun toDownloadUrlList(value: String?): List<DownloadUrl>? {
        if (value == null) return null
        val type = object : TypeToken<List<DownloadUrl>>() {}.type
        return gson.fromJson(value, type)
    }

    @TypeConverter
    fun fromArtists(value: Artists?): String? {
        return gson.toJson(value)
    }

    @TypeConverter
    fun toArtists(value: String?): Artists? {
        if (value == null) return null
        return gson.fromJson(value, Artists::class.java)
    }

    @TypeConverter
    fun fromAlbum(value: Album?): String? {
        return gson.toJson(value)
    }

    @TypeConverter
    fun toAlbum(value: String?): Album? {
        if (value == null) return null
        return gson.fromJson(value, Album::class.java)
    }

    @TypeConverter
    fun fromStringList(value: List<String>?): String? {
        return gson.toJson(value)
    }

    @TypeConverter
    fun toStringList(value: String?): List<String>? {
        if (value == null) return null
        val type = object : TypeToken<List<String>>() {}.type
        return gson.fromJson(value, type)
    }

    @TypeConverter
    fun fromDownloadStatus(value: DownloadStatus): String {
        return value.name
    }

    @TypeConverter
    fun toDownloadStatus(value: String): DownloadStatus {
        return DownloadStatus.valueOf(value)
    }
}



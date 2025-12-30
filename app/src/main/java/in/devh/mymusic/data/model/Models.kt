package `in`.devh.mymusic.data.model

import com.google.gson.annotations.SerializedName

data class ApiResponse<T>(
    val success: Boolean,
    val data: T
)

data class SearchResponse<T>(
    val total: Int,
    val start: Int,
    val results: List<T>
)

data class Song(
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
    val downloadUrl: List<DownloadUrl>?
) {
    fun getImageUrl(): String? {
        // Return highest quality or last
        return image?.lastOrNull()?.url
    }
    
    fun getDownloadUrl(): String? {
        // Return highest quality
        return downloadUrl?.lastOrNull()?.url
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
    val quality: String,
    val url: String
)

data class DownloadUrl(
    val quality: String,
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
    val description: String?
)

data class ArtistResult(
    val id: String,
    val title: String,
    val image: List<Image>?,
    val description: String?
)

data class PlaylistResult(
    val id: String,
    val title: String,
    val image: List<Image>?,
    val language: String?,
    val description: String?
)

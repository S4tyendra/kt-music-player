package `in`.devh.mymusic.data.api

import `in`.devh.mymusic.data.model.*
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface JioSaavnApi {

    @GET("api/search")
    suspend fun globalSearch(
        @Query("query") query: String
    ): ApiResponse<GlobalSearchData>

    @GET("api/search/songs")
    suspend fun searchSongs(
        @Query("query") query: String,
        @Query("page") page: Int = 0,
        @Query("limit") limit: Int = 10
    ): ApiResponse<SearchResponse<Song>>

    @GET("api/search/albums")
    suspend fun searchAlbums(
        @Query("query") query: String,
        @Query("page") page: Int = 0,
        @Query("limit") limit: Int = 10
    ): ApiResponse<SearchResponse<AlbumResult>>

    @GET("api/search/artists")
    suspend fun searchArtists(
        @Query("query") query: String,
        @Query("page") page: Int = 0,
        @Query("limit") limit: Int = 10
    ): ApiResponse<SearchResponse<ArtistResult>>

    @GET("api/search/playlists")
    suspend fun searchPlaylists(
        @Query("query") query: String,
        @Query("page") page: Int = 0,
        @Query("limit") limit: Int = 10
    ): ApiResponse<SearchResponse<PlaylistResult>>

    @GET("api/songs")
    suspend fun getSongsByIds(
        @Query("ids") ids: String
    ): ApiResponse<List<Song>>

    @GET("api/songs/{id}")
    suspend fun getSongById(
        @Path("id") id: String
    ): ApiResponse<List<Song>>

    @GET("api/songs/{id}/suggestions")
    suspend fun getSongSuggestions(
        @Path("id") id: String,
        @Query("limit") limit: Int = 10
    ): ApiResponse<List<Song>>

    @GET("api/albums")
    suspend fun getAlbumByIdOrLink(
        @Query("id") id: String? = null,
        @Query("link") link: String? = null
    ): ApiResponse<AlbumDetail>

    @GET("api/playlists")
    suspend fun getPlaylistByIdOrLink(
        @Query("id") id: String? = null,
        @Query("link") link: String? = null
    ): ApiResponse<PlaylistDetail>

}

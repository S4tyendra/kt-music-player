package `in`.devh.mymusic.data.api

import `in`.devh.mymusic.data.model.ApiResponse
import `in`.devh.mymusic.data.model.GlobalSearchData
import `in`.devh.mymusic.data.model.SearchResponse
import `in`.devh.mymusic.data.model.Song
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

}

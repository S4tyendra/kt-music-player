package `in`.devh.mymusic.data.repository

import `in`.devh.mymusic.data.api.JioSaavnApi
import `in`.devh.mymusic.data.model.Song
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MusicRepository @Inject constructor(
    private val api: JioSaavnApi
) {

    suspend fun searchSongs(query: String, page: Int, limit: Int): Result<List<Song>> {
        return try {
            val response = api.searchSongs(query, page, limit)
            if (response.success) {
                Result.success(response.data.results)
            } else {
                Result.failure(Exception("Search failed"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getSongSuggestions(id: String, limit: Int): Result<List<Song>> {
        return try {
            val response = api.getSongSuggestions(id, limit)
            if (response.success) {
                Result.success(response.data)
            } else {
                Result.failure(Exception("Failed to get suggestions"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

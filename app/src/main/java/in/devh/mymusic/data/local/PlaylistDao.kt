package `in`.devh.mymusic.data.local

import androidx.room.*
import `in`.devh.mymusic.data.model.UserPlaylist
import kotlinx.coroutines.flow.Flow

@Dao
interface PlaylistDao {
    @Query("SELECT * FROM playlists ORDER BY updatedAt DESC")
    fun getAllPlaylists(): Flow<List<UserPlaylist>>

    @Query("SELECT * FROM playlists WHERE id = :id")
    suspend fun getPlaylistById(id: Long): UserPlaylist?

    @Query("SELECT * FROM playlists WHERE name = :name LIMIT 1")
    suspend fun getPlaylistByName(name: String): UserPlaylist?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: UserPlaylist): Long

    @Update
    suspend fun updatePlaylist(playlist: UserPlaylist)

    @Delete
    suspend fun deletePlaylist(playlist: UserPlaylist)

    @Query("DELETE FROM playlists WHERE id = :id")
    suspend fun deletePlaylistById(id: Long)

    @Query("DELETE FROM playlists")
    suspend fun deleteAllPlaylists()
}


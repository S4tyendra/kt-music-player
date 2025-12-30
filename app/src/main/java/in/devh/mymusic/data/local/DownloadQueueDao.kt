package `in`.devh.mymusic.data.local

import androidx.room.*
import `in`.devh.mymusic.data.model.DownloadQueueItem
import `in`.devh.mymusic.data.model.DownloadStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface DownloadQueueDao {
    @Query("SELECT * FROM download_queue ORDER BY priority DESC, addedAt ASC")
    fun getAllDownloads(): Flow<List<DownloadQueueItem>>

    @Query("SELECT * FROM download_queue WHERE songId = :songId")
    suspend fun getDownloadBySongId(songId: String): DownloadQueueItem?

    @Query("SELECT * FROM download_queue WHERE status = :status ORDER BY priority DESC, addedAt ASC")
    fun getDownloadsByStatus(status: DownloadStatus): Flow<List<DownloadQueueItem>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDownload(download: DownloadQueueItem)

    @Update
    suspend fun updateDownload(download: DownloadQueueItem)

    @Query("UPDATE download_queue SET status = :status, progress = :progress WHERE songId = :songId")
    suspend fun updateDownloadStatus(songId: String, status: DownloadStatus, progress: Int)

    @Delete
    suspend fun deleteDownload(download: DownloadQueueItem)

    @Query("DELETE FROM download_queue WHERE songId = :songId")
    suspend fun deleteDownloadBySongId(songId: String)

    @Query("DELETE FROM download_queue WHERE status = :status")
    suspend fun deleteDownloadsByStatus(status: DownloadStatus)

    @Query("DELETE FROM download_queue")
    suspend fun deleteAllDownloads()
}


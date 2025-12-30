package `in`.devh.mymusic.data.manager

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import javax.inject.Singleton
import `in`.devh.mymusic.data.local.DownloadQueueDao
import `in`.devh.mymusic.data.local.SongDao
import `in`.devh.mymusic.data.model.DownloadQueueItem
import `in`.devh.mymusic.data.model.DownloadStatus
import `in`.devh.mymusic.data.model.Song

@Singleton
class DownloadManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val downloadQueueDao: DownloadQueueDao,
    private val songDao: SongDao,
    private val cacheManager: CacheManager,
    private val okHttpClient: OkHttpClient
) {

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private val _downloadProgress = MutableStateFlow<Map<String, Int>>(emptyMap())
    val downloadProgress: StateFlow<Map<String, Int>> = _downloadProgress.asStateFlow()

    private var currentDownloadJob: Job? = null

    init {
        // Start processing download queue
        startDownloadProcessor()
    }

    /**
     * Add a song to the download queue
     */
    suspend fun addToDownloadQueue(song: Song, priority: Int = 0) {
        // Check if already downloaded
        if (cacheManager.isDownloaded(song.id)) return

        // Check if already in queue
        val existing = downloadQueueDao.getDownloadBySongId(song.id)
        if (existing != null) {
            // Update priority if higher
            if (priority > existing.priority) {
                downloadQueueDao.updateDownload(existing.copy(priority = priority))
            }
            return
        }

        // Add to queue
        val queueItem = DownloadQueueItem(
            songId = song.id,
            priority = priority,
            status = DownloadStatus.PENDING
        )
        downloadQueueDao.insertDownload(queueItem)
    }

    /**
     * Remove a song from the download queue
     */
    suspend fun removeFromDownloadQueue(songId: String) {
        downloadQueueDao.deleteDownloadBySongId(songId)
    }

    /**
     * Start processing the download queue
     */
    private fun startDownloadProcessor() {
        scope.launch {
            while (isActive) {
                try {
                    processNextDownload()
                } catch (e: Exception) {
                    e.printStackTrace()
                }
                delay(1000) // Wait before checking for next download
            }
        }
    }

    /**
     * Process the next download in the queue
     */
    private suspend fun processNextDownload() {
        // Get pending downloads ordered by priority
        val pendingDownloads = downloadQueueDao.getDownloadsByStatus(DownloadStatus.PENDING)

        pendingDownloads.collect { downloads ->
            if (downloads.isEmpty()) return@collect

            val download = downloads.first()
            downloadSong(download)
        }
    }

    /**
     * Download a song
     */
    private suspend fun downloadSong(queueItem: DownloadQueueItem) = withContext(Dispatchers.IO) {
        try {
            // Update status to downloading
            downloadQueueDao.updateDownloadStatus(
                queueItem.songId,
                DownloadStatus.DOWNLOADING,
                0
            )

            // Get song details
            val song = songDao.getSongById(queueItem.songId) ?: run {
                downloadQueueDao.updateDownloadStatus(
                    queueItem.songId,
                    DownloadStatus.FAILED,
                    0
                )
                return@withContext
            }

            // Get download URL
            val downloadUrl = song.getDownloadUrl(queueItem.quality) ?: run {
                downloadQueueDao.updateDownloadStatus(
                    queueItem.songId,
                    DownloadStatus.FAILED,
                    0
                )
                return@withContext
            }

            // Download file
            val request = Request.Builder().url(downloadUrl).build()
            val response = okHttpClient.newCall(request).execute()

            if (!response.isSuccessful) {
                downloadQueueDao.updateDownloadStatus(
                    queueItem.songId,
                    DownloadStatus.FAILED,
                    0
                )
                return@withContext
            }

            val body = response.body ?: run {
                downloadQueueDao.updateDownloadStatus(
                    queueItem.songId,
                    DownloadStatus.FAILED,
                    0
                )
                return@withContext
            }

            // Save to file
            val outputFile = File(cacheManager.getDownloadPath(queueItem.songId))
            val totalBytes = body.contentLength()
            var downloadedBytes = 0L

            body.byteStream().use { input ->
                FileOutputStream(outputFile).use { output ->
                    val buffer = ByteArray(8192)
                    var bytesRead: Int

                    while (input.read(buffer).also { bytesRead = it } != -1) {
                        output.write(buffer, 0, bytesRead)
                        downloadedBytes += bytesRead

                        // Update progress
                        if (totalBytes > 0) {
                            val progress = ((downloadedBytes.toFloat() / totalBytes) * 100).toInt()
                            _downloadProgress.value = _downloadProgress.value.toMutableMap().apply {
                                put(queueItem.songId, progress)
                            }
                            downloadQueueDao.updateDownloadStatus(
                                queueItem.songId,
                                DownloadStatus.DOWNLOADING,
                                progress
                            )
                        }
                    }
                }
            }

            // Update song as downloaded
            songDao.updateDownloadStatus(
                queueItem.songId,
                true,
                outputFile.absolutePath,
                System.currentTimeMillis()
            )

            // Mark download as completed
            downloadQueueDao.updateDownloadStatus(
                queueItem.songId,
                DownloadStatus.COMPLETED,
                100
            )

            // Remove from progress map
            _downloadProgress.value = _downloadProgress.value.toMutableMap().apply {
                remove(queueItem.songId)
            }

            // Remove from queue after successful download
            delay(1000)
            downloadQueueDao.deleteDownloadBySongId(queueItem.songId)

        } catch (e: Exception) {
            e.printStackTrace()
            downloadQueueDao.updateDownloadStatus(
                queueItem.songId,
                DownloadStatus.FAILED,
                0
            )
            _downloadProgress.value = _downloadProgress.value.toMutableMap().apply {
                remove(queueItem.songId)
            }
        }
    }

    /**
     * Pause all downloads
     */
    suspend fun pauseAllDownloads() {
        currentDownloadJob?.cancel()
    }

    /**
     * Resume downloads
     */
    fun resumeDownloads() {
        if (currentDownloadJob?.isActive != true) {
            startDownloadProcessor()
        }
    }

    /**
     * Clear all completed downloads from queue
     */
    suspend fun clearCompletedDownloads() {
        downloadQueueDao.deleteDownloadsByStatus(DownloadStatus.COMPLETED)
    }
}


package `in`.devh.mymusic.data.manager

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CacheManager @Inject constructor(
    @ApplicationContext private val context: Context
) {

    private val cacheDir: File by lazy {
        File(context.cacheDir, "music_cache").apply {
            if (!exists()) mkdirs()
        }
    }

    private val downloadDir: File by lazy {
        File(context.filesDir, "music_downloads").apply {
            if (!exists()) mkdirs()
        }
    }

    /**
     * Get the path of a downloaded or cached song
     * Returns null if the file doesn't exist
     */
    suspend fun getDownloadedOrCachedPath(songId: String): String? = withContext(Dispatchers.IO) {
        // Check downloaded files first
        val downloadedFile = File(downloadDir, "$songId.m4a")
        if (downloadedFile.exists()) {
            return@withContext downloadedFile.absolutePath
        }

        // Check cached files
        val cachedFile = File(cacheDir, "$songId.m4a")
        if (cachedFile.exists()) {
            return@withContext cachedFile.absolutePath
        }

        null
    }

    /**
     * Get the file path for downloading a song
     */
    fun getDownloadPath(songId: String): String {
        return File(downloadDir, "$songId.m4a").absolutePath
    }

    /**
     * Get the file path for caching a song
     */
    fun getCachePath(songId: String): String {
        return File(cacheDir, "$songId.m4a").absolutePath
    }

    /**
     * Check if a song is downloaded
     */
    suspend fun isDownloaded(songId: String): Boolean = withContext(Dispatchers.IO) {
        File(downloadDir, "$songId.m4a").exists()
    }

    /**
     * Check if a song is cached
     */
    suspend fun isCached(songId: String): Boolean = withContext(Dispatchers.IO) {
        File(cacheDir, "$songId.m4a").exists()
    }

    /**
     * Get total cache size in bytes
     */
    suspend fun getCacheSize(): Long = withContext(Dispatchers.IO) {
        return@withContext cacheDir.walkTopDown()
            .filter { it.isFile }
            .map { it.length() }
            .sum()
    }

    /**
     * Get total download size in bytes
     */
    suspend fun getDownloadSize(): Long = withContext(Dispatchers.IO) {
        return@withContext downloadDir.walkTopDown()
            .filter { it.isFile }
            .map { it.length() }
            .sum()
    }

    /**
     * Clear all cached files
     */
    suspend fun clearAllCache(): Boolean = withContext(Dispatchers.IO) {
        try {
            cacheDir.listFiles()?.forEach { it.delete() }
            true
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Clear cache if it exceeds the limit
     */
    suspend fun clearCacheIfNeeded(limitMB: Int): Boolean = withContext(Dispatchers.IO) {
        val limitBytes = limitMB * 1024 * 1024L
        val currentSize = getCacheSize()

        if (currentSize > limitBytes) {
            // Delete oldest files first
            val files = cacheDir.listFiles()
                ?.sortedBy { it.lastModified() }
                ?: return@withContext false

            var deletedSize = 0L
            for (file in files) {
                if (currentSize - deletedSize <= limitBytes * 0.8) break // Keep 80% of limit
                deletedSize += file.length()
                file.delete()
            }
            true
        } else {
            false
        }
    }

    /**
     * Delete a downloaded file
     */
    suspend fun deleteDownload(songId: String): Boolean = withContext(Dispatchers.IO) {
        try {
            File(downloadDir, "$songId.m4a").delete()
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Delete a cached file
     */
    suspend fun deleteCache(songId: String): Boolean = withContext(Dispatchers.IO) {
        try {
            File(cacheDir, "$songId.m4a").delete()
        } catch (e: Exception) {
            false
        }
    }
}


package `in`.devh.mymusic.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import `in`.devh.mymusic.data.model.Converters
import `in`.devh.mymusic.data.model.DownloadQueueItem
import `in`.devh.mymusic.data.model.Song
import `in`.devh.mymusic.data.model.UserPlaylist

@Database(
    entities = [Song::class, UserPlaylist::class, DownloadQueueItem::class],
    version = 1,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class MusicDatabase : RoomDatabase() {
    abstract fun songDao(): SongDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun downloadQueueDao(): DownloadQueueDao
}


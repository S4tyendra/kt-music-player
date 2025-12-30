package `in`.devh.mymusic

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import `in`.devh.mymusic.data.repository.MusicRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class MyMusicApplication : Application() {

    @Inject
    lateinit var repository: MusicRepository

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()

        // Initialize default playlists
        applicationScope.launch {
            repository.initializeDefaultPlaylists()
        }
    }
}


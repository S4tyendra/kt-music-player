package `in`.devh.mymusic.ui.player

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import `in`.devh.mymusic.data.repository.MusicRepository
import javax.inject.Inject

@HiltViewModel
class PlayerViewModel @Inject constructor(
    val repository: MusicRepository
) : ViewModel()


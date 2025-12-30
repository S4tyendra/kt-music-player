package `in`.devh.mymusic.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import `in`.devh.mymusic.data.model.Song
import `in`.devh.mymusic.data.repository.MusicRepository
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repository: MusicRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        loadTrendingSongs()
        loadLatestSongs()
    }

    private fun loadTrendingSongs() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoadingTrending = true)

            // Using popular search queries as trending
            val queries = listOf("trending", "top hits", "popular")
            val allSongs = mutableListOf<Song>()

            queries.forEach { query ->
                repository.searchSongs(query, 0, 10).onSuccess { songs ->
                    allSongs.addAll(songs)
                }
            }

            _uiState.value = _uiState.value.copy(
                trendingSongs = allSongs.distinctBy { it.id }.take(20),
                isLoadingTrending = false
            )
        }
    }

    private fun loadLatestSongs() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoadingLatest = true)

            // Using "new" and "latest" search queries
            val queries = listOf("new songs", "latest", "2024")
            val allSongs = mutableListOf<Song>()

            queries.forEach { query ->
                repository.searchSongs(query, 0, 10).onSuccess { songs ->
                    allSongs.addAll(songs)
                }
            }

            _uiState.value = _uiState.value.copy(
                latestSongs = allSongs.distinctBy { it.id }.take(20),
                isLoadingLatest = false
            )
        }
    }

    fun loadRecommendations(songId: String) {
        viewModelScope.launch {
            repository.getSongSuggestions(songId, 20).onSuccess { songs ->
                _uiState.value = _uiState.value.copy(
                    recommendedSongs = songs
                )
            }
        }
    }

    fun refreshAll() {
        loadTrendingSongs()
        loadLatestSongs()
    }
}

data class HomeUiState(
    val trendingSongs: List<Song> = emptyList(),
    val latestSongs: List<Song> = emptyList(),
    val recommendedSongs: List<Song> = emptyList(),
    val isLoadingTrending: Boolean = false,
    val isLoadingLatest: Boolean = false,
    val error: String? = null
)

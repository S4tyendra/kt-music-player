package `in`.devh.mymusic.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import `in`.devh.mymusic.data.model.*
import `in`.devh.mymusic.data.repository.MusicRepository
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val repository: MusicRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedTab = MutableStateFlow(SearchTab.ALL)
    val selectedTab: StateFlow<SearchTab> = _selectedTab.asStateFlow()

    private var searchJob: Job? = null

    init {
        setupSearchDebounce()
    }

    @OptIn(FlowPreview::class)
    private fun setupSearchDebounce() {
        _searchQuery
            .debounce(500L)
            .distinctUntilChanged()
            .filter { it.isNotBlank() }
            .onEach { query ->
                performSearch(query)
            }
            .launchIn(viewModelScope)
    }

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
        if (query.isBlank()) {
             _uiState.value = SearchUiState()
        }
    }

    fun onTabSelected(tab: SearchTab) {
        _selectedTab.value = tab
    }

    private fun performSearch(query: String) {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)

            when (_selectedTab.value) {
                SearchTab.ALL -> performGlobalSearch(query)
                SearchTab.SONGS -> performSongSearch(query)
                SearchTab.ALBUMS -> performAlbumSearch(query)
                SearchTab.ARTISTS -> performArtistSearch(query)
                SearchTab.PLAYLISTS -> performPlaylistSearch(query)
            }
        }
    }

    private suspend fun performGlobalSearch(query: String) {
        val result = repository.globalSearch(query)
        result.onSuccess { data ->
            _uiState.value = _uiState.value.copy(
                songs = data.songs.results,
                albums = data.albums.results,
                artists = data.artists.results,
                playlists = data.playlists.results,
                isLoading = false,
                error = null
            )
        }.onFailure { error ->
            _uiState.value = _uiState.value.copy(
                isLoading = false,
                error = error.message
            )
        }
    }

    private suspend fun performSongSearch(query: String) {
        val result = repository.searchSongs(query, 0, 50)
        result.onSuccess { songs ->
            _uiState.value = _uiState.value.copy(
                songs = songs,
                isLoading = false,
                error = null
            )
        }.onFailure { error ->
            _uiState.value = _uiState.value.copy(
                isLoading = false,
                error = error.message
            )
        }
    }

    private suspend fun performAlbumSearch(query: String) {
        val result = repository.searchAlbums(query, 0, 50)
        result.onSuccess { albums ->
            _uiState.value = _uiState.value.copy(
                albums = albums,
                isLoading = false,
                error = null
            )
        }.onFailure { error ->
            _uiState.value = _uiState.value.copy(
                isLoading = false,
                error = error.message
            )
        }
    }

    private suspend fun performArtistSearch(query: String) {
        val result = repository.searchArtists(query, 0, 50)
        result.onSuccess { artists ->
            _uiState.value = _uiState.value.copy(
                artists = artists,
                isLoading = false,
                error = null
            )
        }.onFailure { error ->
            _uiState.value = _uiState.value.copy(
                isLoading = false,
                error = error.message
            )
        }
    }

    private suspend fun performPlaylistSearch(query: String) {
        val result = repository.searchPlaylists(query, 0, 50)
        result.onSuccess { playlists ->
            _uiState.value = _uiState.value.copy(
                playlists = playlists,
                isLoading = false,
                error = null
            )
        }.onFailure { error ->
            _uiState.value = _uiState.value.copy(
                isLoading = false,
                error = error.message
            )
        }
    }
}

data class SearchUiState(
    val songs: List<Song> = emptyList(),
    val albums: List<AlbumResult> = emptyList(),
    val artists: List<ArtistResult> = emptyList(),
    val playlists: List<PlaylistResult> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null
)

enum class SearchTab {
    ALL, SONGS, ALBUMS, ARTISTS, PLAYLISTS
}


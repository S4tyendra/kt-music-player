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

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private var searchJob: Job? = null
    private var currentPage = 0
    private var isLastPage = false

    init {
        setupSearchDebounce()
        // Load some initial data or empty state
    }

    @OptIn(FlowPreview::class)
    private fun setupSearchDebounce() {
        _searchQuery
            .debounce(500L)
            .distinctUntilChanged()
            .filter { it.isNotBlank() }
            .onEach { query ->
                resetSearch()
                performSearch(query)
            }
            .launchIn(viewModelScope)
    }

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
        if (query.isBlank()) {
             _uiState.value = HomeUiState() // Reset to empty
        }
    }

    private fun resetSearch() {
        currentPage = 0
        isLastPage = false
        _uiState.value = _uiState.value.copy(songs = emptyList(), error = null)
    }

    private fun performSearch(query: String) {
        if (isLastPage) return

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            
            val result = repository.searchSongs(query, currentPage, 20)
            
            result.onSuccess { newSongs ->
                if (newSongs.isEmpty()) {
                    isLastPage = true
                }
                val currentSongs = _uiState.value.songs.toMutableList()
                currentSongs.addAll(newSongs)
                _uiState.value = _uiState.value.copy(
                    songs = currentSongs,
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

    fun loadMore() {
        if (_uiState.value.isLoading || isLastPage || _searchQuery.value.isBlank()) return
        currentPage++
        performSearch(_searchQuery.value)
    }
}

data class HomeUiState(
    val songs: List<Song> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null
)

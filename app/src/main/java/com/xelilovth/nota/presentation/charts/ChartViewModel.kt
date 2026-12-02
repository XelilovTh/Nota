package com.xelilovth.nota.presentation.charts

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.xelilovth.nota.domain.model.ChartGenre
import com.xelilovth.nota.domain.model.ChartGenres
import com.xelilovth.nota.domain.model.Track
import com.xelilovth.nota.domain.repository.ChartRepository
import com.xelilovth.nota.domain.usecase.PlayTrackUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ChartUiState(
    val genre: ChartGenre,
    val tracks: List<Track> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null,
)

@HiltViewModel
class ChartViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val chartRepository: ChartRepository,
    private val playTrack: PlayTrackUseCase,
) : ViewModel() {
    private val genre = ChartGenres.byId(savedStateHandle.get<String>(GENRE_ARG)?.toIntOrNull() ?: 0)

    private val _state = MutableStateFlow(ChartUiState(genre = genre))
    val state: StateFlow<ChartUiState> = _state.asStateFlow()

    init {
        load(forceRefresh = false)
    }

    fun retry() = load(forceRefresh = true)

    private fun load(forceRefresh: Boolean) {
        _state.value = _state.value.copy(isLoading = true, error = null)
        viewModelScope.launch {
            chartRepository.topTracks(genre.id, forceRefresh)
                .onSuccess { tracks ->
                    _state.value = _state.value.copy(
                        tracks = tracks,
                        isLoading = false,
                        error = if (tracks.isEmpty()) "This chart is empty right now" else null,
                    )
                }
                .onFailure {
                    _state.value = _state.value.copy(isLoading = false, error = "Could not load the chart")
                }
        }
    }

    fun play(track: Track) = playTrack(track, _state.value.tracks)

    fun playAll() {
        val tracks = _state.value.tracks
        tracks.firstOrNull()?.let { playTrack(it, tracks) }
    }

    fun playShuffled() {
        val shuffled = _state.value.tracks.shuffled()
        shuffled.firstOrNull()?.let { playTrack(it, shuffled) }
    }

    companion object {
        const val GENRE_ARG = "genreId"
    }
}

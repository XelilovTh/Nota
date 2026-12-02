package com.xelilovth.nota.presentation.charts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.xelilovth.nota.domain.model.Track
import com.xelilovth.nota.domain.repository.ChartRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * The #1 track of each chart genre, for the cover art on Home's genre cards. A card asks for its
 * genre when it first appears; the chart is then cached, so opening it afterwards is instant.
 */
@HiltViewModel
class ChartCoversViewModel @Inject constructor(
    private val chartRepository: ChartRepository,
) : ViewModel() {
    private val _leaders = MutableStateFlow<Map<Int, Track>>(emptyMap())
    val leaders: StateFlow<Map<Int, Track>> = _leaders.asStateFlow()

    private val requested = mutableSetOf<Int>()

    fun load(genreId: Int) {
        if (!requested.add(genreId)) return
        viewModelScope.launch {
            chartRepository.topTracks(genreId)
                .onSuccess { tracks ->
                    tracks.firstOrNull()?.let { leader -> _leaders.update { it + (genreId to leader) } }
                }
                .onFailure { requested.remove(genreId) }
        }
    }
}

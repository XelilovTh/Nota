package com.xelilovth.nota.presentation.charts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.xelilovth.nota.domain.model.ChartGenre
import com.xelilovth.nota.domain.model.Track
import com.xelilovth.nota.domain.repository.ChartRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** The track whose cover a genre card shows, and its position in that chart (1-based). */
data class ChartCover(val track: Track, val rank: Int)

/**
 * Cover art for Home's genre cards. A card asks for its genre when it first appears; the chart is
 * then cached, so opening it afterwards is instant.
 */
@HiltViewModel
class ChartCoversViewModel @Inject constructor(
    private val chartRepository: ChartRepository,
) : ViewModel() {
    private val _tops = MutableStateFlow<Map<Int, List<Track>>>(emptyMap())
    val tops: StateFlow<Map<Int, List<Track>>> = _tops.asStateFlow()

    private val requested = mutableSetOf<Int>()

    fun load(genreId: Int) {
        if (!requested.add(genreId)) return
        viewModelScope.launch {
            chartRepository.topTracks(genreId)
                .onSuccess { tracks -> _tops.update { it + (genreId to tracks.take(COVER_CANDIDATES)) } }
                .onFailure { requested.remove(genreId) }
        }
    }

    companion object {
        private const val COVER_CANDIDATES = 8

        /**
         * One cover per genre, in display order, avoiding covers already shown by an earlier card
         * (the overall and Pop charts often share their #1). Falls back to the genre's #1.
         */
        fun distinctCovers(genres: List<ChartGenre>, tops: Map<Int, List<Track>>): Map<Int, ChartCover> {
            val used = mutableSetOf<String>()
            val covers = mutableMapOf<Int, ChartCover>()
            for (genre in genres) {
                val tracks = tops[genre.id] ?: continue
                if (tracks.isEmpty()) continue
                val index = tracks.indexOfFirst { key(it) !in used }.takeIf { it >= 0 } ?: 0
                val track = tracks[index]
                used += key(track)
                covers[genre.id] = ChartCover(track, index + 1)
            }
            return covers
        }

        private fun key(track: Track): String = track.artworkUrl ?: "id:${track.id}"
    }
}

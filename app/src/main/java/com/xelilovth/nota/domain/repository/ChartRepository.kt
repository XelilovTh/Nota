package com.xelilovth.nota.domain.repository

import com.xelilovth.nota.domain.model.Track

interface ChartRepository {
    /**
     * The most played tracks right now for a chart genre (see ChartGenres). The tracks are online
     * tracks whose stream is looked up by "artist - title" only when they are played or saved.
     */
    suspend fun topTracks(genreId: Int, forceRefresh: Boolean = false): Result<List<Track>>
}

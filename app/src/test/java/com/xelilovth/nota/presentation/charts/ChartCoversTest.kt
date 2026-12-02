package com.xelilovth.nota.presentation.charts

import com.xelilovth.nota.domain.model.ChartGenre
import com.xelilovth.nota.domain.model.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ChartCoversTest {
    private fun track(id: Long, cover: String?) = Track(
        id = id,
        uri = "nota://online/q:$id",
        title = "Song $id",
        artist = "Artist",
        album = "Album",
        durationMs = 0L,
        folder = "Online",
        isOnline = true,
        onlineId = "q:$id",
        artworkUrl = cover,
    )

    private val top = ChartGenre(0, "Top 100")
    private val pop = ChartGenre(132, "Pop")
    private val rap = ChartGenre(116, "Rap")

    @Test
    fun laterCardsSkipCoversAlreadyShown() {
        val islands = track(1, "islands.jpg")
        val tops = mapOf(
            0 to listOf(islands, track(2, "b.jpg")),
            132 to listOf(track(3, "islands.jpg"), islands, track(4, "c.jpg")),
            116 to listOf(track(5, "d.jpg")),
        )
        val covers = ChartCoversViewModel.distinctCovers(listOf(top, pop, rap), tops)

        assertEquals(ChartCover(islands, 1), covers[0])
        assertEquals(ChartCover(track(4, "c.jpg"), 3), covers[132])
        assertEquals(ChartCover(track(5, "d.jpg"), 1), covers[116])
    }

    @Test
    fun fallsBackToNumberOneWhenEveryCoverIsTaken() {
        val tops = mapOf(0 to listOf(track(1, "same.jpg")), 132 to listOf(track(2, "same.jpg")))
        val covers = ChartCoversViewModel.distinctCovers(listOf(top, pop), tops)
        assertEquals(1, covers[132]?.rank)
    }

    @Test
    fun genresWithoutDataHaveNoCover() {
        val covers = ChartCoversViewModel.distinctCovers(listOf(top, pop), mapOf(132 to emptyList()))
        assertFalse(covers.containsKey(0))
        assertFalse(covers.containsKey(132))
    }
}

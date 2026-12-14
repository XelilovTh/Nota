package com.xelilovth.nota.presentation.library

import com.xelilovth.nota.domain.model.Track
import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryGroupsTest {
    private fun track(id: Long, title: String, artist: String, album: String) = Track(
        id = id,
        uri = "content://media/$id",
        title = title,
        artist = artist,
        album = album,
        durationMs = 1_000L,
        folder = "Music",
    )

    private val library = listOf(
        track(1, "B song", "Alpha", "First"),
        track(2, "A song", "Alpha", "first"),
        track(3, "C song", "Beta", "First"),
        track(4, "Loose", "Alpha", UNKNOWN_ALBUM),
        track(5, "Mystery", UNKNOWN_ARTIST, "Second"),
    )

    @Test
    fun groupsAlbumsCaseInsensitivelyAndSkipsUnknownAlbum() {
        val albums = groupByAlbum(library)

        assertEquals(listOf("First", "Second"), albums.map { it.title })
        assertEquals(listOf("A song", "B song", "C song"), albums[0].tracks.map { it.title })
        assertEquals("Alpha · 3 tracks", albums[0].subtitle)
    }

    @Test
    fun groupsArtistsWithUnknownLast() {
        val artists = groupByArtist(library)

        assertEquals(listOf("Alpha", "Beta", UNKNOWN_ARTIST), artists.map { it.title })
        assertEquals("3 tracks · 1 album", artists[0].subtitle)
        assertEquals(listOf("A song", "B song", "Loose"), artists[0].tracks.map { it.title })
    }
}

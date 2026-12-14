package com.xelilovth.nota.presentation.library

import com.xelilovth.nota.domain.model.Track
import com.xelilovth.nota.domain.model.localeCollator

/** Library tabs (Nota for Windows: Songs / Albums / Artists). */
enum class LibraryView(val label: String) {
    SONGS("Songs"),
    ALBUMS("Albums"),
    ARTISTS("Artists"),
}

/** An album or artist page: [cover] is the track whose artwork represents the group. */
data class LibraryGroup(
    val key: String,
    val title: String,
    val subtitle: String,
    val tracks: List<Track>,
    val cover: Track,
)

internal const val UNKNOWN_ALBUM = "Unknown album"
internal const val UNKNOWN_ARTIST = "Unknown artist"

private fun groupKey(value: String): String = value.trim().lowercase()

private fun trackCount(count: Int): String = if (count == 1) "1 track" else "$count tracks"

private fun <T> List<T>.mostCommon(): T? = groupingBy { it }.eachCount().maxByOrNull { it.value }?.key

/** Albums by name; the shown artist is the most common one on the album. Unknown albums are left out. */
fun groupByAlbum(tracks: List<Track>): List<LibraryGroup> = tracks
    .filter { it.album.isNotBlank() && it.album != UNKNOWN_ALBUM }
    .groupBy { groupKey(it.album) }
    .map { (key, albumTracks) ->
        val ordered = albumTracks.sortedWith(compareBy<Track, String>(localeCollator) { it.title })
        val artist = albumTracks.map { it.artist }.mostCommon() ?: UNKNOWN_ARTIST
        LibraryGroup(
            key = "album:$key",
            title = albumTracks.first().album,
            subtitle = "$artist · ${trackCount(albumTracks.size)}",
            tracks = ordered,
            cover = ordered.first(),
        )
    }
    .sortedWith(compareBy<LibraryGroup, String>(localeCollator) { it.title })

/** Artists with their songs ordered by album, then title; "Unknown artist" goes last. */
fun groupByArtist(tracks: List<Track>): List<LibraryGroup> = tracks
    .filter { it.artist.isNotBlank() }
    .groupBy { groupKey(it.artist) }
    .map { (key, artistTracks) ->
        val ordered = artistTracks.sortedWith(
            compareBy<Track, String>(localeCollator) { it.album }.thenBy<Track, String>(localeCollator) { it.title },
        )
        val albums = artistTracks.map { it.album }.filter { it != UNKNOWN_ALBUM }.distinctBy(::groupKey).size
        val albumText = when (albums) {
            0 -> ""
            1 -> " · 1 album"
            else -> " · $albums albums"
        }
        LibraryGroup(
            key = "artist:$key",
            title = artistTracks.first().artist,
            subtitle = trackCount(artistTracks.size) + albumText,
            tracks = ordered,
            cover = ordered.first(),
        )
    }
    .sortedWith(
        compareBy<LibraryGroup> { it.title == UNKNOWN_ARTIST }.thenBy<LibraryGroup, String>(localeCollator) { it.title },
    )

package com.xelilovth.nota.data.charts

import com.xelilovth.nota.data.online.OnlineMusicRepositoryImpl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
class DeezerChartRepositoryTest {
    private val sample = """
        {"data":[
          {"id":1,"title":"Quyudan Salam","duration":405,
           "artist":{"name":"Paster"},
           "album":{"title":"Quyu","cover_medium":"https://e-cdns/medium.jpg","cover_big":"https://e-cdns/big.jpg"}},
          {"id":2,"title":"","duration":100,"artist":{"name":"Nobody"}},
          {"id":3,"title":"Kayıp Kalp","duration":180,"artist":{"name":"BLOK3"},"album":{"title":"","cover_medium":"https://m.jpg"}},
          {"id":4,"title":"Quyudan Salam","duration":405,"artist":{"name":"Paster"}}
        ],"total":4}
    """.trimIndent()

    @Test
    fun parsesTracksAsLazyOnlineTracks() {
        val tracks = DeezerChartRepository.parseChart(sample)

        assertEquals(2, tracks.size)
        val first = tracks[0]
        assertEquals("Quyudan Salam", first.title)
        assertEquals("Paster", first.artist)
        assertEquals("Quyu", first.album)
        assertEquals(405_000L, first.durationMs)
        assertEquals("https://e-cdns/big.jpg", first.artworkUrl)
        assertTrue(first.isOnline)
        assertEquals("${OnlineMusicRepositoryImpl.ONLINE_URI_PREFIX}${first.onlineId}", first.uri)
        assertEquals(OnlineMusicRepositoryImpl.stableOnlineTrackId(first.onlineId!!), first.id)
        assertEquals("Paster" to "Quyudan Salam", OnlineMusicRepositoryImpl.chartArtistAndTitle(first.onlineId!!))

        assertEquals("Online", tracks[1].album)
        assertEquals("https://m.jpg", tracks[1].artworkUrl)
    }

    @Test(expected = IOException::class)
    fun deezerErrorIsAFailure() {
        DeezerChartRepository.parseChart("""{"error":{"type":"Exception","message":"Quota limit exceeded"}}""")
    }
}

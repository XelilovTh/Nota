package com.xelilovth.nota.data.online

import com.xelilovth.nota.domain.model.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ChartOnlineIdTest {
    private fun result(videoId: String, title: String) = Track(
        id = OnlineMusicRepositoryImpl.stableOnlineTrackId(videoId),
        uri = "${OnlineMusicRepositoryImpl.ONLINE_URI_PREFIX}$videoId",
        title = title,
        artist = "Uploader",
        album = "Online",
        durationMs = 0L,
        folder = "Online",
        isOnline = true,
        onlineId = videoId,
    )

    @Test
    fun chartIdRoundTripsUnicodeAndIsUriSafe() {
        val id = OnlineMusicRepositoryImpl.chartOnlineId(" Alim Qasımov ", "Cavanlığım / Səhər?")
        assertTrue(OnlineMusicRepositoryImpl.isChartOnlineId(id))
        assertTrue(id.removePrefix("q:").all { it.isLetterOrDigit() || it == '-' || it == '_' })
        assertEquals("Alim Qasımov" to "Cavanlığım / Səhər?", OnlineMusicRepositoryImpl.chartArtistAndTitle(id))
        assertEquals(id, OnlineMusicRepositoryImpl.chartOnlineId("Alim Qasımov", "Cavanlığım / Səhər?"))
    }

    @Test
    fun youtubeIdsAreNotChartIds() {
        assertFalse(OnlineMusicRepositoryImpl.isChartOnlineId("dQw4w9WgXcQ"))
        assertNull(OnlineMusicRepositoryImpl.chartArtistAndTitle("dQw4w9WgXcQ"))
        assertNull(OnlineMusicRepositoryImpl.chartArtistAndTitle("q:!!!not-base64"))
    }

    @Test
    fun matchPrefersAResultWhoseTitleContainsTheSong() {
        val candidates = listOf(
            result("a", "Paster - Mufasa (Official Video)"),
            result("b", "Paster — Quyudan Salam"),
            result("c", "Quyudan Salam (slowed)"),
        )
        assertEquals("b", OnlineMusicRepositoryImpl.pickChartMatch(candidates, "Quyudan Salam")?.onlineId)
    }

    @Test
    fun matchIgnoresFeaturingSuffixAndFallsBackToTopResult() {
        val candidates = listOf(result("x", "Something else"), result("y", "BbY WOW"))
        assertEquals("y", OnlineMusicRepositoryImpl.pickChartMatch(candidates, "BbY WOW (feat. Someone)")?.onlineId)
        assertEquals("x", OnlineMusicRepositoryImpl.pickChartMatch(candidates, "Totally different")?.onlineId)
        assertNull(OnlineMusicRepositoryImpl.pickChartMatch(emptyList(), "Any"))
    }
}

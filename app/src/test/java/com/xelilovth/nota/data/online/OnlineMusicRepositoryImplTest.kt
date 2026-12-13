package com.xelilovth.nota.data.online

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class OnlineMusicRepositoryImplTest {

    @Test
    fun extractVideoIdFromUrlSupportsStandardShortAndEmbedUrls() {
        assertEquals("dQw4w9WgXcQ", OnlineMusicRepositoryImpl.extractVideoIdFromUrl("https://www.youtube.com/watch?v=dQw4w9WgXcQ"))
        assertEquals("dQw4w9WgXcQ", OnlineMusicRepositoryImpl.extractVideoIdFromUrl("https://youtu.be/dQw4w9WgXcQ"))
        assertEquals("dQw4w9WgXcQ", OnlineMusicRepositoryImpl.extractVideoIdFromUrl("https://www.youtube.com/shorts/dQw4w9WgXcQ"))
        assertNull(OnlineMusicRepositoryImpl.extractVideoIdFromUrl("https://example.com/other"))
    }

    @Test
    fun extractOnlineIdParsesNotaOnlinePrefix() {
        assertEquals("abc123", OnlineMusicRepositoryImpl.extractOnlineId("${OnlineMusicRepositoryImpl.ONLINE_URI_PREFIX}abc123"))
        assertNull(OnlineMusicRepositoryImpl.extractOnlineId("content://media/external/audio/media/42"))
    }

    @Test
    fun stableOnlineTrackIdIsAlwaysNegativeAndDeterministic() {
        val id1 = OnlineMusicRepositoryImpl.stableOnlineTrackId("dQw4w9WgXcQ")
        val id2 = OnlineMusicRepositoryImpl.stableOnlineTrackId("dQw4w9WgXcQ")
        val id3 = OnlineMusicRepositoryImpl.stableOnlineTrackId("otherVideo1")
        assertEquals(id1, id2)
        assertNotEquals(id1, id3)
        assertTrue(id1 < 0L)
        assertTrue(id3 < 0L)
    }

    @Test
    fun parsePlaylistLinkSupportsYouTubeYouTubeMusicAndSpotifyUrls() {
        assertEquals(
            OnlineMusicRepositoryImpl.ParsedPlaylistLink.Spotify("37i9dQZF1DXcBWIGoYBM5M"),
            OnlineMusicRepositoryImpl.parsePlaylistLink("https://open.spotify.com/playlist/37i9dQZF1DXcBWIGoYBM5M?si=abc"),
        )
        assertEquals(
            OnlineMusicRepositoryImpl.ParsedPlaylistLink.Spotify("37i9dQZF1DXcBWIGoYBM5M"),
            OnlineMusicRepositoryImpl.parsePlaylistLink("https://open.spotify.com/intl-tr/playlist/37i9dQZF1DXcBWIGoYBM5M"),
        )
        assertEquals(
            OnlineMusicRepositoryImpl.ParsedPlaylistLink.Spotify("37i9dQZF1DXcBWIGoYBM5M"),
            OnlineMusicRepositoryImpl.parsePlaylistLink("spotify:playlist:37i9dQZF1DXcBWIGoYBM5M"),
        )
        assertEquals(
            OnlineMusicRepositoryImpl.ParsedPlaylistLink.YouTube("PL123456"),
            OnlineMusicRepositoryImpl.parsePlaylistLink("https://www.youtube.com/playlist?list=PL123456"),
        )
        assertEquals(
            OnlineMusicRepositoryImpl.ParsedPlaylistLink.YouTube("PLmusic99"),
            OnlineMusicRepositoryImpl.parsePlaylistLink("https://music.youtube.com/playlist?list=PLmusic99&si=xyz"),
        )
        assertEquals(
            OnlineMusicRepositoryImpl.ParsedPlaylistLink.YouTube("PLmix42"),
            OnlineMusicRepositoryImpl.parsePlaylistLink("https://youtu.be/dQw4w9WgXcQ?list=PLmix42"),
        )
        assertNull(OnlineMusicRepositoryImpl.parsePlaylistLink("https://example.com/playlist?list=123"))
        assertNull(OnlineMusicRepositoryImpl.parsePlaylistLink("https://www.youtube.com/watch?v=dQw4w9WgXcQ"))
        assertNull(OnlineMusicRepositoryImpl.parsePlaylistLink("   "))
    }
}

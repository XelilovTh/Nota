package com.xelilovth.nota.data.charts

import com.xelilovth.nota.data.online.OnlineMusicRepositoryImpl
import com.xelilovth.nota.di.IoDispatcher
import com.xelilovth.nota.domain.model.Track
import com.xelilovth.nota.domain.repository.ChartRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Top charts from Deezer's public API (no key). Deezer tailors charts to the caller's region, so
 * listeners get what is popular around them plus global hits.
 *
 * Chart entries carry clean title/artist/cover data but no playable stream. Each becomes an online
 * track with a "q:" online id (see [OnlineMusicRepositoryImpl.chartOnlineId]); the stream is looked
 * up by "artist - title" only when the track is played or saved, so opening a 100-track chart costs
 * one request.
 */
@Singleton
class DeezerChartRepository @Inject constructor(
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : ChartRepository {
    private data class Cached(val tracks: List<Track>, val savedAtMs: Long)

    private val cache = ConcurrentHashMap<Int, Cached>()

    override suspend fun topTracks(genreId: Int, forceRefresh: Boolean): Result<List<Track>> =
        withContext(ioDispatcher) {
            val now = System.currentTimeMillis()
            val cached = cache[genreId]
            if (!forceRefresh && cached != null && now - cached.savedAtMs < CACHE_TTL_MS) {
                return@withContext Result.success(cached.tracks)
            }
            runCatching {
                val tracks = parseChart(fetch("$API_BASE/chart/$genreId/tracks?limit=$CHART_SIZE"))
                cache[genreId] = Cached(tracks, now)
                tracks
            }.recoverCatching { error ->
                // A stale chart is better than an error screen when the network blips.
                cached?.tracks ?: throw error
            }
        }

    private fun fetch(url: String): String {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            setRequestProperty("Accept", "application/json")
        }
        try {
            if (connection.responseCode !in 200..299) throw IOException("HTTP ${connection.responseCode}")
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        private const val API_BASE = "https://api.deezer.com"
        private const val CHART_SIZE = 100
        private const val TIMEOUT_MS = 15_000
        private const val CACHE_TTL_MS = 3 * 60 * 60 * 1000L

        /** Parses a Deezer `/chart/{id}/tracks` response into lazily resolved online tracks. */
        fun parseChart(json: String): List<Track> {
            val root = JSONObject(json)
            root.optJSONObject("error")?.let { throw IOException(it.optString("message", "Deezer error")) }
            val items = root.optJSONArray("data") ?: return emptyList()
            return (0 until items.length()).mapNotNull { index ->
                val item = items.optJSONObject(index) ?: return@mapNotNull null
                val title = item.optString("title").trim()
                val artist = item.optJSONObject("artist")?.optString("name").orEmpty().trim()
                if (title.isEmpty() || artist.isEmpty()) return@mapNotNull null
                val album = item.optJSONObject("album")
                val onlineId = OnlineMusicRepositoryImpl.chartOnlineId(artist, title)
                Track(
                    id = OnlineMusicRepositoryImpl.stableOnlineTrackId(onlineId),
                    uri = "${OnlineMusicRepositoryImpl.ONLINE_URI_PREFIX}$onlineId",
                    title = title,
                    artist = artist,
                    album = album?.optString("title").orEmpty().ifBlank { "Online" },
                    durationMs = item.optLong("duration", 0L).coerceAtLeast(0L) * 1_000L,
                    folder = "Online",
                    isOnline = true,
                    onlineId = onlineId,
                    artworkUrl = album?.optString("cover_big")?.takeIf { it.isNotBlank() }
                        ?: album?.optString("cover_medium")?.takeIf { it.isNotBlank() },
                )
            }.distinctBy { it.onlineId }
        }
    }
}

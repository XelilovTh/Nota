package com.xelilovth.nota.data.online

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.xelilovth.nota.data.media.StreamCacheHolder
import com.xelilovth.nota.di.IoDispatcher
import com.xelilovth.nota.domain.model.OfflineStorageLocation
import com.xelilovth.nota.domain.model.Track
import com.xelilovth.nota.domain.repository.ImportedPlaylist
import com.xelilovth.nota.domain.repository.OnlineMusicRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.playlist.PlaylistInfo
import org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeSearchQueryHandlerFactory
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem

@Singleton
class OnlineMusicRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : OnlineMusicRepository {

    private data class CachedStreamUrl(val url: String, val savedAtMs: Long)

    private val offlineDir by lazy { File(context.filesDir, OFFLINE_DIR_NAME).apply { mkdirs() } }
    private val offlineIndexFile by lazy { File(context.filesDir, OFFLINE_INDEX_FILE) }
    private val onlineMetaFile by lazy { File(context.filesDir, ONLINE_META_FILE) }

    private val streamUrlCache = ConcurrentHashMap<String, CachedStreamUrl>()
    private val videoUrlCache = ConcurrentHashMap<String, CachedStreamUrl>()
    private val chartMatchPrefs by lazy { context.getSharedPreferences(CHART_MATCH_PREFS, Context.MODE_PRIVATE) }
    private val onlineMetaMap = ConcurrentHashMap<Long, Track>()

    private val _offlineTracks = MutableStateFlow<List<Track>>(emptyList())
    override val offlineTracks: StateFlow<List<Track>> = _offlineTracks.asStateFlow()

    private val _cachedOnlineTracks = MutableStateFlow<List<Track>>(emptyList())
    override val cachedOnlineTracks: StateFlow<List<Track>> = _cachedOnlineTracks.asStateFlow()

    private val _downloadProgress = MutableStateFlow<Map<Long, Int>>(emptyMap())
    override val downloadProgress: StateFlow<Map<Long, Int>> = _downloadProgress.asStateFlow()

    private val _downloadedOnlineIds = MutableStateFlow<Set<String>>(emptySet())
    override val downloadedOnlineIds: StateFlow<Set<String>> = _downloadedOnlineIds.asStateFlow()

    init {
        loadOnlineMetaFromDisk()
        loadOfflineTracksFromDisk()
    }

    override suspend fun searchOnline(query: String): Result<List<Track>> = withContext(ioDispatcher) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return@withContext Result.success(emptyList())

        try {
            val newPipeResults = runCatching { searchViaNewPipe(trimmed) }
                .onFailure { if (it is CancellationException) throw it }
                .getOrNull()
                ?.takeIf { it.isNotEmpty() }

            val tracks = newPipeResults ?: searchViaPiped(trimmed)
            tracks.forEach(::cacheOnlineTrackInternal)
            persistOnlineMeta()
            Result.success(tracks)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Result.failure(error)
        }
    }

    override suspend fun importPlaylistFromUrl(rawUrl: String): Result<ImportedPlaylist> = withContext(ioDispatcher) {
        try {
            val target = parsePlaylistLink(rawUrl)
                ?: return@withContext Result.failure(
                    IllegalArgumentException("Paste a YouTube, YouTube Music, or public Spotify playlist link."),
                )
            val imported = when (target) {
                is ParsedPlaylistLink.Spotify -> importSpotifyPlaylist(target.playlistId)
                is ParsedPlaylistLink.YouTube -> importYouTubePlaylist(target.listId)
            }
            imported.tracks.forEach(::cacheOnlineTrackInternal)
            persistOnlineMeta()
            Result.success(imported)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Result.failure(error)
        }
    }

    override suspend fun resolveMusicVideoUrl(
        title: String,
        artist: String,
        durationMs: Long,
    ): String? = withContext(ioDispatcher) {
        val cleanTitle = title.trim()
        val cleanArtist = artist.trim()
        if (cleanTitle.isBlank() || cleanArtist.isBlank() || cleanArtist.equals("Unknown artist", ignoreCase = true)) {
            return@withContext null
        }
        val key = "${normalizeForMatch(cleanArtist)}|${normalizeForMatch(cleanTitle)}"
        val now = System.currentTimeMillis()
        videoUrlCache[key]?.takeIf { now - it.savedAtMs < STREAM_URL_TTL_MS }?.let {
            return@withContext it.url.ifBlank { null }
        }
        try {
            ensureNewPipeInitialized()
            val extractor = ServiceList.YouTube.getSearchExtractor("$cleanArtist $cleanTitle official music video")
                .apply { fetchPage() }
            val candidates = extractor.initialPage.items
                .filterIsInstance<StreamInfoItem>()
                .take(8)
            val best = candidates
                .mapNotNull { item ->
                    val videoId = extractVideoIdFromUrl(item.url) ?: return@mapNotNull null
                    videoId to scoreMusicVideo(item, cleanArtist, cleanTitle, durationMs)
                }
                .maxByOrNull { it.second }
            if (best == null || best.second < 6) {
                videoUrlCache[key] = CachedStreamUrl("", now)
                return@withContext null
            }
            val info = StreamInfo.getInfo(ServiceList.YouTube, "https://www.youtube.com/watch?v=${best.first}")
            val videoUrl = info.videoOnlyStreams
                .filter { it.height in 1..720 && it.format?.mimeType?.contains("mp4", ignoreCase = true) == true }
                .maxByOrNull { it.height }
                ?.content
                ?: info.videoStreams
                    .filter { it.height in 1..720 }
                    .maxByOrNull { it.height }
                    ?.content
                ?: info.videoOnlyStreams.firstOrNull { it.height in 1..720 }?.content
                ?: info.videoStreams.firstOrNull()?.content
            videoUrlCache[key] = CachedStreamUrl(videoUrl.orEmpty(), now)
            videoUrl
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            videoUrlCache[key] = CachedStreamUrl("", now)
            null
        }
    }

    private fun scoreMusicVideo(
        item: StreamInfoItem,
        artist: String,
        title: String,
        durationMs: Long,
    ): Int {
        val vTitle = item.name.orEmpty()
        val vAuthor = item.uploaderName.orEmpty()
        val baseTitle = title
            .substringBefore(" (")
            .substringBefore(" [")
            .substringBefore(" - ")
            .trim()
            .ifBlank { title }
        val vt = normalizeForMatch(vTitle)
        val tt = normalizeForMatch(baseTitle)
        val va = normalizeForMatch(vAuthor)
        val ta = normalizeForMatch(artist.substringBefore(','))
        if (vt.isEmpty() || tt.isEmpty()) return -10
        var score = 0
        if (vt.contains(tt)) score += 4
        if (ta.isNotEmpty() && (va.contains(ta) || vt.contains(ta))) score += 3
        if (MV_POSITIVE_REGEX.containsMatchIn(vTitle)) score += 3
        if (MV_NEGATIVE_REGEX.containsMatchIn(vTitle) && !MV_NEGATIVE_REGEX.containsMatchIn(title)) score -= 5
        if (durationMs > 0L && item.duration > 0L) {
            val diff = kotlin.math.abs(item.duration * 1_000L - durationMs)
            score += when {
                diff <= 15_000L -> 3
                diff <= 35_000L -> 1
                diff > 60_000L -> -6
                else -> 0
            }
        }
        return score
    }

    override suspend fun resolveStreamUrl(onlineId: String): String? = withContext(ioDispatcher) {
        val cleanId = onlineId.trim()
        if (cleanId.isBlank()) return@withContext null

        _offlineTracks.value.firstOrNull { it.onlineId == cleanId }?.let { local ->
            if (localUriExists(local.uri)) return@withContext local.uri
        }

        val now = System.currentTimeMillis()
        val cached = streamUrlCache[cleanId]
        if (cached != null && now - cached.savedAtMs < STREAM_URL_TTL_MS) {
            return@withContext cached.url
        }

        // Chart tracks ("q:" ids) are looked up by "artist - title" the first time they play.
        val videoId = if (isChartOnlineId(cleanId)) resolveChartVideoId(cleanId) ?: return@withContext null else cleanId

        val resolved = runCatching { resolveViaNewPipe(videoId) }
            .onFailure { if (it is CancellationException) throw it }
            .getOrNull()
            ?: resolveViaPiped(videoId)

        if (!resolved.isNullOrBlank()) {
            streamUrlCache[cleanId] = CachedStreamUrl(resolved, now)
        }
        resolved
    }

    override suspend fun downloadForOffline(
        track: Track,
        location: OfflineStorageLocation,
    ): Result<Track> = withContext(ioDispatcher) {
        val onlineId = track.onlineId ?: extractOnlineId(track.uri)
            ?: return@withContext Result.failure(IllegalArgumentException("Track has no online ID"))

        _offlineTracks.value.firstOrNull { it.onlineId == onlineId }?.let { existing ->
            if (localUriExists(existing.uri)) return@withContext Result.success(existing)
        }

        var alreadyInProgress = false
        _downloadProgress.update { current ->
            alreadyInProgress = current.containsKey(track.id)
            if (alreadyInProgress) current else current + (track.id to 0)
        }
        if (alreadyInProgress) {
            return@withContext Result.failure(IllegalStateException("Download already in progress"))
        }

        val tempFile = File(offlineDir, "$onlineId.m4a.part")
        try {
            fetchAudioToFile(track.id, onlineId, tempFile)

            val savedUri = when (location) {
                OfflineStorageLocation.APP_INTERNAL -> moveToInternal(tempFile, onlineId)
                OfflineStorageLocation.PUBLIC_MUSIC -> publishToPublicMusic(track, onlineId, tempFile)
            }

            val savedTrack = track.copy(
                uri = savedUri,
                folder = if (location == OfflineStorageLocation.PUBLIC_MUSIC) PUBLIC_FOLDER_NAME else OFFLINE_FOLDER_NAME,
                isOnline = false,
                onlineId = onlineId,
            )
            val updated = (_offlineTracks.value.filterNot { it.onlineId == onlineId } + savedTrack)
            _offlineTracks.value = updated
            _downloadedOnlineIds.value = updated.mapNotNull { it.onlineId }.toSet()
            persistOfflineTracks(updated)
            Result.success(savedTrack)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Result.failure(error)
        } finally {
            if (tempFile.exists()) tempFile.delete()
            _downloadProgress.update { it - track.id }
        }
    }

    override suspend fun removeOfflineTrack(track: Track): Unit = withContext(ioDispatcher) {
        val onlineId = track.onlineId
        val target = _offlineTracks.value.firstOrNull {
            it.id == track.id || (onlineId != null && it.onlineId == onlineId)
        } ?: track

        runCatching {
            val parsed = Uri.parse(target.uri)
            when (parsed.scheme) {
                "file" -> parsed.path?.let { File(it).delete() }
                "content" -> context.contentResolver.delete(parsed, null, null)
                else -> Unit
            }
        }

        val updated = _offlineTracks.value.filterNot {
            it.id == target.id || (onlineId != null && it.onlineId == onlineId)
        }
        _offlineTracks.value = updated
        _downloadedOnlineIds.value = updated.mapNotNull { it.onlineId }.toSet()
        persistOfflineTracks(updated)
    }

    override fun getCachedOnlineTracks(): List<Track> = onlineMetaMap.values.toList()

    override fun cacheOnlineTrack(track: Track) {
        if (!track.isOnline) return
        cacheOnlineTrackInternal(track)
        persistOnlineMeta()
    }

    /** Finds (once, then remembers) the YouTube video for a chart track's "artist - title". */
    private fun resolveChartVideoId(onlineId: String): String? {
        chartMatchPrefs.getString(onlineId, null)?.let { return it }
        val (artist, title) = chartArtistAndTitle(onlineId) ?: return null
        val query = "$artist $title"
        val candidates = runCatching { searchViaNewPipe(query) }
            .onFailure { if (it is CancellationException) throw it }
            .getOrNull()
            .orEmpty()
            .ifEmpty { searchViaPiped(query) }
        val videoId = pickChartMatch(candidates, title)?.onlineId ?: return null
        chartMatchPrefs.edit().putString(onlineId, videoId).apply()
        return videoId
    }

    private fun searchViaNewPipe(query: String): List<Track> {
        ensureNewPipeInitialized()
        val extractor = runCatching {
            ServiceList.YouTube.getSearchExtractor(
                query,
                listOf(YoutubeSearchQueryHandlerFactory.MUSIC_SONGS),
                "",
            ).apply { fetchPage() }
        }.getOrElse {
            ServiceList.YouTube.getSearchExtractor(query).apply { fetchPage() }
        }

        return extractor.initialPage.items
            .filterIsInstance<StreamInfoItem>()
            .mapNotNull { item ->
                val videoId = extractVideoIdFromUrl(item.url) ?: return@mapNotNull null
                val durationMs = if (item.duration > 0L) item.duration * 1_000L else 0L
                val thumbUrl = item.thumbnails.maxByOrNull { it.width }?.url
                Track(
                    id = stableOnlineTrackId(videoId),
                    uri = "$ONLINE_URI_PREFIX$videoId",
                    title = item.name.orEmpty().ifBlank { "Unknown track" },
                    artist = item.uploaderName.orEmpty().ifBlank { "Unknown artist" },
                    album = "Online",
                    durationMs = durationMs,
                    folder = "Online",
                    isOnline = true,
                    onlineId = videoId,
                    artworkUrl = thumbUrl,
                )
            }
            .distinctBy { it.onlineId }
            .take(MAX_SEARCH_RESULTS)
    }

    private fun searchViaPiped(query: String): List<Track> {
        val encoded = Uri.encode(query)
        for (baseUrl in PIPED_INSTANCES) {
            val url = "$baseUrl/search?q=$encoded&filter=music_songs"
            val json = runCatching { requestJson(url) }
                .onFailure { if (it is CancellationException) throw it }
                .getOrNull() ?: continue
            val items = json.optJSONArray("items") ?: continue
            val parsed = (0 until items.length()).mapNotNull { index ->
                val obj = items.optJSONObject(index) ?: return@mapNotNull null
                val rawUrl = obj.optString("url")
                val videoId = extractVideoIdFromUrl(rawUrl) ?: return@mapNotNull null
                val durationSec = obj.optLong("duration", 0L)
                Track(
                    id = stableOnlineTrackId(videoId),
                    uri = "$ONLINE_URI_PREFIX$videoId",
                    title = obj.optString("title").ifBlank { "Unknown track" },
                    artist = obj.optString("uploaderName").ifBlank { "Unknown artist" },
                    album = "Online",
                    durationMs = if (durationSec > 0L) durationSec * 1_000L else 0L,
                    folder = "Online",
                    isOnline = true,
                    onlineId = videoId,
                    artworkUrl = obj.optString("thumbnail").takeIf { it.isNotBlank() },
                )
            }
            if (parsed.isNotEmpty()) return parsed.distinctBy { it.onlineId }.take(MAX_SEARCH_RESULTS)
        }
        return emptyList()
    }

    private fun resolveViaNewPipe(onlineId: String): String? {
        ensureNewPipeInitialized()
        val info = StreamInfo.getInfo(ServiceList.YouTube, "https://www.youtube.com/watch?v=$onlineId")
        return pickBestAudioStream(info.audioStreams)?.content
    }

    private fun pickBestAudioStream(streams: List<AudioStream>): AudioStream? {
        val valid = streams.filter { !it.content.isNullOrBlank() }
        if (valid.isEmpty()) return null
        val m4a = valid.filter {
            it.format?.suffix.equals("m4a", ignoreCase = true) ||
                it.format?.mimeType?.contains("mp4", ignoreCase = true) == true
        }
        val pool = if (m4a.isNotEmpty()) m4a else valid
        return pool.filter { it.averageBitrate in 64..192 }.maxByOrNull { it.averageBitrate }
            ?: pool.maxByOrNull { it.averageBitrate }
    }

    private fun resolveViaPiped(onlineId: String): String? {
        for (baseUrl in PIPED_INSTANCES) {
            val json = runCatching { requestJson("$baseUrl/streams/$onlineId") }
                .onFailure { if (it is CancellationException) throw it }
                .getOrNull() ?: continue
            val audioStreams = json.optJSONArray("audioStreams") ?: continue
            var fallbackUrl: String? = null
            var bestBitrate = -1
            var bestM4aUrl: String? = null
            var bestM4aBitrate = -1
            for (i in 0 until audioStreams.length()) {
                val stream = audioStreams.optJSONObject(i) ?: continue
                val url = stream.optString("url").takeIf { it.isNotBlank() } ?: continue
                val mime = stream.optString("mimeType")
                val bitrate = stream.optInt("bitrate", 0)
                if (mime.contains("mp4", ignoreCase = true) && bitrate > bestM4aBitrate) {
                    bestM4aBitrate = bitrate
                    bestM4aUrl = url
                }
                if (bitrate > bestBitrate) {
                    bestBitrate = bitrate
                    fallbackUrl = url
                }
            }
            val picked = bestM4aUrl ?: fallbackUrl
            if (!picked.isNullOrBlank()) return picked
        }
        return null
    }

    /**
     * Fills [target] with the track's audio. A track the player already streamed completely is
     * copied from the stream cache without touching the network; otherwise it is fetched with
     * parallel range requests (see [ChunkedHttpDownloader]), retrying once with a freshly
     * resolved URL if the cached stream URL has expired.
     */
    private suspend fun fetchAudioToFile(trackId: Long, onlineId: String, target: File) {
        val copiedFromCache = try {
            StreamCacheHolder.copyFullyCachedOnlineTrack(context, onlineId, target)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            false
        }
        if (copiedFromCache) {
            _downloadProgress.update { it + (trackId to 100) }
            return
        }

        val lastPercent = AtomicInteger(0)
        val onProgress: (Long, Long) -> Unit = { downloaded, total ->
            if (total > 0L) {
                val percent = ((downloaded * 100L) / total).toInt().coerceIn(0, 99)
                val previous = lastPercent.get()
                if (percent > previous && lastPercent.compareAndSet(previous, percent)) {
                    _downloadProgress.update { it + (trackId to percent) }
                }
            }
        }

        val streamUrl = resolveStreamUrl(onlineId) ?: throw IOException("Could not resolve audio stream")
        try {
            ChunkedHttpDownloader.download(streamUrl, target, DOWNLOAD_USER_AGENT, onProgress)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (firstError: IOException) {
            streamUrlCache.remove(onlineId)
            val freshUrl = resolveStreamUrl(onlineId) ?: throw firstError
            lastPercent.set(0)
            ChunkedHttpDownloader.download(freshUrl, target, DOWNLOAD_USER_AGENT, onProgress)
        }
        _downloadProgress.update { it + (trackId to 100) }
    }

    private fun moveToInternal(source: File, onlineId: String): String {
        if (!offlineDir.exists()) offlineDir.mkdirs()
        val targetFile = File(offlineDir, "$onlineId.m4a")
        if (targetFile.exists()) targetFile.delete()
        if (!source.renameTo(targetFile)) {
            source.copyTo(targetFile, overwrite = true)
            source.delete()
        }
        return Uri.fromFile(targetFile).toString()
    }

    private fun publishToPublicMusic(track: Track, onlineId: String, source: File): String {
        val safeTitle = track.title.replace(Regex("[\\\\/:*?\"<>|]"), "_").take(50).trim().ifBlank { onlineId }
        val fileName = "${safeTitle}_$onlineId.m4a"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Audio.Media.TITLE, track.title)
                put(MediaStore.Audio.Media.ARTIST, track.artist)
                put(MediaStore.Audio.Media.MIME_TYPE, "audio/mp4")
                put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/$PUBLIC_FOLDER_NAME")
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val insertedUri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IOException("Failed to create MediaStore entry")
            try {
                resolver.openOutputStream(insertedUri)?.use { output ->
                    source.inputStream().use { input -> input.copyTo(output, COPY_BUFFER_SIZE) }
                } ?: throw IOException("Failed to open MediaStore output stream")
                val doneValues = ContentValues().apply {
                    put(MediaStore.Audio.Media.IS_PENDING, 0)
                }
                resolver.update(insertedUri, doneValues, null, null)
                return insertedUri.toString()
            } catch (t: Throwable) {
                resolver.delete(insertedUri, null, null)
                throw t
            }
        } else {
            @Suppress("DEPRECATION")
            val musicDir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC),
                PUBLIC_FOLDER_NAME,
            ).apply { mkdirs() }
            val targetFile = File(musicDir, fileName)
            source.copyTo(targetFile, overwrite = true)
            MediaScannerConnection.scanFile(context, arrayOf(targetFile.absolutePath), arrayOf("audio/mp4"), null)
            return Uri.fromFile(targetFile).toString()
        }
    }

    private fun localUriExists(uriString: String): Boolean {
        val parsed = Uri.parse(uriString)
        return when (parsed.scheme) {
            "file" -> parsed.path?.let { File(it).exists() } == true
            "content" -> runCatching {
                context.contentResolver.openAssetFileDescriptor(parsed, "r")?.use { true } ?: false
            }.getOrDefault(false)
            else -> false
        }
    }

    private fun cacheOnlineTrackInternal(track: Track) {
        onlineMetaMap[track.id] = track
        _cachedOnlineTracks.value = onlineMetaMap.values.toList()
    }

    private fun persistOnlineMeta() {
        runCatching {
            val array = JSONArray()
            onlineMetaMap.values.take(MAX_ONLINE_META_ENTRIES).forEach { track ->
                array.put(trackToJson(track))
            }
            onlineMetaFile.writeText(array.toString(), Charsets.UTF_8)
        }
    }

    private fun loadOnlineMetaFromDisk() {
        runCatching {
            if (!onlineMetaFile.exists()) return
            val array = JSONArray(onlineMetaFile.readText(Charsets.UTF_8))
            for (i in 0 until array.length()) {
                val track = jsonToTrack(array.optJSONObject(i) ?: continue) ?: continue
                onlineMetaMap[track.id] = track
            }
            _cachedOnlineTracks.value = onlineMetaMap.values.toList()
        }
    }

    private fun persistOfflineTracks(tracks: List<Track>) {
        runCatching {
            val array = JSONArray()
            tracks.forEach { array.put(trackToJson(it)) }
            offlineIndexFile.writeText(array.toString(), Charsets.UTF_8)
        }
    }

    private fun loadOfflineTracksFromDisk() {
        runCatching {
            if (!offlineIndexFile.exists()) return
            val array = JSONArray(offlineIndexFile.readText(Charsets.UTF_8))
            val loaded = (0 until array.length()).mapNotNull { index ->
                val track = jsonToTrack(array.optJSONObject(index) ?: return@mapNotNull null)
                track?.takeIf { localUriExists(it.uri) }
            }
            _offlineTracks.value = loaded
            _downloadedOnlineIds.value = loaded.mapNotNull { it.onlineId }.toSet()
        }
    }

    private fun trackToJson(track: Track): JSONObject = JSONObject().apply {
        put("id", track.id)
        put("uri", track.uri)
        put("title", track.title)
        put("artist", track.artist)
        put("album", track.album)
        put("durationMs", track.durationMs)
        put("folder", track.folder)
        put("isOnline", track.isOnline)
        if (track.onlineId != null) put("onlineId", track.onlineId)
        if (track.artworkUrl != null) put("artworkUrl", track.artworkUrl)
    }

    private fun jsonToTrack(obj: JSONObject): Track? {
        val uri = obj.optString("uri").takeIf { it.isNotBlank() } ?: return null
        return Track(
            id = obj.optLong("id"),
            uri = uri,
            title = obj.optString("title"),
            artist = obj.optString("artist"),
            album = obj.optString("album"),
            durationMs = obj.optLong("durationMs"),
            folder = obj.optString("folder"),
            isOnline = obj.optBoolean("isOnline", false),
            onlineId = obj.optString("onlineId").takeIf { it.isNotBlank() },
            artworkUrl = obj.optString("artworkUrl").takeIf { it.isNotBlank() },
        )
    }

    private fun importSpotifyPlaylist(playlistId: String): ImportedPlaylist {
        val encoded = URLEncoder.encode(playlistId, Charsets.UTF_8.name())
        val html = requestText(
            url = "https://open.spotify.com/embed/playlist/$encoded",
            accept = "text/html,application/xhtml+xml",
            userAgent = "Mozilla/5.0",
            timeoutMs = 15_000,
        ) ?: throw IOException("Could not reach Spotify (check your connection).")

        val nextDataMatch = SPOTIFY_NEXT_DATA_REGEX.find(html)
            ?: throw IllegalStateException("Could not read Spotify playlist (make sure it is public).")
        val root = runCatching { JSONObject(nextDataMatch.groupValues[1]) }.getOrNull()
            ?: throw IllegalStateException("Could not parse Spotify playlist data.")
        val entity = root.optJSONObject("props")
            ?.optJSONObject("pageProps")
            ?.optJSONObject("state")
            ?.optJSONObject("data")
            ?.optJSONObject("entity")
        val trackList = entity?.optJSONArray("trackList")
        if (trackList == null || trackList.length() == 0) {
            throw IllegalStateException("Could not read Spotify playlist (make sure it is public).")
        }

        val name = entity.optString("name").trim().ifBlank { "Spotify playlist" }
        val fallbackArt = entity.optJSONObject("coverArt")
            ?.optJSONArray("sources")
            ?.optJSONObject(0)
            ?.optString("url")
            ?.takeIf { it.isNotBlank() }

        val seen = HashSet<String>()
        val tracks = buildList {
            for (i in 0 until trackList.length()) {
                val item = trackList.optJSONObject(i) ?: continue
                val title = item.optString("title").trim()
                if (title.isBlank()) continue
                val artist = item.optString("subtitle")
                    .replace('\u00A0', ' ')
                    .trim()
                    .ifBlank { "Unknown artist" }
                val onlineId = chartOnlineId(artist, title)
                if (!seen.add(onlineId)) continue
                val artworkUrl = item.optJSONArray("images")
                    ?.optJSONObject(0)
                    ?.optString("url")
                    ?.takeIf { it.isNotBlank() }
                    ?: fallbackArt
                add(
                    Track(
                        id = stableOnlineTrackId(onlineId),
                        uri = "$ONLINE_URI_PREFIX$onlineId",
                        title = title,
                        artist = artist,
                        album = name,
                        durationMs = item.optLong("duration", 0L).coerceAtLeast(0L),
                        folder = "Online",
                        isOnline = true,
                        onlineId = onlineId,
                        artworkUrl = artworkUrl,
                    ),
                )
            }
        }
        if (tracks.isEmpty()) {
            throw IllegalStateException("No playable tracks found in that Spotify playlist.")
        }
        return ImportedPlaylist(name = name, tracks = tracks)
    }

    private fun importYouTubePlaylist(listId: String): ImportedPlaylist {
        val newPipeResult = runCatching { importYouTubePlaylistViaNewPipe(listId) }
            .onFailure { if (it is CancellationException) throw it }
            .getOrNull()
            ?.takeIf { it.tracks.isNotEmpty() }
        if (newPipeResult != null) return newPipeResult

        return importYouTubePlaylistViaPiped(listId)
            ?: throw IllegalStateException("No playable tracks found in that YouTube playlist.")
    }

    private fun importYouTubePlaylistViaNewPipe(listId: String): ImportedPlaylist {
        ensureNewPipeInitialized()
        val encoded = URLEncoder.encode(listId, Charsets.UTF_8.name())
        val playlistUrl = "https://www.youtube.com/playlist?list=$encoded"
        val info = PlaylistInfo.getInfo(ServiceList.YouTube, playlistUrl)
        val name = info.name.orEmpty().trim().ifBlank { "YouTube playlist" }

        val collected = ArrayList<StreamInfoItem>()
        collected.addAll(info.relatedItems.filterIsInstance<StreamInfoItem>())
        var nextPage = info.nextPage
        var pageCount = 0
        while (nextPage != null && collected.size < MAX_IMPORTED_PLAYLIST_TRACKS && pageCount < MAX_PLAYLIST_PAGES) {
            val more = runCatching { PlaylistInfo.getMoreItems(ServiceList.YouTube, playlistUrl, nextPage) }
                .onFailure { if (it is CancellationException) throw it }
                .getOrNull() ?: break
            val items = more.items.filterIsInstance<StreamInfoItem>()
            if (items.isEmpty()) break
            collected.addAll(items)
            nextPage = more.nextPage
            pageCount++
        }

        val seen = HashSet<String>()
        val tracks = collected.mapNotNull { item ->
            val videoId = extractVideoIdFromUrl(item.url) ?: return@mapNotNull null
            val title = item.name.orEmpty().trim()
            if (title.isBlank() || title == "[Deleted video]" || title == "[Private video]") return@mapNotNull null
            if (!seen.add(videoId)) return@mapNotNull null
            val artist = item.uploaderName.orEmpty()
                .replace(TOPIC_SUFFIX_REGEX, "")
                .trim()
                .ifBlank { "YouTube" }
            val thumbUrl = item.thumbnails.maxByOrNull { it.width * it.height }?.url
                ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
            Track(
                id = stableOnlineTrackId(videoId),
                uri = "$ONLINE_URI_PREFIX$videoId",
                title = title,
                artist = artist,
                album = name,
                durationMs = if (item.duration > 0L) item.duration * 1_000L else 0L,
                folder = "Online",
                isOnline = true,
                onlineId = videoId,
                artworkUrl = thumbUrl,
            )
        }.take(MAX_IMPORTED_PLAYLIST_TRACKS)

        return ImportedPlaylist(name = name, tracks = tracks)
    }

    private fun importYouTubePlaylistViaPiped(listId: String): ImportedPlaylist? {
        val encoded = Uri.encode(listId)
        for (baseUrl in PIPED_INSTANCES) {
            val json = runCatching { requestJson("$baseUrl/playlists/$encoded") }
                .onFailure { if (it is CancellationException) throw it }
                .getOrNull() ?: continue
            val name = json.optString("name").trim().ifBlank { "YouTube playlist" }
            val related = json.optJSONArray("relatedStreams") ?: continue
            val seen = HashSet<String>()
            val tracks = (0 until related.length()).mapNotNull { index ->
                val obj = related.optJSONObject(index) ?: return@mapNotNull null
                val videoId = extractVideoIdFromUrl(obj.optString("url")) ?: return@mapNotNull null
                val title = obj.optString("title").trim()
                if (title.isBlank() || title == "[Deleted video]" || title == "[Private video]") return@mapNotNull null
                if (!seen.add(videoId)) return@mapNotNull null
                val artist = obj.optString("uploaderName")
                    .replace(TOPIC_SUFFIX_REGEX, "")
                    .trim()
                    .ifBlank { "YouTube" }
                val durationSec = obj.optLong("duration", 0L)
                Track(
                    id = stableOnlineTrackId(videoId),
                    uri = "$ONLINE_URI_PREFIX$videoId",
                    title = title,
                    artist = artist,
                    album = name,
                    durationMs = if (durationSec > 0L) durationSec * 1_000L else 0L,
                    folder = "Online",
                    isOnline = true,
                    onlineId = videoId,
                    artworkUrl = obj.optString("thumbnail").takeIf { it.isNotBlank() }
                        ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
                )
            }.take(MAX_IMPORTED_PLAYLIST_TRACKS)
            if (tracks.isNotEmpty()) return ImportedPlaylist(name = name, tracks = tracks)
        }
        return null
    }

    private fun requestJson(url: String): JSONObject? {
        val body = requestText(url, accept = "application/json") ?: return null
        return runCatching { JSONObject(body) }.getOrNull()
    }

    private fun requestText(
        url: String,
        accept: String,
        userAgent: String = DOWNLOAD_USER_AGENT,
        timeoutMs: Int = 10_000,
    ): String? {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
            setRequestProperty("Accept", accept)
            setRequestProperty("User-Agent", userAgent)
        }
        return try {
            if (connection.responseCode !in 200..299) return null
            connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private fun ensureNewPipeInitialized() {
        if (newPipeInitialized) return
        synchronized(NewPipeLock) {
            if (!newPipeInitialized) {
                NewPipe.init(NewPipeDownloader, Localization.DEFAULT)
                newPipeInitialized = true
            }
        }
    }

    sealed interface ParsedPlaylistLink {
        data class Spotify(val playlistId: String) : ParsedPlaylistLink
        data class YouTube(val listId: String) : ParsedPlaylistLink
    }

    companion object {
        const val ONLINE_URI_PREFIX = "nota://online/"
        private const val OFFLINE_DIR_NAME = "offline_tracks"
        private const val OFFLINE_INDEX_FILE = "offline_tracks.json"
        private const val ONLINE_META_FILE = "online_tracks_meta.json"
        private const val OFFLINE_FOLDER_NAME = "Offline"
        private const val PUBLIC_FOLDER_NAME = "Nota"
        private const val STREAM_URL_TTL_MS = 2 * 60 * 60 * 1_000L
        private const val MAX_SEARCH_RESULTS = 25
        private const val MAX_ONLINE_META_ENTRIES = 2000
        private const val MAX_IMPORTED_PLAYLIST_TRACKS = 250
        private const val MAX_PLAYLIST_PAGES = 4
        private const val COPY_BUFFER_SIZE = 64 * 1024
        private const val DOWNLOAD_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
        private val PIPED_INSTANCES = listOf(
            "https://pipedapi.kavin.rocks",
            "https://pipedapi.tokhmi.xyz",
            "https://api.piped.private.coffee",
        )
        private val NewPipeLock = Any()

        private val SPOTIFY_PLAYLIST_REGEX = Regex(
            """open\.spotify\.com/(?:intl-[a-z-]+/)?playlist/([A-Za-z0-9]+)|spotify:playlist:([A-Za-z0-9]+)""",
            RegexOption.IGNORE_CASE,
        )
        private val SPOTIFY_NEXT_DATA_REGEX = Regex(
            """<script id="__NEXT_DATA__"[^>]*>([\s\S]*?)</script>""",
        )
        private val TOPIC_SUFFIX_REGEX = Regex("""\s*-\s*Topic$""", RegexOption.IGNORE_CASE)
        private val MV_POSITIVE_REGEX = Regex("""official\s*(music\s*)?video|music\s*video|m/v|\bmv\b""", RegexOption.IGNORE_CASE)
        private val MV_NEGATIVE_REGEX = Regex("""lyric|lyrics|karaoke|instrumental|cover|remix|reaction|review|live|concert|teaser|trailer|shorts|slowed|reverb|8d|1 hour|loop""", RegexOption.IGNORE_CASE)

        fun parsePlaylistLink(rawUrl: String): ParsedPlaylistLink? {
            val trimmed = rawUrl.trim()
            if (trimmed.isBlank()) return null
            SPOTIFY_PLAYLIST_REGEX.find(trimmed)?.let { match ->
                val id = match.groupValues[1].ifEmpty { match.groupValues[2] }
                if (id.isNotBlank()) return ParsedPlaylistLink.Spotify(id)
            }
            val normalized = if ("://" in trimmed) trimmed else "https://$trimmed"
            val uri = runCatching { URI(normalized) }.getOrNull() ?: return null
            val host = uri.host?.lowercase() ?: return null
            val isYouTubeHost = host == "youtube.com" ||
                host.endsWith(".youtube.com") ||
                host == "youtu.be"
            if (!isYouTubeHost) return null
            val listId = uri.rawQuery
                ?.split('&')
                ?.firstNotNullOfOrNull { pair ->
                    val eq = pair.indexOf('=')
                    if (eq <= 0) null
                    else if (pair.substring(0, eq) == "list") pair.substring(eq + 1)
                    else null
                }
                ?.takeIf { it.isNotBlank() }
                ?: return null
            return ParsedPlaylistLink.YouTube(listId)
        }

        @Volatile
        private var newPipeInitialized = false

        private const val CHART_ID_PREFIX = "q:"
        private const val CHART_ID_SEPARATOR = "\u001F"
        private const val CHART_MATCH_PREFS = "nota_chart_matches"
        private const val CHART_MATCH_WINDOW = 5

        /**
         * Online id for a chart entry that has no YouTube id yet: "q:" + URL-safe Base64 of
         * artist and title, so the id is stable (favorites, downloads and the stream cache key on
         * it) and safe inside a nota://online/ URI.
         */
        fun chartOnlineId(artist: String, title: String): String {
            val raw = "${artist.trim()}$CHART_ID_SEPARATOR${title.trim()}"
            return CHART_ID_PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(raw.toByteArray(Charsets.UTF_8))
        }

        fun isChartOnlineId(onlineId: String): Boolean = onlineId.startsWith(CHART_ID_PREFIX)

        fun chartArtistAndTitle(onlineId: String): Pair<String, String>? {
            if (!isChartOnlineId(onlineId)) return null
            val decoded = runCatching {
                String(Base64.getUrlDecoder().decode(onlineId.removePrefix(CHART_ID_PREFIX)), Charsets.UTF_8)
            }.getOrNull() ?: return null
            val artist = decoded.substringBefore(CHART_ID_SEPARATOR, missingDelimiterValue = "").trim()
            val title = decoded.substringAfter(CHART_ID_SEPARATOR, missingDelimiterValue = "").trim()
            return if (artist.isEmpty() || title.isEmpty()) null else artist to title
        }

        /**
         * Picks the search result for a chart song: among the first few, the first whose title
         * contains the song title (ignoring case and punctuation); otherwise the top result.
         */
        fun pickChartMatch(candidates: List<Track>, songTitle: String): Track? {
            val wanted = normalizeForMatch(songTitle.substringBefore(" (").substringBefore(" - "))
            if (wanted.isNotEmpty()) {
                candidates.take(CHART_MATCH_WINDOW)
                    .firstOrNull { normalizeForMatch(it.title).contains(wanted) }
                    ?.let { return it }
            }
            return candidates.firstOrNull()
        }

        private fun normalizeForMatch(text: String): String =
            text.lowercase().filter { it.isLetterOrDigit() }

        fun extractOnlineId(uri: String): String? =
            uri.removePrefix(ONLINE_URI_PREFIX).takeIf { uri.startsWith(ONLINE_URI_PREFIX) && it.isNotBlank() }

        fun extractVideoIdFromUrl(url: String?): String? {
            if (url.isNullOrBlank()) return null
            val parsed = runCatching { Uri.parse(url) }.getOrNull() ?: return null
            parsed.getQueryParameter("v")?.takeIf { it.isNotBlank() }?.let { return it }
            val segments = parsed.pathSegments
            if (parsed.host?.contains("youtu.be") == true && segments.isNotEmpty()) {
                return segments.first().takeIf { it.isNotBlank() }
            }
            if (segments.size >= 2 && (segments[0] == "shorts" || segments[0] == "embed" || segments[0] == "watch")) {
                return segments[1].takeIf { it.isNotBlank() }
            }
            return null
        }

        fun stableOnlineTrackId(videoId: String): Long {
            var hash = 1125899906842597L
            for (ch in videoId) {
                hash = 31L * hash + ch.code.toLong()
            }
            val positive = hash and 0x3FFFFFFFFFFFFFFFL
            return -(positive + 10_000L)
        }
    }
}

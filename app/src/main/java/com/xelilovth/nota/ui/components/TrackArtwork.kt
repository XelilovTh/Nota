package com.xelilovth.nota.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.LruCache
import android.util.Size
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import com.xelilovth.nota.ui.theme.AppDimens
import com.xelilovth.nota.ui.theme.LocalGlassColors
import com.xelilovth.nota.ui.theme.generatedCoverColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private object ArtworkCache {
    private const val MAX_ENTRIES = 60
    private val cache = LruCache<Long, ImageBitmap>(MAX_ENTRIES)
    private val misses = mutableSetOf<Long>()

    fun get(trackId: Long): ImageBitmap? = cache.get(trackId)
    fun isMiss(trackId: Long): Boolean = synchronized(misses) { trackId in misses }
    fun put(trackId: Long, bitmap: ImageBitmap) {
        cache.put(trackId, bitmap)
    }

    /** Only for a definite miss (no embedded art and no URL); a failed download is retried on the next visit. */
    fun markMiss(trackId: Long) {
        synchronized(misses) { misses.add(trackId) }
    }
}

/** Remote covers are retried after 1.2 s and 2.4 s (CDN throttling, network blips), as in Nota for Windows. */
private const val REMOTE_ART_ATTEMPTS = 3
private const val REMOTE_ART_RETRY_STEP_MS = 1_200L
private const val GENERATED_LETTER_FRACTION = 0.46f

@Composable
fun TrackArtwork(
    trackId: Long?,
    trackUri: String?,
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.small,
    iconPadding: Dp = AppDimens.ElementSpacing,
    artworkUrl: String? = null,
    title: String? = null,
    artist: String? = null,
) {
    val context = LocalContext.current
    val parsedUri = remember(trackUri) { trackUri?.let(Uri::parse) }
    var bitmap by remember(trackId, artworkUrl) {
        mutableStateOf(if (trackId != null) ArtworkCache.get(trackId) else null)
    }

    LaunchedEffect(trackId, trackUri, artworkUrl) {
        if (trackId == null) {
            bitmap = null
            return@LaunchedEffect
        }
        val cached = ArtworkCache.get(trackId)
        if (cached != null) {
            bitmap = cached
            return@LaunchedEffect
        }
        if (ArtworkCache.isMiss(trackId)) {
            bitmap = null
            return@LaunchedEffect
        }
        val embedded = withContext(Dispatchers.IO) {
            if (parsedUri != null && (parsedUri.scheme == "content" || parsedUri.scheme == "file")) {
                loadEmbeddedArtwork(context, parsedUri)
            } else {
                null
            }
        }
        var loaded = embedded?.asImageBitmap()
        if (loaded == null && !artworkUrl.isNullOrBlank()) {
            for (attempt in 0 until REMOTE_ART_ATTEMPTS) {
                if (attempt > 0) delay(REMOTE_ART_RETRY_STEP_MS * attempt)
                loaded = withContext(Dispatchers.IO) { loadRemoteArtwork(artworkUrl) }?.asImageBitmap()
                if (loaded != null) break
            }
        } else if (loaded == null) {
            ArtworkCache.markMiss(trackId)
        }
        loaded?.let { ArtworkCache.put(trackId, it) }
        bitmap = loaded
    }

    Surface(
        modifier = modifier,
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        val current = bitmap
        val coverTitle = title?.trim().orEmpty()
        when {
            current != null -> Image(
                bitmap = current,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
            coverTitle.isNotEmpty() -> GeneratedCover(title = coverTitle, artist = artist.orEmpty())
            else -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Outlined.MusicNote,
                    contentDescription = null,
                    modifier = Modifier.padding(iconPadding),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** A cover for tracks without artwork: a stable monochrome gradient and the title's first letter. */
@Composable
private fun GeneratedCover(title: String, artist: String) {
    val dark = !LocalGlassColors.current.subtleRowBorder
    val colors = remember(title, artist, dark) { generatedCoverColors("$artist|$title", dark) }
    val letter = remember(title) { title.first().uppercaseChar().toString() }
    val density = LocalDensity.current
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.linearGradient(listOf(colors.start, colors.end))),
        contentAlignment = Alignment.Center,
    ) {
        val fontSize = with(density) { (minOf(maxWidth, maxHeight) * GENERATED_LETTER_FRACTION).toSp() }
        Text(
            text = letter,
            color = colors.letter,
            fontSize = fontSize,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

private fun loadEmbeddedArtwork(context: Context, uri: Uri): Bitmap? {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        try {
            return context.contentResolver.loadThumbnail(uri, Size(512, 512), null)
        } catch (_: Exception) {
            // Fall through to MediaMetadataRetriever if MediaStore thumbnail is unavailable
        }
    }
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, uri)
        val art = retriever.embeddedPicture ?: return null
        BitmapFactory.decodeByteArray(art, 0, art.size)
    } catch (_: Exception) {
        null
    } finally {
        try {
            retriever.release()
        } catch (_: Exception) {
            // Ignore release errors
        }
    }
}

internal fun loadRemoteArtwork(url: String): Bitmap? = runCatching {
    val connection = (java.net.URL(url).openConnection() as java.net.HttpURLConnection).apply {
        connectTimeout = 8_000
        readTimeout = 10_000
        instanceFollowRedirects = true
    }
    try {
        if (connection.responseCode !in 200..299) return null
        connection.inputStream.use { BitmapFactory.decodeStream(it) }
    } finally {
        connection.disconnect()
    }
}.getOrNull()

fun formatDuration(durationMs: Long): String {
    val totalSeconds = durationMs.coerceAtLeast(0L) / 1_000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return "$minutes:${seconds.toString().padStart(2, '0')}"
}

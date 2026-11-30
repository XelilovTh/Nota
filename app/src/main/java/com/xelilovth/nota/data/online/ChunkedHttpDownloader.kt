package com.xelilovth.nota.data.online

import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

/**
 * Downloads an HTTP resource into [target] using parallel byte-range requests.
 *
 * Googlevideo (YouTube) audio URLs throttle a single open-ended GET to roughly real-time
 * playback speed, so a 4-minute track could take minutes to save. Small `Range` requests
 * are served at full speed, which is how NewPipe-style downloaders avoid the throttle.
 * Falls back to one sequential stream when the server ignores `Range`.
 */
internal object ChunkedHttpDownloader {
    private const val CHUNK_SIZE_BYTES = 1L * 1024 * 1024
    private const val PARALLEL_CONNECTIONS = 4
    private const val MAX_CHUNK_ATTEMPTS = 3
    private const val BUFFER_SIZE = 64 * 1024
    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 30_000

    suspend fun download(
        url: String,
        target: File,
        userAgent: String,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
    ) {
        val total = probeContentLength(url, userAgent)
        if (total == null || total <= 0L) {
            downloadSequential(url, target, userAgent, onProgress)
            return
        }

        val downloaded = AtomicLong(0L)
        val chunks = Channel<LongRange>(Channel.UNLIMITED)
        var start = 0L
        while (start < total) {
            val end = minOf(start + CHUNK_SIZE_BYTES, total) - 1
            chunks.trySend(start..end)
            start = end + 1
        }
        chunks.close()

        RandomAccessFile(target, "rw").use { file ->
            file.setLength(total)
            val channel = file.channel
            coroutineScope {
                repeat(PARALLEL_CONNECTIONS) {
                    launch {
                        for (range in chunks) {
                            downloadChunkWithRetry(url, userAgent, range) { bytes, length, position ->
                                var written = 0
                                while (written < length) {
                                    written += channel.write(
                                        java.nio.ByteBuffer.wrap(bytes, written, length - written),
                                        position + written,
                                    )
                                }
                                onProgress(downloaded.addAndGet(length.toLong()), total)
                            }
                        }
                    }
                }
            }
        }
        if (target.length() != total) {
            throw IOException("Incomplete download: ${target.length()} of $total bytes")
        }
    }

    /** Returns the full content length, or null if the server does not honour range requests. */
    private fun probeContentLength(url: String, userAgent: String): Long? {
        val connection = openConnection(url, userAgent).apply {
            setRequestProperty("Range", "bytes=0-0")
        }
        return try {
            if (connection.responseCode != HttpURLConnection.HTTP_PARTIAL) return null
            connection.getHeaderField("Content-Range")
                ?.substringAfterLast('/')
                ?.trim()
                ?.toLongOrNull()
        } finally {
            runCatching { connection.inputStream.close() }
            connection.disconnect()
        }
    }

    private suspend fun downloadChunkWithRetry(
        url: String,
        userAgent: String,
        range: LongRange,
        write: (bytes: ByteArray, length: Int, position: Long) -> Unit,
    ) {
        var nextPosition = range.first
        var lastError: IOException? = null
        repeat(MAX_CHUNK_ATTEMPTS) {
            currentCoroutineContext().ensureActive()
            val connection = openConnection(url, userAgent).apply {
                setRequestProperty("Range", "bytes=$nextPosition-${range.last}")
            }
            try {
                if (connection.responseCode != HttpURLConnection.HTTP_PARTIAL) {
                    throw IOException("Range request failed with HTTP ${connection.responseCode}")
                }
                connection.inputStream.use { input ->
                    val buffer = ByteArray(BUFFER_SIZE)
                    while (nextPosition <= range.last) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buffer)
                        if (read <= 0) break
                        val usable = minOf(read.toLong(), range.last - nextPosition + 1).toInt()
                        write(buffer, usable, nextPosition)
                        nextPosition += usable
                    }
                }
                if (nextPosition > range.last) return
                lastError = IOException("Connection closed early at byte $nextPosition")
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: IOException) {
                lastError = error
            } finally {
                connection.disconnect()
            }
        }
        throw lastError ?: IOException("Chunk download failed")
    }

    private suspend fun downloadSequential(
        url: String,
        target: File,
        userAgent: String,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
    ) {
        val connection = openConnection(url, userAgent)
        try {
            val status = connection.responseCode
            if (status !in 200..299) throw IOException("Audio download failed with HTTP $status")
            val total = connection.contentLengthLong
            connection.inputStream.use { input -> copy(input, target, total, onProgress) }
        } finally {
            connection.disconnect()
        }
    }

    private suspend fun copy(
        input: InputStream,
        target: File,
        total: Long,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
    ) {
        target.outputStream().use { output ->
            val buffer = ByteArray(BUFFER_SIZE)
            var downloaded = 0L
            while (true) {
                currentCoroutineContext().ensureActive()
                val read = input.read(buffer)
                if (read <= 0) break
                output.write(buffer, 0, read)
                downloaded += read
                onProgress(downloaded, total)
            }
        }
    }

    private fun openConnection(url: String, userAgent: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", userAgent)
        }
}

package com.xelilovth.nota.data.online

import com.sun.net.httpserver.HttpServer
import java.io.File
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicInteger
import kotlin.random.Random
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ChunkedHttpDownloaderTest {
    private lateinit var server: HttpServer
    private val payload = Random(42).nextBytes(3 * 1024 * 1024 + 12_345)
    private val rangeRequests = AtomicInteger(0)
    private val fullRequests = AtomicInteger(0)
    private var supportRanges = true
    private lateinit var target: File

    @Before
    fun setUp() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/audio") { exchange ->
            val range = exchange.requestHeaders.getFirst("Range")
            if (supportRanges && range != null && range.startsWith("bytes=")) {
                rangeRequests.incrementAndGet()
                val (startText, endText) = range.removePrefix("bytes=").split("-")
                val start = startText.toInt()
                val end = minOf(endText.toInt(), payload.size - 1)
                val length = end - start + 1
                exchange.responseHeaders.add("Content-Range", "bytes $start-$end/${payload.size}")
                exchange.sendResponseHeaders(206, length.toLong())
                exchange.responseBody.use { it.write(payload, start, length) }
            } else {
                fullRequests.incrementAndGet()
                exchange.sendResponseHeaders(200, payload.size.toLong())
                exchange.responseBody.use { it.write(payload) }
            }
        }
        server.executor = java.util.concurrent.Executors.newFixedThreadPool(6)
        server.start()
        target = File.createTempFile("nota-download", ".part")
    }

    @After
    fun tearDown() {
        server.stop(0)
        target.delete()
    }

    private val url get() = "http://127.0.0.1:${server.address.port}/audio"

    @Test
    fun downloadsWithParallelRangeRequestsAndReportsFullProgress() = runBlocking {
        var lastProgress = 0L
        ChunkedHttpDownloader.download(url, target, "test-agent") { downloaded, total ->
            assertEquals(payload.size.toLong(), total)
            synchronized(this@ChunkedHttpDownloaderTest) { lastProgress = maxOf(lastProgress, downloaded) }
        }

        assertArrayEquals(payload, target.readBytes())
        assertEquals(payload.size.toLong(), lastProgress)
        assertTrue("expected probe + one request per 1 MB chunk", rangeRequests.get() >= 5)
        assertEquals(0, fullRequests.get())
    }

    @Test
    fun fallsBackToSequentialDownloadWhenServerIgnoresRange() = runBlocking {
        supportRanges = false

        ChunkedHttpDownloader.download(url, target, "test-agent") { _, _ -> }

        assertArrayEquals(payload, target.readBytes())
        assertEquals(0, rangeRequests.get())
    }
}

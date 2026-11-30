package com.xelilovth.nota.data.online

import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread
import kotlin.random.Random
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Uses a tiny [ServerSocket]-based HTTP server because unit tests compile against android.jar,
 * which does not ship the JDK's com.sun.net.httpserver.
 */
class ChunkedHttpDownloaderTest {
    private val payload = Random(42).nextBytes(3 * 1024 * 1024 + 12_345)
    private val rangeRequests = AtomicInteger(0)
    private val fullRequests = AtomicInteger(0)
    @Volatile private var supportRanges = true
    private lateinit var server: ServerSocket
    private lateinit var target: File

    @Before
    fun setUp() {
        server = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
        thread(isDaemon = true, name = "test-http-accept") {
            while (!server.isClosed) {
                val socket = try {
                    server.accept()
                } catch (_: SocketException) {
                    break
                }
                thread(isDaemon = true) { handle(socket) }
            }
        }
        target = File.createTempFile("nota-download", ".part")
    }

    @After
    fun tearDown() {
        server.close()
        target.delete()
    }

    private fun handle(socket: Socket) {
        socket.use { client ->
            val reader = BufferedReader(InputStreamReader(client.getInputStream(), Charsets.ISO_8859_1))
            reader.readLine() ?: return
            var range: String? = null
            while (true) {
                val line = reader.readLine() ?: break
                if (line.isEmpty()) break
                if (line.startsWith("Range:", ignoreCase = true)) {
                    range = line.substringAfter(':').trim()
                }
            }
            val output = client.getOutputStream()
            try {
                if (supportRanges && range != null && range.startsWith("bytes=")) {
                    rangeRequests.incrementAndGet()
                    val (startText, endText) = range.removePrefix("bytes=").split("-")
                    val start = startText.toInt()
                    val end = minOf(endText.toInt(), payload.size - 1)
                    val length = end - start + 1
                    output.write(
                        (
                            "HTTP/1.1 206 Partial Content\r\n" +
                                "Content-Range: bytes $start-$end/${payload.size}\r\n" +
                                "Content-Length: $length\r\n" +
                                "Connection: close\r\n\r\n"
                            ).toByteArray(Charsets.ISO_8859_1),
                    )
                    output.write(payload, start, length)
                } else {
                    fullRequests.incrementAndGet()
                    output.write(
                        (
                            "HTTP/1.1 200 OK\r\n" +
                                "Content-Length: ${payload.size}\r\n" +
                                "Connection: close\r\n\r\n"
                            ).toByteArray(Charsets.ISO_8859_1),
                    )
                    output.write(payload)
                }
                output.flush()
            } catch (_: SocketException) {
                // Client closed early (e.g. the range probe of a non-range server).
            }
        }
    }

    private val url: String
        get() = "http://127.0.0.1:${server.localPort}/audio"

    @Test
    fun downloadsWithParallelRangeRequestsAndReportsFullProgress() {
        val maxProgress = java.util.concurrent.atomic.AtomicLong(0L)
        runBlocking {
            ChunkedHttpDownloader.download(url, target, "test-agent") { downloaded, total ->
                assertEquals(payload.size.toLong(), total)
                maxProgress.accumulateAndGet(downloaded) { a, b -> maxOf(a, b) }
            }
        }

        assertArrayEquals(payload, target.readBytes())
        assertEquals(payload.size.toLong(), maxProgress.get())
        assertTrue("expected probe + one request per 1 MB chunk", rangeRequests.get() >= 5)
        assertEquals(0, fullRequests.get())
    }

    @Test
    fun fallsBackToSequentialDownloadWhenServerIgnoresRange() {
        supportRanges = false

        runBlocking {
            ChunkedHttpDownloader.download(url, target, "test-agent") { _, _ -> }
        }

        assertArrayEquals(payload, target.readBytes())
        assertEquals(0, rangeRequests.get())
    }
}

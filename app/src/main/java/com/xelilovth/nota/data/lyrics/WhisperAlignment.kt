package com.xelilovth.nota.data.lyrics

import java.text.Normalizer
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong

/**
 * Hybrid transcription (port of Nota for Windows `src/main/align.ts`): Gemini writes the lyric text, Groq Whisper
 * supplies reliable word timings. Each transcript word gets the start time of its best monotone match among the
 * Whisper words (weighted LCS on fuzzy similarity); unmatched words are spread between their matched neighbours.
 */
internal object WhisperAlignment {
    data class TimedWord(val text: String, val startSec: Double, val endSec: Double)

    data class Result(val lrc: String, val matched: Int, val total: Int) {
        /** The text is trusted only when at least half of it was found in the audio. */
        val isReliable: Boolean get() = lrc.isNotBlank() && total > 0 && matched * 2 >= total
    }

    private const val MIN_SIMILARITY = 0.62
    private const val GAP_STEP_SEC = 0.35
    private val NON_WORD = Regex("[^\\p{L}\\p{N}]+")
    private val MARKS = Regex("\\p{M}+")
    private val BRACKET_TAG = Regex("\\[[^\\]]*]")
    private val ANGLE_TAG = Regex("<[^>]*>")
    private val SPACES = Regex("\\s+")

    fun align(lines: List<List<String>>, words: List<TimedWord>): Result {
        val transcript = lines.flatten()
        val n = transcript.size
        val m = words.size
        if (n == 0 || m == 0) return Result(lrc = "", matched = 0, total = n)
        val gn = transcript.map(::normalize)
        val wn = words.map { normalize(it.text) }

        fun score(i: Int, j: Int): Double = similarity(gn[i], wn[j]).let { if (it >= MIN_SIMILARITY) it else 0.0 }

        val width = m + 1
        val dp = DoubleArray((n + 1) * width)
        for (i in 1..n) {
            for (j in 1..m) {
                val s = score(i - 1, j - 1)
                val diagonal = if (s > 0.0) dp[(i - 1) * width + j - 1] + s else 0.0
                dp[i * width + j] = maxOf(dp[(i - 1) * width + j], dp[i * width + j - 1], diagonal)
            }
        }

        val times = arrayOfNulls<Double>(n)
        var i = n
        var j = m
        var matched = 0
        while (i > 0 && j > 0) {
            val s = score(i - 1, j - 1)
            if (s > 0.0 && abs(dp[i * width + j] - (dp[(i - 1) * width + j - 1] + s)) < 1e-4) {
                times[i - 1] = words[j - 1].startSec
                matched++
                i--
                j--
            } else if (dp[(i - 1) * width + j] >= dp[i * width + j - 1]) {
                i--
            } else {
                j--
            }
        }

        val lastEnd = words[m - 1].endSec
        var k = 0
        while (k < n) {
            if (times[k] != null) {
                k++
                continue
            }
            var e = k
            while (e < n && times[e] == null) e++
            val t0 = if (k > 0) times[k - 1] else null
            val t1 = if (e < n) times[e] else null
            val count = e - k
            for (q in 0 until count) {
                times[k + q] = when {
                    t0 != null && t1 != null -> t0 + (t1 - t0) * (q + 1) / (count + 1)
                    t0 != null -> min(lastEnd, t0 + GAP_STEP_SEC * (q + 1))
                    t1 != null -> max(0.0, t1 - GAP_STEP_SEC * (count - q))
                    else -> 0.0
                }
            }
            k = e
        }

        var previous = 0.0
        val monotone = times.map { t -> max(previous, t ?: 0.0).also { previous = it } }
        var index = 0
        val out = buildList {
            for (line in lines) {
                if (line.isEmpty()) continue
                val lineStart = monotone[index]
                val parts = line.map { word -> "<${timestamp(monotone[index++])}>$word" }
                add("[${timestamp(lineStart)}]${parts.joinToString(" ")}")
            }
        }
        return Result(lrc = out.joinToString("\n"), matched = matched, total = n)
    }

    /** Text lines of an Enhanced or plain LRC as word lists (timings dropped). */
    fun lrcWordLines(lrc: String): List<List<String>> = lrc.lines()
        .map { line ->
            line.replace(BRACKET_TAG, "").replace(ANGLE_TAG, " ").trim()
                .split(SPACES).filter { it.isNotBlank() }
        }
        .filter { it.isNotEmpty() }

    internal fun normalize(text: String): String =
        Normalizer.normalize(text.lowercase(), Normalizer.Form.NFKD)
            .replace(MARKS, "")
            .replace(NON_WORD, "")

    internal fun similarity(a: String, b: String): Double {
        if (a == b) return 1.0
        if (a.isEmpty() || b.isEmpty()) return 0.0
        val m = a.length
        val n = b.length
        if (abs(m - n) > max(m, n) * 0.5) return 0.0
        var prev = IntArray(n + 1) { it }
        for (i in 1..m) {
            val cur = IntArray(n + 1)
            cur[0] = i
            for (j in 1..n) {
                cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
            }
            prev = cur
        }
        return 1.0 - prev[n].toDouble() / max(m, n)
    }

    internal fun timestamp(seconds: Double): String {
        val cs = max(0L, (seconds * 100).roundToLong())
        val mm = (cs / 6000).toString().padStart(2, '0')
        val ss = ((cs % 6000) / 100).toString().padStart(2, '0')
        val cc = (cs % 100).toString().padStart(2, '0')
        return "$mm:$ss.$cc"
    }
}

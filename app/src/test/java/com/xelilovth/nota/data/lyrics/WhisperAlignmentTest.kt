package com.xelilovth.nota.data.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WhisperAlignmentTest {
    private fun w(text: String, start: Double, end: Double = start + 0.3) = WhisperAlignment.TimedWord(text, start, end)

    @Test
    fun alignsTranscriptWordsToWhisperTimings() {
        val lines = WhisperAlignment.lrcWordLines(
            """[00:01.00]<00:01.00>Walking <00:01.40>down the street
                |[00:09.00]City lights""".trimMargin(),
        )
        val whisper = listOf(
            w("walking", 12.4), w("down", 12.85), w("the", 13.1), w("street,", 13.35),
            w("city", 15.2), w("lights", 15.65),
        )

        val result = WhisperAlignment.align(lines, whisper)

        assertEquals(6, result.total)
        assertEquals(6, result.matched)
        assertTrue(result.isReliable)
        assertEquals(
            "[00:12.40]<00:12.40>Walking <00:12.85>down <00:13.10>the <00:13.35>street\n" +
                "[00:15.20]<00:15.20>City <00:15.65>lights",
            result.lrc,
        )
    }

    @Test
    fun interpolatesUnmatchedWordsAndToleratesSpellingDifferences() {
        val lines = listOf(listOf("Gonna", "xyzzy", "dance"))
        val whisper = listOf(w("gona", 10.0), w("dance", 11.0))

        val result = WhisperAlignment.align(lines, whisper)

        assertEquals(2, result.matched)
        assertEquals("[00:10.00]<00:10.00>Gonna <00:10.50>xyzzy <00:11.00>dance", result.lrc)
    }

    @Test
    fun rejectsTextThatDoesNotMatchTheAudio() {
        val lines = listOf(listOf("completely", "different", "words", "here"))
        val whisper = listOf(w("nothing", 1.0), w("alike", 2.0))

        val result = WhisperAlignment.align(lines, whisper)

        assertEquals(0, result.matched)
        assertFalse(result.isReliable)
    }

    @Test
    fun normalizesAccentsAndPunctuation() {
        assertEquals("cafe", WhisperAlignment.normalize("Café!"))
        assertEquals(1.0, WhisperAlignment.similarity("cafe", "cafe"), 0.0)
        assertEquals("01:02.50", WhisperAlignment.timestamp(62.5))
    }
}

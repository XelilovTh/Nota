package com.xelilovth.nota.data.media

import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class NotaMediaButtonReceiverTest {
    private fun down(code: Int, repeat: Int = 0) = KeyEvent(0L, 0L, KeyEvent.ACTION_DOWN, code, repeat)
    private fun up(code: Int) = KeyEvent(KeyEvent.ACTION_UP, code)

    @Test
    fun toggleKeysStartPlayback() {
        assertEquals(
            PlaybackService.ACTION_PLAY_PAUSE,
            NotaMediaButtonReceiver.serviceActionFor(down(KeyEvent.KEYCODE_HEADSETHOOK), isPlaying = false),
        )
        assertEquals(
            PlaybackService.ACTION_PLAY_PAUSE,
            NotaMediaButtonReceiver.serviceActionFor(down(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE), isPlaying = false),
        )
    }

    @Test
    fun playAndPauseOnlyActWhenTheyChangeState() {
        assertEquals(
            PlaybackService.ACTION_PLAY_PAUSE,
            NotaMediaButtonReceiver.serviceActionFor(down(KeyEvent.KEYCODE_MEDIA_PLAY), isPlaying = false),
        )
        assertNull(NotaMediaButtonReceiver.serviceActionFor(down(KeyEvent.KEYCODE_MEDIA_PLAY), isPlaying = true))
        assertNull(NotaMediaButtonReceiver.serviceActionFor(down(KeyEvent.KEYCODE_MEDIA_PAUSE), isPlaying = false))
        assertEquals(
            PlaybackService.ACTION_PLAY_PAUSE,
            NotaMediaButtonReceiver.serviceActionFor(down(KeyEvent.KEYCODE_MEDIA_PAUSE), isPlaying = true),
        )
    }

    @Test
    fun skipKeysMapToNextAndPrevious() {
        assertEquals(
            PlaybackService.ACTION_NEXT,
            NotaMediaButtonReceiver.serviceActionFor(down(KeyEvent.KEYCODE_MEDIA_NEXT), isPlaying = false),
        )
        assertEquals(
            PlaybackService.ACTION_PREVIOUS,
            NotaMediaButtonReceiver.serviceActionFor(down(KeyEvent.KEYCODE_MEDIA_PREVIOUS), isPlaying = false),
        )
    }

    @Test
    fun keyUpRepeatsAndOtherKeysAreIgnored() {
        assertNull(NotaMediaButtonReceiver.serviceActionFor(up(KeyEvent.KEYCODE_HEADSETHOOK), isPlaying = false))
        assertNull(NotaMediaButtonReceiver.serviceActionFor(down(KeyEvent.KEYCODE_HEADSETHOOK, repeat = 1), isPlaying = false))
        assertNull(NotaMediaButtonReceiver.serviceActionFor(down(KeyEvent.KEYCODE_VOLUME_UP), isPlaying = false))
    }
}

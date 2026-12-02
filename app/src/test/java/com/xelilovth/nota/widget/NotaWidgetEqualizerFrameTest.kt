package com.xelilovth.nota.widget

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class NotaWidgetEqualizerFrameTest {
    private fun frame(vararg levels: Float, playing: Boolean = true) =
        NotaWidgetProvider.equalizerFrame(levels, playing)

    @Test
    fun tinyChangesProduceTheSameFrame() {
        assertTrue(frame(0.51f, 0.31f, 0.71f, 0.21f).contentEquals(frame(0.512f, 0.312f, 0.712f, 0.212f)))
    }

    @Test
    fun visibleChangesProduceANewFrame() {
        assertFalse(frame(0.50f, 0.30f, 0.70f, 0.20f).contentEquals(frame(0.60f, 0.30f, 0.70f, 0.20f)))
    }

    @Test
    fun playStateIsPartOfTheFrame() {
        val levels = floatArrayOf(0.5f, 0.5f, 0.5f, 0.5f)
        assertFalse(
            NotaWidgetProvider.equalizerFrame(levels, isPlaying = true)
                .contentEquals(NotaWidgetProvider.equalizerFrame(levels, isPlaying = false)),
        )
    }

    @Test
    fun silenceIsClampedToTheMinimumBar() {
        assertTrue(frame(0f, 0f, 0f, 0f).contentEquals(frame(0.05f, 0.1f, 0.11f, 0f)))
    }
}

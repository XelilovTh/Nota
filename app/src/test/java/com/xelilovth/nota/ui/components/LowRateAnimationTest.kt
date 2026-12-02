package com.xelilovth.nota.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class LowRateAnimationTest {
    @Test
    fun cycleProgressWrapsEveryPeriod() {
        assertEquals(0f, cycleProgress(0L, 1_000L), 0f)
        assertEquals(0.25f, cycleProgress(250L, 1_000L), 1e-6f)
        assertEquals(0.25f, cycleProgress(5_250L, 1_000L), 1e-6f)
    }

    @Test
    fun pingPongRisesThenFalls() {
        assertEquals(0f, pingPong(0f), 1e-6f)
        assertEquals(0.5f, pingPong(0.25f), 1e-6f)
        assertEquals(1f, pingPong(0.5f), 1e-6f)
        assertEquals(0.5f, pingPong(0.75f), 1e-6f)
    }
}

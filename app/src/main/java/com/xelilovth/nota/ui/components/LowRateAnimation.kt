package com.xelilovth.nota.ui.components

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/**
 * A looping 0..1 progress value that ticks every [frameIntervalMs] instead of every display frame.
 *
 * Infinite transitions redraw at the display rate (60+ fps). For slow ambient motion that is
 * wasted work: while music played, the full-screen background and its glass blur were redrawn
 * 61 times a second, costing about a quarter of a CPU core on the emulator. Ticking at a low
 * rate looks the same because each step moves things by about a pixel.
 *
 * The value freezes while [running] is false; callers fade the motion out with their own weight.
 */
@Composable
fun rememberLowRateCycle(running: Boolean, periodMs: Long, frameIntervalMs: Long): State<Float> {
    val progress = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(running, periodMs, frameIntervalMs) {
        if (!running) return@LaunchedEffect
        while (isActive) {
            // withFrameMillis suspends while nothing is being drawn (app in the background, screen
            // off), so the loop costs nothing there, unlike a bare delay loop.
            withFrameMillis { progress.floatValue = cycleProgress(SystemClock.uptimeMillis(), periodMs) }
            delay(frameIntervalMs)
        }
    }
    return progress
}

internal fun cycleProgress(nowMs: Long, periodMs: Long): Float =
    (nowMs % periodMs).toFloat() / periodMs

/** 0 -> 1 -> 0 over one cycle, like a reversing tween. */
internal fun pingPong(progress: Float): Float =
    if (progress < 0.5f) progress * 2f else (1f - progress) * 2f

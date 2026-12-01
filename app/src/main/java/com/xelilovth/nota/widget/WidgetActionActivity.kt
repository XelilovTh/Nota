package com.xelilovth.nota.widget

import android.app.Activity
import android.content.Intent
import android.os.Build
import androidx.core.content.ContextCompat
import com.xelilovth.nota.data.media.PlaybackService

/**
 * Receives widget button taps. Once this translucent, contentless activity is resumed the app
 * counts as foreground, so starting the playback service as a foreground service is allowed even
 * when the process was dead or the app was in the background.
 */
class WidgetActionActivity : Activity() {
    override fun onResume() {
        super.onResume()
        val action = intent?.action
        if (action in WIDGET_ACTIONS) {
            val serviceIntent = Intent(this, PlaybackService::class.java).apply {
                this.action = action
                putExtra(PlaybackService.EXTRA_STARTED_AS_FOREGROUND, true)
            }
            ContextCompat.startForegroundService(this, serviceIntent)
        }
        finish()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
    }

    private companion object {
        val WIDGET_ACTIONS = setOf(
            PlaybackService.ACTION_PLAY_PAUSE,
            PlaybackService.ACTION_NEXT,
            PlaybackService.ACTION_PREVIOUS,
        )
    }
}

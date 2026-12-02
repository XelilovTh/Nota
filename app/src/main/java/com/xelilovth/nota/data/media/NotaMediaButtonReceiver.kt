package com.xelilovth.nota.data.media

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import android.view.KeyEvent
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat

/**
 * Lets headset / Bluetooth buttons start Nota when its process is gone.
 *
 * Because this receiver is declared in the manifest with a MEDIA_BUTTON filter, Media3 registers it
 * as the session's media button receiver, and Android remembers it after the process dies. While
 * the process is alive, buttons go straight to the media session and never reach this class.
 * A media button broadcast lets the app start a foreground service from the background, so the
 * press is forwarded to [PlaybackService], which restores the saved queue (same path as the widget).
 */
class NotaMediaButtonReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_MEDIA_BUTTON) return
        val event = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_KEY_EVENT, KeyEvent::class.java) ?: return
        val action = serviceActionFor(event, isPlaying = PlaybackPlayerHolder.isPlayingIfCreated()) ?: return
        val serviceIntent = Intent(context, PlaybackService::class.java).apply {
            this.action = action
            putExtra(PlaybackService.EXTRA_STARTED_AS_FOREGROUND, true)
        }
        try {
            ContextCompat.startForegroundService(context, serviceIntent)
        } catch (e: IllegalStateException) {
            // ForegroundServiceStartNotAllowedException (API 31+) is an IllegalStateException.
            Log.w(TAG, "Could not start playback from media button on API ${Build.VERSION.SDK_INT}", e)
        }
    }

    companion object {
        private const val TAG = "NotaMediaButton"

        /** Maps a key press to a [PlaybackService] action, or null when there is nothing to do. */
        fun serviceActionFor(event: KeyEvent, isPlaying: Boolean): String? {
            if (event.action != KeyEvent.ACTION_DOWN || event.repeatCount > 0) return null
            return when (event.keyCode) {
                KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
                KeyEvent.KEYCODE_HEADSETHOOK,
                -> PlaybackService.ACTION_PLAY_PAUSE
                KeyEvent.KEYCODE_MEDIA_PLAY -> if (isPlaying) null else PlaybackService.ACTION_PLAY_PAUSE
                KeyEvent.KEYCODE_MEDIA_PAUSE -> if (isPlaying) PlaybackService.ACTION_PLAY_PAUSE else null
                KeyEvent.KEYCODE_MEDIA_NEXT -> PlaybackService.ACTION_NEXT
                KeyEvent.KEYCODE_MEDIA_PREVIOUS -> PlaybackService.ACTION_PREVIOUS
                else -> null
            }
        }
    }
}

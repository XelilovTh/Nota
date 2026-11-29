package com.xelilovth.nota.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.xelilovth.nota.MainActivity
import com.xelilovth.nota.R
import com.xelilovth.nota.data.media.PlaybackService

class NotaWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val prefs = context.getSharedPreferences(WIDGET_PREFS_NAME, Context.MODE_PRIVATE)
        updateWidgets(
            context = context,
            appWidgetManager = appWidgetManager,
            appWidgetIds = appWidgetIds,
            title = prefs.getString(KEY_TITLE, null),
            artist = prefs.getString(KEY_ARTIST, null),
            isPlaying = false,
            lyricLine = prefs.getString(KEY_LYRIC, null),
            progressPermille = prefs.getInt(KEY_PROGRESS, 0),
        )
    }

    companion object {
        private const val WIDGET_PREFS_NAME = "nota_widget_state"
        private const val KEY_TITLE = "title"
        private const val KEY_ARTIST = "artist"
        private const val KEY_LYRIC = "lyric"
        private const val KEY_PROGRESS = "progress"
        private const val REQUEST_CODE_OPEN_APP = 100
        private const val REQUEST_CODE_PREV = 101
        private const val REQUEST_CODE_PLAY_PAUSE = 102
        private const val REQUEST_CODE_NEXT = 103

        @Volatile
        private var lastLyricLine: String? = null

        fun currentLyricLine(): String? = lastLyricLine

        fun updateWidgets(
            context: Context,
            title: String?,
            artist: String?,
            isPlaying: Boolean,
            lyricLine: String? = lastLyricLine,
            progressPermille: Int = 0,
        ) {
            lastLyricLine = lyricLine
            context.getSharedPreferences(WIDGET_PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_TITLE, title)
                .putString(KEY_ARTIST, artist)
                .putString(KEY_LYRIC, lyricLine)
                .putInt(KEY_PROGRESS, progressPermille.coerceIn(0, 1000))
                .apply()

            val appWidgetManager = AppWidgetManager.getInstance(context) ?: return
            val componentName = ComponentName(context, NotaWidgetProvider::class.java)
            val appWidgetIds = appWidgetManager.getAppWidgetIds(componentName)
            if (appWidgetIds.isEmpty()) return

            updateWidgets(
                context = context,
                appWidgetManager = appWidgetManager,
                appWidgetIds = appWidgetIds,
                title = title,
                artist = artist,
                isPlaying = isPlaying,
                lyricLine = lyricLine,
                progressPermille = progressPermille,
            )
        }

        private fun updateWidgets(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray,
            title: String?,
            artist: String?,
            isPlaying: Boolean,
            lyricLine: String?,
            progressPermille: Int,
        ) {
            val cleanLyric = lyricLine?.trim()?.takeIf { it.isNotEmpty() }
            val views = RemoteViews(context.packageName, R.layout.widget_nota).apply {
                setTextViewText(
                    R.id.widget_title,
                    title?.takeIf { it.isNotBlank() } ?: "Nota",
                )
                setTextViewText(
                    R.id.widget_artist,
                    artist?.takeIf { it.isNotBlank() } ?: "Tap to play",
                )
                setViewVisibility(
                    R.id.widget_lyric,
                    if (cleanLyric != null) View.VISIBLE else View.GONE,
                )
                if (cleanLyric != null) {
                    setTextViewText(R.id.widget_lyric, cleanLyric)
                }

                setViewVisibility(
                    R.id.widget_eq_flipper,
                    if (isPlaying) View.VISIBLE else View.GONE,
                )
                setViewVisibility(
                    R.id.widget_eq_idle,
                    if (isPlaying) View.GONE else View.VISIBLE,
                )

                setImageViewResource(
                    R.id.widget_play_pause,
                    if (isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play,
                )
                setProgressBar(
                    R.id.widget_progress,
                    1000,
                    progressPermille.coerceIn(0, 1000),
                    false,
                )

                val openAppIntent = PendingIntent.getActivity(
                    context,
                    REQUEST_CODE_OPEN_APP,
                    Intent(context, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    },
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
                setOnClickPendingIntent(R.id.widget_root, openAppIntent)

                setOnClickPendingIntent(
                    R.id.widget_prev,
                    serviceActionPendingIntent(context, PlaybackService.ACTION_PREVIOUS, REQUEST_CODE_PREV),
                )
                setOnClickPendingIntent(
                    R.id.widget_play_pause,
                    serviceActionPendingIntent(context, PlaybackService.ACTION_PLAY_PAUSE, REQUEST_CODE_PLAY_PAUSE),
                )
                setOnClickPendingIntent(
                    R.id.widget_next,
                    serviceActionPendingIntent(context, PlaybackService.ACTION_NEXT, REQUEST_CODE_NEXT),
                )
            }

            appWidgetManager.updateAppWidget(appWidgetIds, views)
        }

        private fun serviceActionPendingIntent(
            context: Context,
            action: String,
            requestCode: Int,
        ): PendingIntent {
            val intent = Intent(context, PlaybackService::class.java).apply {
                this.action = action
            }
            return PendingIntent.getService(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        }
    }
}

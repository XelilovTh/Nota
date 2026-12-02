package com.xelilovth.nota.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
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
        )
    }

    companion object {
        private const val WIDGET_PREFS_NAME = "nota_widget_state"
        private const val KEY_TITLE = "title"
        private const val KEY_ARTIST = "artist"
        private const val KEY_LYRIC = "lyric"
        private const val REQUEST_CODE_OPEN_APP = 100
        private const val REQUEST_CODE_PREV = 101
        private const val REQUEST_CODE_PLAY_PAUSE = 102
        private const val REQUEST_CODE_NEXT = 103
        private const val EQ_BITMAP_SIZE_PX = 96
        private const val EQ_LEVEL_STEPS = 40
        private val IDLE_LEVELS = floatArrayOf(0.28f, 0.50f, 0.36f, 0.22f)

        @Volatile
        private var lastLyricLine: String? = null

        /** Equalizer frame last sent to the launcher; identical frames are not re-sent. */
        @Volatile
        private var lastEqFrame: IntArray? = null

        fun currentLyricLine(): String? = lastLyricLine

        fun hasActiveWidgets(context: Context): Boolean {
            val manager = AppWidgetManager.getInstance(context) ?: return false
            val ids = manager.getAppWidgetIds(ComponentName(context, NotaWidgetProvider::class.java))
            return ids.isNotEmpty()
        }

        fun updateEqualizerBars(context: Context, levels: FloatArray, isPlaying: Boolean) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(context, NotaWidgetProvider::class.java))
            if (ids.isEmpty()) return
            // Every update ships a bitmap to the launcher, which then re-renders the widget; that
            // IPC + redraw is most of the widget's CPU cost, so skip frames that would look the same.
            val frame = equalizerFrame(levels, isPlaying)
            if (frame.contentEquals(lastEqFrame)) return
            lastEqFrame = frame
            val partial = RemoteViews(context.packageName, R.layout.widget_nota).apply {
                setImageViewBitmap(
                    R.id.widget_eq,
                    renderEqualizerBitmap(if (isPlaying) levels else IDLE_LEVELS, isPlaying),
                )
            }
            manager.partiallyUpdateAppWidget(ids, partial)
        }

        fun updateWidgets(
            context: Context,
            title: String?,
            artist: String?,
            isPlaying: Boolean,
            lyricLine: String? = lastLyricLine,
        ) {
            lastLyricLine = lyricLine
            lastEqFrame = null
            context.getSharedPreferences(WIDGET_PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_TITLE, title)
                .putString(KEY_ARTIST, artist)
                .putString(KEY_LYRIC, lyricLine)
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

                if (!isPlaying) {
                    setImageViewBitmap(R.id.widget_eq, renderEqualizerBitmap(IDLE_LEVELS, isPlaying = false))
                }

                setImageViewResource(
                    R.id.widget_play_pause,
                    if (isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play,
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

        /** Bar heights quantized to the steps that are visible on a 96 px bitmap, plus the play flag. */
        internal fun equalizerFrame(levels: FloatArray, isPlaying: Boolean): IntArray {
            val source = if (isPlaying) levels else IDLE_LEVELS
            return IntArray(5) { i ->
                if (i == 4) {
                    if (isPlaying) 1 else 0
                } else {
                    (source.getOrElse(i) { 0.2f }.coerceIn(0.12f, 1f) * EQ_LEVEL_STEPS).toInt()
                }
            }
        }

        private fun renderEqualizerBitmap(levels: FloatArray, isPlaying: Boolean): Bitmap {
            val size = EQ_BITMAP_SIZE_PX
            val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isPlaying) Color.WHITE else Color.argb(179, 255, 255, 255)
                style = Paint.Style.FILL
            }
            val barWidth = size * 0.11f
            val gap = size * 0.085f
            val totalWidth = 4 * barWidth + 3 * gap
            val startX = (size - totalWidth) / 2f
            val maxBarHeight = size * 0.72f
            val minBarHeight = size * 0.16f
            val centerY = size / 2f
            val radius = barWidth / 2f
            val rect = RectF()

            for (i in 0 until 4) {
                val level = levels.getOrElse(i) { 0.2f }.coerceIn(0.12f, 1f)
                val barHeight = minBarHeight + (maxBarHeight - minBarHeight) * level
                val left = startX + i * (barWidth + gap)
                val top = centerY - barHeight / 2f
                rect.set(left, top, left + barWidth, top + barHeight)
                canvas.drawRoundRect(rect, radius, radius, paint)
            }
            return bitmap
        }

        private fun serviceActionPendingIntent(
            context: Context,
            action: String,
            requestCode: Int,
        ): PendingIntent {
            // The launcher on the test device (LineageOS) does not grant the widget-tap exemption
            // for starting a foreground service from the background: getForegroundService() was
            // rejected ("Background start not allowed ... startFg?=true") whenever the app was not
            // in the foreground. Activity starts from widget taps are allowed, so the buttons go
            // through an invisible trampoline activity that starts the service and finishes.
            val intent = Intent(context, WidgetActionActivity::class.java).apply {
                this.action = action
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION
            }
            return PendingIntent.getActivity(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        }
    }
}

package com.xelilovth.nota.data.media

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.TeeAudioProcessor
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.session.MediaSession
import com.xelilovth.nota.MainActivity

@OptIn(UnstableApi::class)
object PlaybackPlayerHolder {
    @Volatile private var instance: ExoPlayer? = null
    @Volatile private var session: MediaSession? = null

    fun get(context: Context): ExoPlayer = instance ?: synchronized(this) {
        instance ?: run {
            val appContext = context.applicationContext
            val extractorsFactory = DefaultExtractorsFactory()
                .setConstantBitrateSeekingEnabled(true)
            val dataSourceFactory = StreamCacheHolder.createDataSourceFactory(appContext)
            val renderersFactory = object : DefaultRenderersFactory(appContext) {
                override fun buildAudioSink(
                    context: Context,
                    enableFloatOutput: Boolean,
                    enableAudioTrackPlaybackParams: Boolean,
                ): AudioSink {
                    return DefaultAudioSink.Builder(context)
                        .setAudioProcessors(arrayOf(TeeAudioProcessor(AudioEqualizerAnalyzer)))
                        .build()
                }
            }
            ExoPlayer.Builder(appContext, renderersFactory)
                .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory, extractorsFactory))
                .setWakeMode(C.WAKE_MODE_LOCAL)
                .build()
                .apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(C.USAGE_MEDIA)
                            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                            .build(),
                        true,
                    )
                    setHandleAudioBecomingNoisy(true)
                    setSeekParameters(SeekParameters.EXACT)
                }.also { instance = it }
        }
    }

    /**
     * The media session lives as long as the process, not the service. PlaybackService is a plain
     * started service that the system stops about a minute after playback pauses; while the
     * session was owned by the service it was released with it, and Bluetooth/headset buttons had
     * no Nota session to reach. Must be called on the main thread.
     */
    fun session(context: Context): MediaSession = session ?: synchronized(this) {
        session ?: run {
            val appContext = context.applicationContext
            val sessionActivity = PendingIntent.getActivity(
                appContext,
                0,
                Intent(appContext, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            MediaSession.Builder(appContext, get(appContext))
                .setSessionActivity(sessionActivity)
                .build()
                .also { session = it }
        }
    }

    /** Whether the player exists and is playing, without creating it. Main thread only. */
    fun isPlayingIfCreated(): Boolean = instance?.isPlaying == true

    fun release() {
        synchronized(this) {
            session?.release()
            session = null
            instance?.release()
            instance = null
        }
    }
}

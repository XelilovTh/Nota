package com.xelilovth.nota.domain.model


data class PlaybackState(
    val track: Track? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffle: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val errorMessage: String? = null,
    val queue: List<Track> = emptyList(),
    /** Playback was requested but the player is still loading/buffering (e.g. an online stream). */
    val isBuffering: Boolean = false,
)

enum class RepeatMode { OFF, ALL, ONE }

package com.xelilovth.nota.domain.model

import androidx.compose.runtime.Immutable

@Immutable
data class Track(
    val id: Long,
    val uri: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val folder: String,
    val isOnline: Boolean = false,
    val onlineId: String? = null,
    val artworkUrl: String? = null,
    /** MediaStore DATE_ADDED in ms (local files only, 0 when unknown); drives Home > Recently added. */
    val dateAddedMs: Long = 0L,
)

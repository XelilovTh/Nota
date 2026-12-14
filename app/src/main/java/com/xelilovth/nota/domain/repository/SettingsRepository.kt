package com.xelilovth.nota.domain.repository

import com.xelilovth.nota.domain.model.AppSettings
import com.xelilovth.nota.domain.model.LyricsSize
import com.xelilovth.nota.domain.model.LyricsTheme
import com.xelilovth.nota.domain.model.OfflineStorageLocation
import com.xelilovth.nota.domain.model.ThemeMode
import com.xelilovth.nota.domain.model.TrackMetadataOverride
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

interface SettingsRepository {
    val settings: StateFlow<AppSettings>
    val recentTrackIds: StateFlow<List<Long>>
    val geminiApiKey: StateFlow<String> get() = MutableStateFlow("")
    val groqApiKey: StateFlow<String> get() = MutableStateFlow("")
    val favoriteTrackIds: StateFlow<Set<Long>> get() = MutableStateFlow(emptySet())
    val playCounts: StateFlow<Map<Long, Int>> get() = MutableStateFlow(emptyMap())
    val listenDurationsMs: StateFlow<Map<Long, Long>> get() = MutableStateFlow(emptyMap())
    val lyricsTranslationLanguage: StateFlow<String> get() = MutableStateFlow("Azerbaijani")
    val excludedFolders: StateFlow<Set<String>> get() = MutableStateFlow(emptySet())
    val metadataOverrides: StateFlow<Map<Long, TrackMetadataOverride>> get() = MutableStateFlow(emptyMap())

    fun setThemeMode(mode: ThemeMode)
    fun setHideShortTracks(hide: Boolean)
    fun setCrossfadeSeconds(seconds: Int) = Unit
    fun setOfflineStorageLocation(location: OfflineStorageLocation) = Unit
    fun setStreamCacheSizeMb(sizeMb: Int) = Unit
    fun setUsageStatsEnabled(enabled: Boolean) = Unit
    fun setWidgetAnimationEnabled(enabled: Boolean) = Unit
    fun setEqEnabled(enabled: Boolean) = Unit
    fun setEqBands(preset: String, bandsDb: List<Float>) = Unit
    fun setNormalizeVolume(enabled: Boolean) = Unit
    fun setVinylMode(enabled: Boolean) = Unit
    fun setLyricsTheme(theme: LyricsTheme) = Unit
    fun setLyricsSize(size: LyricsSize) = Unit
    fun setColorfulBackground(enabled: Boolean) = Unit
    fun addRecentTrack(trackId: Long)
    fun setGeminiApiKey(key: String) = Unit
    fun setGroqApiKey(key: String) = Unit
    fun toggleFavorite(trackId: Long) = Unit
    fun incrementPlayCount(trackId: Long) = Unit
    fun addListenDuration(trackId: Long, deltaMs: Long) = Unit
    fun setLyricsTranslationLanguage(language: String) = Unit
    fun setFolderExcluded(folder: String, excluded: Boolean) = Unit
    fun setTrackMetadataOverride(trackId: Long, override: TrackMetadataOverride?) = Unit
}

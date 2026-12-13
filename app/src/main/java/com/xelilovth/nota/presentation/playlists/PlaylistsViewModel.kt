package com.xelilovth.nota.presentation.playlists

import android.net.Uri
import androidx.lifecycle.ViewModel
import com.xelilovth.nota.domain.model.CustomPlaylist
import com.xelilovth.nota.domain.model.AutoPlaylist
import com.xelilovth.nota.domain.model.PlaylistCollectionType
import com.xelilovth.nota.domain.model.PlaybackState
import com.xelilovth.nota.domain.model.Track
import com.xelilovth.nota.domain.repository.CustomPlaylistRepository
import com.xelilovth.nota.domain.repository.OnlineMusicRepository
import com.xelilovth.nota.domain.repository.PlaybackRepository
import com.xelilovth.nota.domain.repository.SettingsRepository
import com.xelilovth.nota.domain.usecase.ObserveTracksUseCase
import com.xelilovth.nota.domain.usecase.PlayTrackUseCase
import com.xelilovth.nota.domain.usecase.ToggleShuffleUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ImportPlaylistUiState(
    val isImporting: Boolean = false,
    val errorMessage: String? = null,
)

@HiltViewModel
class PlaylistsViewModel @Inject constructor(
    private val customPlaylistRepository: CustomPlaylistRepository,
    observeTracks: ObserveTracksUseCase,
    private val playbackRepository: PlaybackRepository,
    private val playTrack: PlayTrackUseCase,
    private val toggleShuffle: ToggleShuffleUseCase,
    private val settingsRepository: SettingsRepository,
    private val onlineMusicRepository: OnlineMusicRepository,
) : ViewModel() {
    val customPlaylists: StateFlow<List<CustomPlaylist>> = customPlaylistRepository.playlists
    val hiddenAutoGroupIds: StateFlow<Set<String>> = customPlaylistRepository.hiddenAutoGroupIds
    private val libraryTracks: StateFlow<List<Track>> = observeTracks()
    val tracks: StateFlow<List<Track>> = combine(
        libraryTracks,
        onlineMusicRepository.offlineTracks,
        onlineMusicRepository.cachedOnlineTracks,
    ) { localTracks, offlineTracks, cachedOnline ->
        val merged = LinkedHashMap<Long, Track>()
        cachedOnline.forEach { merged[it.id] = it }
        offlineTracks.forEach { merged[it.id] = it }
        localTracks.forEach { merged[it.id] = it }
        merged.values.toList()
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val playbackState: StateFlow<PlaybackState> = playbackRepository.playbackState

    private val _importLinkState = MutableStateFlow(ImportPlaylistUiState())
    val importLinkState: StateFlow<ImportPlaylistUiState> = _importLinkState.asStateFlow()
    val favoriteTracks: StateFlow<List<Track>> = combine(tracks, settingsRepository.favoriteTrackIds) { libraryTracks, favIds ->
        libraryTracks.filter { it.id in favIds }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val mostPlayedTracks: StateFlow<List<Track>> = combine(tracks, settingsRepository.listenDurationsMs) { libraryTracks, durations ->
        libraryTracks
            .filter { (durations[it.id] ?: 0L) > 0L }
            .sortedByDescending { durations[it.id] ?: 0L }
            .take(10)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun createPlaylist(name: String): CustomPlaylist = customPlaylistRepository.createPlaylist(name)

    fun createCollection(name: String, type: PlaylistCollectionType): CustomPlaylist =
        customPlaylistRepository.createCollection(name, type)

    fun editAutoGroup(group: AutoPlaylist): CustomPlaylist {
        val collection = customPlaylistRepository.createCollection(
            name = group.title,
            type = if (group.type == com.xelilovth.nota.domain.model.PlaylistGroupType.ALBUM) PlaylistCollectionType.ALBUM else PlaylistCollectionType.FOLDER,
            trackIds = group.tracks.map(Track::id),
        )
        customPlaylistRepository.hideAutoGroup(group.id)
        return collection
    }

    fun deleteAutoGroup(groupId: String) = customPlaylistRepository.hideAutoGroup(groupId)

    fun renamePlaylist(playlistId: String, newName: String) =
        customPlaylistRepository.renamePlaylist(playlistId, newName)

    fun deletePlaylist(playlistId: String) = customPlaylistRepository.deletePlaylist(playlistId)

    fun importPlaylistFromUrl(url: String, onImported: (CustomPlaylist) -> Unit) {
        if (_importLinkState.value.isImporting) return
        viewModelScope.launch {
            _importLinkState.value = ImportPlaylistUiState(isImporting = true, errorMessage = null)
            try {
                val result = onlineMusicRepository.importPlaylistFromUrl(url)
                result.fold(
                    onSuccess = { imported ->
                        val created = customPlaylistRepository.createCollection(
                            name = imported.name,
                            type = PlaylistCollectionType.PLAYLIST,
                            trackIds = imported.tracks.map(Track::id),
                        )
                        _importLinkState.value = ImportPlaylistUiState()
                        onImported(created)
                    },
                    onFailure = { error ->
                        _importLinkState.value = ImportPlaylistUiState(
                            isImporting = false,
                            errorMessage = error.message ?: "Failed to import playlist.",
                        )
                    },
                )
            } catch (cancelled: CancellationException) {
                _importLinkState.value = ImportPlaylistUiState()
                throw cancelled
            }
        }
    }

    fun clearImportError() {
        _importLinkState.value = _importLinkState.value.copy(errorMessage = null)
    }

    fun importM3uPlaylist(name: String, content: String): CustomPlaylist? {
        val known = tracks.value
        if (known.isEmpty()) return null
        val byUri = known.associateBy { it.uri }
        val byFileName = known.associateBy { track ->
            val seg = Uri.parse(track.uri).lastPathSegment.orEmpty()
            seg.substringAfterLast('/').substringAfterLast('\\').lowercase()
        }

        val matchedIds = ArrayList<Long>()
        var pendingExtInf: String? = null
        content.lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty()) return@forEach
            if (line.startsWith("#")) {
                if (line.startsWith("#EXTINF:", ignoreCase = true)) {
                    pendingExtInf = line.substringAfter(',', "").trim()
                }
                return@forEach
            }
            val fileName = line.substringAfterLast('/').substringAfterLast('\\').lowercase()
            val direct = byUri[line] ?: byFileName[fileName]
            val resolved = direct ?: pendingExtInf?.let { ext ->
                val titlePart = ext.substringAfter(" - ", ext).trim()
                known.firstOrNull { it.title.equals(titlePart, ignoreCase = true) }
            }
            pendingExtInf = null
            if (resolved != null && resolved.id !in matchedIds) {
                matchedIds.add(resolved.id)
            }
        }
        if (matchedIds.isEmpty()) return null
        return customPlaylistRepository.createCollection(
            name = name.ifBlank { "Imported playlist" },
            type = PlaylistCollectionType.PLAYLIST,
            trackIds = matchedIds,
        )
    }

    fun buildM3u8Content(playlistTracks: List<Track>): String = buildString {
        appendLine("#EXTM3U")
        playlistTracks.forEach { track ->
            val sec = (track.durationMs / 1_000L).coerceAtLeast(0L)
            appendLine("#EXTINF:$sec,${track.artist} - ${track.title}")
            appendLine(track.uri)
        }
    }

    fun addTrackToPlaylist(playlistId: String, trackId: Long) =
        customPlaylistRepository.addTrack(playlistId, trackId)

    fun removeTrackFromPlaylist(playlistId: String, trackId: Long) =
        customPlaylistRepository.removeTrack(playlistId, trackId)

    fun moveTrackInPlaylist(playlistId: String, fromIndex: Int, toIndex: Int) =
        customPlaylistRepository.moveTrack(playlistId, fromIndex, toIndex)

    fun playTracks(playlistTracks: List<Track>, startTrack: Track? = null) {
        if (playlistTracks.isEmpty()) return
        val selected = startTrack ?: playlistTracks.first()
        val queue = if (playlistTracks.any { it.id == selected.id }) playlistTracks else listOf(selected)
        playTrack(selected, queue)
    }

    fun playTracksShuffled(playlistTracks: List<Track>) {
        if (playlistTracks.isEmpty()) return
        if (!playbackState.value.shuffle) toggleShuffle()
        playTrack(playlistTracks.random(), playlistTracks)
    }
}

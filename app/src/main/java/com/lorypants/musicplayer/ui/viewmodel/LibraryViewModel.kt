package com.lorypants.musicplayer.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.lorypants.musicplayer.domain.model.Album
import com.lorypants.musicplayer.domain.model.AlbumSortField
import com.lorypants.musicplayer.domain.model.Artist
import com.lorypants.musicplayer.domain.model.ArtistSortField
import com.lorypants.musicplayer.domain.model.LibrarySortPreferences
import com.lorypants.musicplayer.domain.model.PlaybackState
import com.lorypants.musicplayer.domain.model.Playlist
import com.lorypants.musicplayer.domain.model.PlaylistId
import com.lorypants.musicplayer.domain.model.PlaylistSortField
import com.lorypants.musicplayer.domain.model.RepeatMode
import com.lorypants.musicplayer.domain.model.SortDirection
import com.lorypants.musicplayer.domain.model.Track
import com.lorypants.musicplayer.domain.model.TrackId
import com.lorypants.musicplayer.domain.model.TrackSortField
import com.lorypants.musicplayer.domain.port.`in`.ManagePlaylistUseCase
import com.lorypants.musicplayer.domain.port.`in`.ManageQueueUseCase
import com.lorypants.musicplayer.domain.port.`in`.PlayTrackFromListUseCase
import com.lorypants.musicplayer.domain.port.`in`.ToggleFavoriteUseCase
import com.lorypants.musicplayer.domain.port.out.AudioPlaybackPort
import com.lorypants.musicplayer.domain.port.out.LibraryPreferencesPort
import com.lorypants.musicplayer.domain.port.out.MusicCatalogPort
import com.lorypants.musicplayer.domain.port.out.SortPreferencesPort
import com.lorypants.musicplayer.ui.state.LibraryTab
import com.lorypants.musicplayer.ui.state.LibraryUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class LibraryViewModel(
    private val musicCatalogPort: MusicCatalogPort,
    private val libraryPreferencesPort: LibraryPreferencesPort,
    private val audioPlaybackPort: AudioPlaybackPort,
    private val sortPreferencesPort: SortPreferencesPort,
    private val playTrackFromListUseCase: PlayTrackFromListUseCase,
    private val manageQueueUseCase: ManageQueueUseCase,
    private val toggleFavoriteUseCase: ToggleFavoriteUseCase,
    private val managePlaylistUseCase: ManagePlaylistUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        sortPreferencesPort.getSortPreferences().let { prefs ->
            LibraryUiState(
                tracksSort = prefs.tracks,
                albumsSort = prefs.albums,
                artistsSort = prefs.artists,
                favoritesSort = prefs.favorites,
                playlistsSort = prefs.playlists
            )
        }
    )
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()

    private val _playbackState = MutableStateFlow(PlaybackState())
    val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    val currentPlayingTrackId: StateFlow<TrackId?> = playbackState
        .map { it.currentTrack?.id }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val hasQueue: StateFlow<Boolean> = playbackState
        .map { it.hasQueue }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    @Volatile
    private var latestFavoriteIds: Set<String> = emptySet()

    private var hasAttemptedQueueRestore = false
    private var lastAutoResyncMs = 0L

    companion object {
        private const val AUTO_RESYNC_COOLDOWN_MS = 5_000L
    }

    init {
        observeCatalog()
        observePreferences()
        observePlayback()
    }

    private fun observeCatalog() {
        viewModelScope.launch {
            musicCatalogPort.observeTracks().collect { tracks ->
                _uiState.update { current ->
                    current.copy(
                        tracks = tracks,
                        hasLoadedCatalog = true,
                        albumTracks = current.selectedAlbum?.let { album ->
                            tracks.filter { it.albumId == album.id }
                        } ?: current.albumTracks,
                        artistTracks = current.selectedArtist?.let { artist ->
                            tracks.filter {
                                it.artistIds.any { id -> id.value.equals(artist.id.value, ignoreCase = true) } ||
                                it.artistId.value.equals(artist.id.value, ignoreCase = true)
                            }
                        } ?: current.artistTracks,
                        playlistTracks = current.selectedPlaylist?.let { pl ->
                            resolvePlaylistTracks(pl, tracks)
                        } ?: current.playlistTracks
                    )
                }
                if (!hasAttemptedQueueRestore) {
                    if (tracks.isNotEmpty()) {
                        hasAttemptedQueueRestore = true
                        audioPlaybackPort.restoreQueue(tracks)
                    }
                } else {
                    audioPlaybackPort.syncQueueWithCatalog(tracks)
                }
            }
        }

        viewModelScope.launch {
            musicCatalogPort.observeAlbums().collect { albums ->
                _uiState.update { it.copy(albums = albums) }
            }
        }

        viewModelScope.launch {
            musicCatalogPort.observeArtists().collect { artists ->
                _uiState.update { it.copy(artists = artists) }
            }
        }

        viewModelScope.launch {
            musicCatalogPort.observeSelectedFolder().collect { folderUri ->
                val folderName = folderUri?.let { extractFolderName(it) }
                _uiState.update { it.copy(selectedFolderUri = folderUri, selectedFolderName = folderName) }
            }
        }
    }

    private fun observePreferences() {
        viewModelScope.launch {
            libraryPreferencesPort.observeFavoriteTracks().collect { favorites ->
                val favoriteIds = favorites.map { it.id.value }.toSet()
                latestFavoriteIds = favoriteIds
                _uiState.update { current ->
                    current.copy(favoriteTracks = favorites)
                }
                _playbackState.update { currentPlayback ->
                    syncPlaybackFavorites(currentPlayback, favoriteIds)
                }
            }
        }

        viewModelScope.launch {
            libraryPreferencesPort.observePlaylists().collect { playlists ->
                _uiState.update { current ->
                    val updatedSelected = current.selectedPlaylist?.let { sel ->
                        playlists.firstOrNull { it.id == sel.id }
                    }
                    val updatedPlaylistTracks = updatedSelected?.let { pl ->
                        resolvePlaylistTracks(pl, current.tracks)
                    } ?: emptyList()

                    current.copy(
                        playlists = playlists,
                        selectedPlaylist = updatedSelected,
                        playlistTracks = updatedPlaylistTracks
                    )
                }
            }
        }
    }

    private fun observePlayback() {
        viewModelScope.launch {
            audioPlaybackPort.playbackState.collect { rawPlaybackState ->
                _playbackState.value = syncPlaybackFavorites(rawPlaybackState, latestFavoriteIds)
            }
        }

        viewModelScope.launch {
            audioPlaybackPort.catalogDesyncEvents.collect {
                val now = android.os.SystemClock.elapsedRealtime()
                if (now - lastAutoResyncMs >= AUTO_RESYNC_COOLDOWN_MS) {
                    lastAutoResyncMs = now
                    refreshLibrary(forceMetadataRefresh = true, showLoadingIndicator = false)
                }
            }
        }
    }

    private fun resolvePlaylistTracks(playlist: Playlist, allTracks: List<Track>): List<Track> {
        val tracksById = allTracks.associateBy { it.id.value }
        return playlist.trackIds.mapNotNull { id -> tracksById[id.value] }
    }

    private fun syncPlaybackFavorites(
        playbackState: PlaybackState,
        favoriteIds: Set<String>
    ): PlaybackState {
        val currentTrack = playbackState.currentTrack
        val updatedCurrent = currentTrack?.let { track ->
            val isFav = favoriteIds.contains(track.id.value)
            if (track.isFavorite == isFav) track else track.copy(isFavorite = isFav)
        }
        var queueChanged = false
        val updatedQueue = playbackState.queue.map { item ->
            val isFav = favoriteIds.contains(item.track.id.value)
            if (item.track.isFavorite == isFav) {
                item
            } else {
                queueChanged = true
                item.copy(track = item.track.copy(isFavorite = isFav))
            }
        }
        return if (updatedCurrent === currentTrack && !queueChanged) {
            playbackState
        } else {
            playbackState.copy(
                currentTrack = updatedCurrent,
                queue = if (queueChanged) updatedQueue else playbackState.queue
            )
        }
    }

    fun ensureLibraryLoaded() {
        viewModelScope.launch {
            if (!musicCatalogPort.hasCachedTracks()) {
                refreshLibrary(forceMetadataRefresh = true, showLoadingIndicator = true)
            } else {
                musicCatalogPort.syncIfFolderChanged()
            }
        }
    }

    fun refreshLibrary(
        forceMetadataRefresh: Boolean = true,
        showLoadingIndicator: Boolean = true
    ) {
        viewModelScope.launch {
            if (showLoadingIndicator && _uiState.value.tracks.isEmpty()) {
                _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            }
            val result = musicCatalogPort.refreshLocalLibrary(forceMetadataRefresh = forceMetadataRefresh)
            _uiState.update {
                it.copy(
                    isLoading = false,
                    errorMessage = result.exceptionOrNull()?.localizedMessage
                )
            }
        }
    }

    fun selectFolder(folderUri: String?) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    errorMessage = null,
                    selectedAlbum = null,
                    albumTracks = emptyList(),
                    selectedArtist = null,
                    artistTracks = emptyList(),
                    selectedPlaylist = null,
                    playlistTracks = emptyList()
                )
            }
            val result = musicCatalogPort.setSelectedFolder(folderUri)
            _uiState.update {
                it.copy(
                    isLoading = false,
                    errorMessage = result.exceptionOrNull()?.localizedMessage
                )
            }
        }
    }

    private fun extractFolderName(uriString: String): String {
        return try {
            val decoded = java.net.URLDecoder.decode(uriString, "UTF-8")
            decoded.substringAfterLast(':').substringAfterLast('/').ifBlank { "Cartella" }
        } catch (_: Exception) {
            "Cartella"
        }
    }

    fun selectTab(tab: LibraryTab) {
        _uiState.update {
            it.copy(
                currentTab = tab,
                selectedAlbum = null,
                selectedArtist = null,
                selectedPlaylist = null
            )
        }
    }

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    private fun updateSortPreferences(transform: (LibraryUiState) -> LibraryUiState) {
        _uiState.update { current ->
            val updated = transform(current)
            sortPreferencesPort.saveSortPreferences(
                LibrarySortPreferences(
                    tracks = updated.tracksSort,
                    albums = updated.albumsSort,
                    artists = updated.artistsSort,
                    favorites = updated.favoritesSort,
                    playlists = updated.playlistsSort
                )
            )
            updated
        }
    }

    fun setTracksSortField(field: TrackSortField) {
        updateSortPreferences { it.copy(tracksSort = it.tracksSort.copy(field = field)) }
    }

    fun setTracksSortDirection(direction: SortDirection) {
        updateSortPreferences { it.copy(tracksSort = it.tracksSort.copy(direction = direction)) }
    }

    fun toggleTracksSortDirection() {
        updateSortPreferences {
            it.copy(tracksSort = it.tracksSort.copy(direction = it.tracksSort.direction.toggled()))
        }
    }

    fun setAlbumsSortField(field: AlbumSortField) {
        updateSortPreferences { it.copy(albumsSort = it.albumsSort.copy(field = field)) }
    }

    fun setAlbumsSortDirection(direction: SortDirection) {
        updateSortPreferences { it.copy(albumsSort = it.albumsSort.copy(direction = direction)) }
    }

    fun toggleAlbumsSortDirection() {
        updateSortPreferences {
            it.copy(albumsSort = it.albumsSort.copy(direction = it.albumsSort.direction.toggled()))
        }
    }

    fun setArtistsSortField(field: ArtistSortField) {
        updateSortPreferences { it.copy(artistsSort = it.artistsSort.copy(field = field)) }
    }

    fun setArtistsSortDirection(direction: SortDirection) {
        updateSortPreferences { it.copy(artistsSort = it.artistsSort.copy(direction = direction)) }
    }

    fun toggleArtistsSortDirection() {
        updateSortPreferences {
            it.copy(artistsSort = it.artistsSort.copy(direction = it.artistsSort.direction.toggled()))
        }
    }

    fun setFavoritesSortField(field: TrackSortField) {
        updateSortPreferences { it.copy(favoritesSort = it.favoritesSort.copy(field = field)) }
    }

    fun setFavoritesSortDirection(direction: SortDirection) {
        updateSortPreferences { it.copy(favoritesSort = it.favoritesSort.copy(direction = direction)) }
    }

    fun toggleFavoritesSortDirection() {
        updateSortPreferences {
            it.copy(favoritesSort = it.favoritesSort.copy(direction = it.favoritesSort.direction.toggled()))
        }
    }

    fun setPlaylistsSortField(field: PlaylistSortField) {
        updateSortPreferences { it.copy(playlistsSort = it.playlistsSort.copy(field = field)) }
    }

    fun setPlaylistsSortDirection(direction: SortDirection) {
        updateSortPreferences { it.copy(playlistsSort = it.playlistsSort.copy(direction = direction)) }
    }

    fun togglePlaylistsSortDirection() {
        updateSortPreferences {
            it.copy(playlistsSort = it.playlistsSort.copy(direction = it.playlistsSort.direction.toggled()))
        }
    }

    fun selectAlbum(album: Album?) {
        _uiState.update { current ->
            val albumTracks = if (album != null) {
                current.tracks.filter { it.albumId == album.id }
            } else {
                emptyList()
            }
            current.copy(selectedAlbum = album, albumTracks = albumTracks)
        }
    }

    fun selectArtist(artist: Artist?) {
        _uiState.update { current ->
            val artistTracks = if (artist != null) {
                current.tracks.filter {
                    it.artistIds.any { id -> id.value.equals(artist.id.value, ignoreCase = true) } ||
                    it.artistId.value.equals(artist.id.value, ignoreCase = true)
                }
            } else {
                emptyList()
            }
            current.copy(selectedArtist = artist, artistTracks = artistTracks)
        }
    }

    fun selectPlaylist(playlist: Playlist?) {
        _uiState.update { current ->
            val tracks = if (playlist != null) {
                resolvePlaylistTracks(playlist, current.tracks)
            } else {
                emptyList()
            }
            current.copy(selectedPlaylist = playlist, playlistTracks = tracks)
        }
    }

    fun playTrack(tracks: List<Track>, track: Track) {
        playTrackFromListUseCase(tracks = tracks, selectedTrack = track)
    }

    fun playQueue(tracks: List<Track>, startIndex: Int = 0) {
        manageQueueUseCase.playTracks(tracks = tracks, startIndex = startIndex)
    }

    fun shufflePlay(tracks: List<Track>) {
        manageQueueUseCase.shufflePlayTracks(tracks)
    }

    fun addTrackToQueue(track: Track) {
        manageQueueUseCase.addTrackToQueue(track)
    }

    fun addTracksToQueue(tracks: List<Track>) {
        manageQueueUseCase.addTracksToQueue(tracks)
    }

    fun playTrackNext(track: Track) {
        manageQueueUseCase.playTrackNext(track)
    }

    fun playTracksNext(tracks: List<Track>) {
        manageQueueUseCase.playTracksNext(tracks)
    }

    fun playQueueItemAt(index: Int) {
        manageQueueUseCase.playQueueItemAt(index)
    }

    fun removeFromQueue(index: Int) {
        manageQueueUseCase.removeFromQueue(index)
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        manageQueueUseCase.moveQueueItem(fromIndex = fromIndex, toIndex = toIndex)
    }

    fun clearQueue() {
        manageQueueUseCase.clearQueue()
    }

    fun toggleFavorite(track: Track) {
        viewModelScope.launch {
            toggleFavoriteUseCase(trackId = track.id, isCurrentlyFavorite = track.isFavorite)
        }
    }

    fun togglePlayPause() {
        audioPlaybackPort.playOrTogglePause()
    }

    fun pause() {
        audioPlaybackPort.pause()
    }

    fun skipNext() {
        audioPlaybackPort.skipNext()
    }

    fun skipPrevious() {
        audioPlaybackPort.skipPrevious()
    }

    fun seekTo(positionMs: Long) {
        audioPlaybackPort.seekTo(positionMs)
    }

    fun setRepeatMode(mode: RepeatMode) {
        audioPlaybackPort.setRepeatMode(mode)
    }

    fun setShuffleEnabled(enabled: Boolean) {
        audioPlaybackPort.setShuffleEnabled(enabled)
    }

    fun createPlaylist(name: String) {
        viewModelScope.launch {
            managePlaylistUseCase.createPlaylist(name)
        }
    }

    fun renamePlaylist(playlistId: PlaylistId, newName: String) {
        viewModelScope.launch {
            managePlaylistUseCase.renamePlaylist(playlistId, newName)
        }
    }

    fun deletePlaylist(playlistId: PlaylistId) {
        viewModelScope.launch {
            managePlaylistUseCase.deletePlaylist(playlistId)
        }
    }

    fun addTrackToPlaylist(playlistId: PlaylistId, trackId: TrackId) {
        viewModelScope.launch {
            managePlaylistUseCase.addTrackToPlaylist(playlistId, trackId)
        }
    }

    fun addTracksToPlaylist(playlistId: PlaylistId, trackIds: List<TrackId>) {
        viewModelScope.launch {
            managePlaylistUseCase.addTracksToPlaylist(playlistId, trackIds)
        }
    }

    fun removeTrackFromPlaylist(playlistId: PlaylistId, trackId: TrackId) {
        viewModelScope.launch {
            managePlaylistUseCase.removeTrackFromPlaylist(playlistId, trackId)
        }
    }

    fun removeTracksFromPlaylist(playlistId: PlaylistId, trackIds: List<TrackId>) {
        viewModelScope.launch {
            managePlaylistUseCase.removeTracksFromPlaylist(playlistId, trackIds)
        }
    }

    fun updatePlaylistArtwork(playlistId: PlaylistId, customArtworkUri: String?) {
        viewModelScope.launch {
            managePlaylistUseCase.updatePlaylistArtwork(playlistId, customArtworkUri)
        }
    }

    fun reorderPlaylistTracks(playlistId: PlaylistId, orderedTrackIds: List<TrackId>) {
        viewModelScope.launch {
            managePlaylistUseCase.reorderPlaylistTracks(playlistId, orderedTrackIds)
        }
    }

    override fun onCleared() {
        super.onCleared()
        audioPlaybackPort.release()
    }

    class Factory(
        private val musicCatalogPort: MusicCatalogPort,
        private val libraryPreferencesPort: LibraryPreferencesPort,
        private val audioPlaybackPort: AudioPlaybackPort,
        private val sortPreferencesPort: SortPreferencesPort,
        private val playTrackFromListUseCase: PlayTrackFromListUseCase,
        private val manageQueueUseCase: ManageQueueUseCase,
        private val toggleFavoriteUseCase: ToggleFavoriteUseCase,
        private val managePlaylistUseCase: ManagePlaylistUseCase
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return LibraryViewModel(
                musicCatalogPort,
                libraryPreferencesPort,
                audioPlaybackPort,
                sortPreferencesPort,
                playTrackFromListUseCase,
                manageQueueUseCase,
                toggleFavoriteUseCase,
                managePlaylistUseCase
            ) as T
        }
    }
}

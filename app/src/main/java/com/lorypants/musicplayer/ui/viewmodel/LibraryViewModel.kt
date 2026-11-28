package com.lorypants.musicplayer.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.lorypants.musicplayer.domain.model.Album
import com.lorypants.musicplayer.domain.model.Artist
import com.lorypants.musicplayer.domain.model.Playlist
import com.lorypants.musicplayer.domain.model.PlaylistId
import com.lorypants.musicplayer.domain.model.RepeatMode
import com.lorypants.musicplayer.domain.model.Track
import com.lorypants.musicplayer.domain.model.TrackId
import com.lorypants.musicplayer.domain.port.`in`.ManagePlaylistUseCase
import com.lorypants.musicplayer.domain.port.`in`.PlayTrackFromListUseCase
import com.lorypants.musicplayer.domain.port.`in`.ToggleFavoriteUseCase
import com.lorypants.musicplayer.domain.port.out.AudioPlaybackPort
import com.lorypants.musicplayer.domain.port.out.LibraryPreferencesPort
import com.lorypants.musicplayer.domain.port.out.MusicCatalogPort
import com.lorypants.musicplayer.ui.state.LibraryTab
import com.lorypants.musicplayer.ui.state.LibraryUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class LibraryViewModel(
    private val musicCatalogPort: MusicCatalogPort,
    private val libraryPreferencesPort: LibraryPreferencesPort,
    private val audioPlaybackPort: AudioPlaybackPort,
    private val playTrackFromListUseCase: PlayTrackFromListUseCase,
    private val toggleFavoriteUseCase: ToggleFavoriteUseCase,
    private val managePlaylistUseCase: ManagePlaylistUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(LibraryUiState())
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()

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
                            val idSet = pl.trackIds.map { it.value }.toSet()
                            tracks.filter { idSet.contains(it.id.value) }
                        } ?: current.playlistTracks
                    )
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
                _uiState.update { it.copy(favoriteTracks = favorites) }
            }
        }

        viewModelScope.launch {
            libraryPreferencesPort.observePlaylists().collect { playlists ->
                _uiState.update { current ->
                    val updatedSelected = current.selectedPlaylist?.let { sel ->
                        playlists.firstOrNull { it.id == sel.id }
                    }
                    val updatedPlaylistTracks = updatedSelected?.let { pl ->
                        val idSet = pl.trackIds.map { it.value }.toSet()
                        current.tracks.filter { idSet.contains(it.id.value) }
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
            audioPlaybackPort.playbackState.collect { playbackState ->
                _uiState.update { it.copy(playbackState = playbackState) }
            }
        }
    }

    fun refreshLibrary() {
        viewModelScope.launch {
            if (_uiState.value.tracks.isEmpty()) {
                _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            }
            val result = musicCatalogPort.refreshLocalLibrary()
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
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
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
                val idSet = playlist.trackIds.map { it.value }.toSet()
                current.tracks.filter { idSet.contains(it.id.value) }
            } else {
                emptyList()
            }
            current.copy(selectedPlaylist = playlist, playlistTracks = tracks)
        }
    }

    fun playTrack(tracks: List<Track>, track: Track) {
        playTrackFromListUseCase(tracks = tracks, selectedTrack = track)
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
        private val playTrackFromListUseCase: PlayTrackFromListUseCase,
        private val toggleFavoriteUseCase: ToggleFavoriteUseCase,
        private val managePlaylistUseCase: ManagePlaylistUseCase
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return LibraryViewModel(
                musicCatalogPort,
                libraryPreferencesPort,
                audioPlaybackPort,
                playTrackFromListUseCase,
                toggleFavoriteUseCase,
                managePlaylistUseCase
            ) as T
        }
    }
}

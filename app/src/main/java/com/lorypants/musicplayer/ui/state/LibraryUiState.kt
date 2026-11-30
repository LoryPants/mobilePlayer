package com.lorypants.musicplayer.ui.state

import com.lorypants.musicplayer.domain.model.Album
import com.lorypants.musicplayer.domain.model.AlbumSortField
import com.lorypants.musicplayer.domain.model.Artist
import com.lorypants.musicplayer.domain.model.ArtistSortField
import com.lorypants.musicplayer.domain.model.PlaybackState
import com.lorypants.musicplayer.domain.model.Playlist
import com.lorypants.musicplayer.domain.model.PlaylistSortField
import com.lorypants.musicplayer.domain.model.SortConfig
import com.lorypants.musicplayer.domain.model.Track
import com.lorypants.musicplayer.domain.model.TrackSortField

enum class LibraryTab(val title: String) {
    TRACKS("Brani"),
    ALBUMS("Album"),
    ARTISTS("Artisti"),
    FAVORITES("Preferiti"),
    PLAYLISTS("Playlist")
}

data class LibraryUiState(
    val currentTab: LibraryTab = LibraryTab.TRACKS,
    val searchQuery: String = "",
    val selectedFolderUri: String? = null,
    val selectedFolderName: String? = null,
    val tracks: List<Track> = emptyList(),
    val albums: List<Album> = emptyList(),
    val artists: List<Artist> = emptyList(),
    val favoriteTracks: List<Track> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val tracksSort: SortConfig<TrackSortField> = SortConfig(TrackSortField.ALPHABETICAL),
    val albumsSort: SortConfig<AlbumSortField> = SortConfig(AlbumSortField.ALPHABETICAL),
    val artistsSort: SortConfig<ArtistSortField> = SortConfig(ArtistSortField.ALPHABETICAL),
    val favoritesSort: SortConfig<TrackSortField> = SortConfig(TrackSortField.ALPHABETICAL),
    val playlistsSort: SortConfig<PlaylistSortField> = SortConfig(PlaylistSortField.ALPHABETICAL),
    val selectedAlbum: Album? = null,
    val albumTracks: List<Track> = emptyList(),
    val selectedArtist: Artist? = null,
    val artistTracks: List<Track> = emptyList(),
    val selectedPlaylist: Playlist? = null,
    val playlistTracks: List<Track> = emptyList(),
    val playbackState: PlaybackState = PlaybackState(),
    val hasLoadedCatalog: Boolean = false,
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

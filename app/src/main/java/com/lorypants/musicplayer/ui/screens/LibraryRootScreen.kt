package com.lorypants.musicplayer.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.lorypants.musicplayer.R
import com.lorypants.musicplayer.ui.components.MiniPlayerBar
import com.lorypants.musicplayer.ui.components.PlayerBottomSheet
import com.lorypants.musicplayer.ui.state.LibraryTab
import com.lorypants.musicplayer.ui.viewmodel.LibraryViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryRootScreen(
    viewModel: LibraryViewModel,
    onPickFolderClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var isSearchActive by remember { mutableStateOf(false) }
    var showFullPlayer by remember { mutableStateOf(false) }

    androidx.activity.compose.BackHandler(enabled = isSearchActive) {
        isSearchActive = false
        viewModel.setSearchQuery("")
    }

    LaunchedEffect(uiState.errorMessage) {
        uiState.errorMessage?.let { error ->
            snackbarHostState.showSnackbar(error)
        }
    }

    val filteredTracks = remember(uiState.tracks, uiState.searchQuery) {
        if (uiState.searchQuery.isBlank()) {
            uiState.tracks
        } else {
            uiState.tracks.filter {
                it.title.contains(uiState.searchQuery, ignoreCase = true) ||
                    it.artistName.contains(uiState.searchQuery, ignoreCase = true) ||
                    it.artistNames.any { name -> name.contains(uiState.searchQuery, ignoreCase = true) } ||
                    it.albumTitle.contains(uiState.searchQuery, ignoreCase = true)
            }
        }
    }

    val filteredAlbums = remember(uiState.albums, uiState.searchQuery) {
        if (uiState.searchQuery.isBlank()) {
            uiState.albums
        } else {
            uiState.albums.filter {
                it.title.contains(uiState.searchQuery, ignoreCase = true) ||
                    it.artistName.contains(uiState.searchQuery, ignoreCase = true)
            }
        }
    }

    val filteredArtists = remember(uiState.artists, uiState.searchQuery) {
        if (uiState.searchQuery.isBlank()) {
            uiState.artists
        } else {
            uiState.artists.filter {
                it.name.contains(uiState.searchQuery, ignoreCase = true)
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            if (isSearchActive) {
                TopAppBar(
                    title = {
                        TextField(
                            value = uiState.searchQuery,
                            onValueChange = { viewModel.setSearchQuery(it) },
                            placeholder = { Text("Cerca brani, album, artisti...") },
                            singleLine = true,
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                disabledContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = {
                            isSearchActive = false
                            viewModel.setSearchQuery("")
                        }) {
                            Icon(imageVector = Icons.Default.Close, contentDescription = "Chiudi ricerca")
                        }
                    }
                )
            } else {
                TopAppBar(
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AsyncImage(
                                model = R.mipmap.ic_launcher,
                                contentDescription = "Icona app",
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(
                                modifier = Modifier.clickable(onClick = onPickFolderClick)
                            ) {
                                Text(
                                    text = "Music Player",
                                    style = MaterialTheme.typography.titleLarge
                                )
                                val folderSubtitle = uiState.selectedFolderName?.let { "Cartella: $it" }
                                    ?: "Tutti i brani del dispositivo"
                                Text(
                                    text = folderSubtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    },
                    actions = {
                        IconButton(onClick = onPickFolderClick) {
                            Icon(imageVector = Icons.Default.FolderOpen, contentDescription = "Scegli cartella")
                        }
                        IconButton(onClick = { isSearchActive = true }) {
                            Icon(imageVector = Icons.Default.Search, contentDescription = "Cerca")
                        }
                        IconButton(onClick = { viewModel.refreshLibrary() }) {
                            Icon(imageVector = Icons.Default.Refresh, contentDescription = "Aggiorna libreria")
                        }
                    }
                )
            }
        },
        bottomBar = {
            Column {
                MiniPlayerBar(
                    playbackState = uiState.playbackState,
                    onTogglePlayPause = { viewModel.togglePlayPause() },
                    onSkipNext = { viewModel.skipNext() },
                    onSkipPrevious = { viewModel.skipPrevious() },
                    onClick = { showFullPlayer = true }
                )

                NavigationBar {
                    NavigationBarItem(
                        selected = uiState.currentTab == LibraryTab.TRACKS,
                        onClick = { viewModel.selectTab(LibraryTab.TRACKS) },
                        icon = { Icon(Icons.Default.MusicNote, contentDescription = null) },
                        label = { Text(LibraryTab.TRACKS.title) }
                    )
                    NavigationBarItem(
                        selected = uiState.currentTab == LibraryTab.ALBUMS,
                        onClick = { viewModel.selectTab(LibraryTab.ALBUMS) },
                        icon = { Icon(Icons.Default.Album, contentDescription = null) },
                        label = { Text(LibraryTab.ALBUMS.title) }
                    )
                    NavigationBarItem(
                        selected = uiState.currentTab == LibraryTab.ARTISTS,
                        onClick = { viewModel.selectTab(LibraryTab.ARTISTS) },
                        icon = { Icon(Icons.Default.Person, contentDescription = null) },
                        label = { Text(LibraryTab.ARTISTS.title) }
                    )
                    NavigationBarItem(
                        selected = uiState.currentTab == LibraryTab.FAVORITES,
                        onClick = { viewModel.selectTab(LibraryTab.FAVORITES) },
                        icon = { Icon(Icons.Default.Favorite, contentDescription = null) },
                        label = { Text(LibraryTab.FAVORITES.title) }
                    )
                    NavigationBarItem(
                        selected = uiState.currentTab == LibraryTab.PLAYLISTS,
                        onClick = { viewModel.selectTab(LibraryTab.PLAYLISTS) },
                        icon = { Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null) },
                        label = { Text(LibraryTab.PLAYLISTS.title) }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (uiState.currentTab) {
                LibraryTab.TRACKS -> TracksTab(
                    tracks = filteredTracks,
                    playlists = uiState.playlists,
                    currentPlayingTrackId = uiState.playbackState.currentTrack?.id,
                    selectedFolderName = uiState.selectedFolderName,
                    onPickFolderClick = onPickFolderClick,
                    onTrackClick = { track -> viewModel.playTrack(filteredTracks, track) },
                    onToggleFavorite = { track -> viewModel.toggleFavorite(track) },
                    onAddToPlaylist = { playlistId, trackId ->
                        viewModel.addTrackToPlaylist(playlistId, trackId)
                    }
                )

                LibraryTab.ALBUMS -> AlbumsTab(
                    albums = filteredAlbums,
                    selectedAlbum = uiState.selectedAlbum,
                    albumTracks = uiState.albumTracks,
                    playlists = uiState.playlists,
                    currentPlayingTrackId = uiState.playbackState.currentTrack?.id,
                    onAlbumClick = { album -> viewModel.selectAlbum(album) },
                    onBackClick = { viewModel.selectAlbum(null) },
                    onTrackClick = { track -> viewModel.playTrack(uiState.albumTracks, track) },
                    onPlayAllClick = { tracks ->
                        if (tracks.isNotEmpty()) viewModel.playTrack(tracks, tracks.first())
                    },
                    onToggleFavorite = { track -> viewModel.toggleFavorite(track) },
                    onAddToPlaylist = { playlistId, trackId ->
                        viewModel.addTrackToPlaylist(playlistId, trackId)
                    }
                )

                LibraryTab.ARTISTS -> ArtistsTab(
                    artists = filteredArtists,
                    selectedArtist = uiState.selectedArtist,
                    artistTracks = uiState.artistTracks,
                    playlists = uiState.playlists,
                    currentPlayingTrackId = uiState.playbackState.currentTrack?.id,
                    onArtistClick = { artist -> viewModel.selectArtist(artist) },
                    onBackClick = { viewModel.selectArtist(null) },
                    onTrackClick = { track -> viewModel.playTrack(uiState.artistTracks, track) },
                    onPlayAllClick = { tracks ->
                        if (tracks.isNotEmpty()) viewModel.playTrack(tracks, tracks.first())
                    },
                    onToggleFavorite = { track -> viewModel.toggleFavorite(track) },
                    onAddToPlaylist = { playlistId, trackId ->
                        viewModel.addTrackToPlaylist(playlistId, trackId)
                    }
                )

                LibraryTab.FAVORITES -> FavoritesTab(
                    favoriteTracks = uiState.favoriteTracks,
                    playlists = uiState.playlists,
                    currentPlayingTrackId = uiState.playbackState.currentTrack?.id,
                    onTrackClick = { track -> viewModel.playTrack(uiState.favoriteTracks, track) },
                    onPlayAllClick = { tracks ->
                        if (tracks.isNotEmpty()) viewModel.playTrack(tracks, tracks.first())
                    },
                    onToggleFavorite = { track -> viewModel.toggleFavorite(track) },
                    onAddToPlaylist = { playlistId, trackId ->
                        viewModel.addTrackToPlaylist(playlistId, trackId)
                    }
                )

                LibraryTab.PLAYLISTS -> PlaylistsTab(
                    playlists = uiState.playlists,
                    selectedPlaylist = uiState.selectedPlaylist,
                    playlistTracks = uiState.playlistTracks,
                    allTracks = uiState.tracks,
                    currentPlayingTrackId = uiState.playbackState.currentTrack?.id,
                    onPlaylistClick = { playlist -> viewModel.selectPlaylist(playlist) },
                    onBackClick = { viewModel.selectPlaylist(null) },
                    onCreatePlaylist = { name -> viewModel.createPlaylist(name) },
                    onRenamePlaylist = { playlistId, name ->
                        viewModel.renamePlaylist(playlistId, name)
                    },
                    onDeletePlaylist = { playlistId -> viewModel.deletePlaylist(playlistId) },
                    onTrackClick = { track -> viewModel.playTrack(uiState.playlistTracks, track) },
                    onPlayAllClick = { tracks ->
                        if (tracks.isNotEmpty()) viewModel.playTrack(tracks, tracks.first())
                    },
                    onRemoveTrackFromPlaylist = { playlistId, trackId ->
                        viewModel.removeTrackFromPlaylist(playlistId, trackId)
                    },
                    onAddTracksToPlaylist = { playlistId, trackIds ->
                        viewModel.addTracksToPlaylist(playlistId, trackIds)
                    },
                    onRemoveTracksFromPlaylist = { playlistId, trackIds ->
                        viewModel.removeTracksFromPlaylist(playlistId, trackIds)
                    },
                    onUpdatePlaylistArtwork = { playlistId, artworkUri ->
                        viewModel.updatePlaylistArtwork(playlistId, artworkUri)
                    }
                )
            }

            if (uiState.isLoading) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            }
        }
    }

    if (showFullPlayer && uiState.playbackState.currentTrack != null) {
        PlayerBottomSheet(
            playbackState = uiState.playbackState,
            onDismiss = { showFullPlayer = false },
            onTogglePlayPause = { viewModel.togglePlayPause() },
            onSkipNext = { viewModel.skipNext() },
            onSkipPrevious = { viewModel.skipPrevious() },
            onSeekTo = { positionMs -> viewModel.seekTo(positionMs) },
            onToggleFavorite = { track -> viewModel.toggleFavorite(track) },
            onSetRepeatMode = { mode -> viewModel.setRepeatMode(mode) },
            onSetShuffleEnabled = { enabled -> viewModel.setShuffleEnabled(enabled) }
        )
    }
}

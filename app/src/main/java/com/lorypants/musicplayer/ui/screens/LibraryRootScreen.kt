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
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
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
import androidx.compose.runtime.rememberCoroutineScope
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
import com.lorypants.musicplayer.domain.model.AlbumSortField
import com.lorypants.musicplayer.domain.model.ArtistSortField
import com.lorypants.musicplayer.domain.model.LibrarySorter
import com.lorypants.musicplayer.domain.model.PlaylistSortField
import com.lorypants.musicplayer.domain.model.SortDirection
import com.lorypants.musicplayer.domain.model.TrackSortField
import com.lorypants.musicplayer.ui.components.MiniPlayerBar
import com.lorypants.musicplayer.ui.components.PlayerBottomSheet
import com.lorypants.musicplayer.ui.components.QueueBottomSheet
import com.lorypants.musicplayer.ui.components.SortMenuButton
import com.lorypants.musicplayer.ui.components.SortOption
import com.lorypants.musicplayer.ui.state.LibraryTab
import com.lorypants.musicplayer.ui.viewmodel.LibraryViewModel
import kotlinx.coroutines.launch

private val TrackSortOptions = listOf(
    SortOption(TrackSortField.ALPHABETICAL, "Alfabetico"),
    SortOption(TrackSortField.DURATION, "Durata")
)

private val AlbumSortOptions = listOf(
    SortOption(AlbumSortField.ALPHABETICAL, "Alfabetico"),
    SortOption(AlbumSortField.TRACK_COUNT, "Numero di brani"),
    SortOption(AlbumSortField.YEAR, "Anno")
)

private val ArtistSortOptions = listOf(
    SortOption(ArtistSortField.ALPHABETICAL, "Alfabetico"),
    SortOption(ArtistSortField.TRACK_COUNT, "Numero di brani"),
    SortOption(ArtistSortField.FAVORITE_COUNT, "Numero di preferiti")
)

private val PlaylistSortOptions = listOf(
    SortOption(PlaylistSortField.ALPHABETICAL, "Alfabetico"),
    SortOption(PlaylistSortField.TRACK_COUNT, "Numero di brani")
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryRootScreen(
    viewModel: LibraryViewModel,
    onPickFolderClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentPlayingTrackId by viewModel.currentPlayingTrackId.collectAsStateWithLifecycle()
    val hasQueue by viewModel.hasQueue.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var isSearchActive by remember { mutableStateOf(false) }
    var showFullPlayer by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }

    val isInDetailView = (uiState.currentTab == LibraryTab.ALBUMS && uiState.selectedAlbum != null) ||
        (uiState.currentTab == LibraryTab.ARTISTS && uiState.selectedArtist != null) ||
        (uiState.currentTab == LibraryTab.PLAYLISTS && uiState.selectedPlaylist != null)

    fun showQueueMessage(message: String) {
        coroutineScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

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

    val sortedTracks = remember(filteredTracks, uiState.tracksSort) {
        LibrarySorter.sortTracks(filteredTracks, uiState.tracksSort)
    }

    val sortedAlbums = remember(filteredAlbums, uiState.albumsSort) {
        LibrarySorter.sortAlbums(filteredAlbums, uiState.albumsSort)
    }

    val sortedArtists = remember(filteredArtists, uiState.artistsSort) {
        LibrarySorter.sortArtists(filteredArtists, uiState.artistsSort)
    }

    val sortedFavoriteTracks = remember(uiState.favoriteTracks, uiState.favoritesSort) {
        LibrarySorter.sortTracks(uiState.favoriteTracks, uiState.favoritesSort)
    }

    val sortedPlaylists = remember(uiState.playlists, uiState.playlistsSort) {
        LibrarySorter.sortPlaylists(uiState.playlists, uiState.playlistsSort)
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
                                    style = MaterialTheme.typography.titleLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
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
                        IconButton(onClick = { isSearchActive = true }) {
                            Icon(imageVector = Icons.Default.Search, contentDescription = "Cerca")
                        }
                        if (!isInDetailView) {
                            when (uiState.currentTab) {
                                LibraryTab.TRACKS -> SortMenuButton(
                                    options = TrackSortOptions,
                                    selectedField = uiState.tracksSort.field,
                                    direction = uiState.tracksSort.direction,
                                    isDefaultSort = uiState.tracksSort.field == TrackSortField.ALPHABETICAL &&
                                        uiState.tracksSort.direction == SortDirection.ASCENDING,
                                    onSelectField = { viewModel.setTracksSortField(it) },
                                    onSetDirection = { viewModel.setTracksSortDirection(it) }
                                )

                                LibraryTab.ALBUMS -> SortMenuButton(
                                    options = AlbumSortOptions,
                                    selectedField = uiState.albumsSort.field,
                                    direction = uiState.albumsSort.direction,
                                    isDefaultSort = uiState.albumsSort.field == AlbumSortField.ALPHABETICAL &&
                                        uiState.albumsSort.direction == SortDirection.ASCENDING,
                                    onSelectField = { viewModel.setAlbumsSortField(it) },
                                    onSetDirection = { viewModel.setAlbumsSortDirection(it) }
                                )

                                LibraryTab.ARTISTS -> SortMenuButton(
                                    options = ArtistSortOptions,
                                    selectedField = uiState.artistsSort.field,
                                    direction = uiState.artistsSort.direction,
                                    isDefaultSort = uiState.artistsSort.field == ArtistSortField.ALPHABETICAL &&
                                        uiState.artistsSort.direction == SortDirection.ASCENDING,
                                    onSelectField = { viewModel.setArtistsSortField(it) },
                                    onSetDirection = { viewModel.setArtistsSortDirection(it) }
                                )

                                LibraryTab.FAVORITES -> SortMenuButton(
                                    options = TrackSortOptions,
                                    selectedField = uiState.favoritesSort.field,
                                    direction = uiState.favoritesSort.direction,
                                    isDefaultSort = uiState.favoritesSort.field == TrackSortField.ALPHABETICAL &&
                                        uiState.favoritesSort.direction == SortDirection.ASCENDING,
                                    onSelectField = { viewModel.setFavoritesSortField(it) },
                                    onSetDirection = { viewModel.setFavoritesSortDirection(it) }
                                )

                                LibraryTab.PLAYLISTS -> SortMenuButton(
                                    options = PlaylistSortOptions,
                                    selectedField = uiState.playlistsSort.field,
                                    direction = uiState.playlistsSort.direction,
                                    isDefaultSort = uiState.playlistsSort.field == PlaylistSortField.ALPHABETICAL &&
                                        uiState.playlistsSort.direction == SortDirection.ASCENDING,
                                    onSelectField = { viewModel.setPlaylistsSortField(it) },
                                    onSetDirection = { viewModel.setPlaylistsSortDirection(it) }
                                )
                            }
                        }
                        IconButton(onClick = { showQueueSheet = true }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                                contentDescription = "Coda di riproduzione",
                                tint = if (hasQueue) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    LocalContentColor.current
                                }
                            )
                        }
                        Box {
                            IconButton(onClick = { showOverflowMenu = true }) {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = "Altre opzioni"
                                )
                            }
                            DropdownMenu(
                                expanded = showOverflowMenu,
                                onDismissRequest = { showOverflowMenu = false }
                            ) {
                                if (uiState.currentTab == LibraryTab.TRACKS && sortedTracks.isNotEmpty()) {
                                    DropdownMenuItem(
                                        text = { Text("Riproduci in ordine casuale") },
                                        leadingIcon = {
                                            Icon(Icons.Default.Shuffle, contentDescription = null)
                                        },
                                        onClick = {
                                            showOverflowMenu = false
                                            viewModel.shufflePlay(sortedTracks)
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Scegli cartella") },
                                    leadingIcon = {
                                        Icon(Icons.Default.FolderOpen, contentDescription = null)
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        onPickFolderClick()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Aggiorna libreria") },
                                    leadingIcon = {
                                        Icon(Icons.Default.Refresh, contentDescription = null)
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        viewModel.refreshLibrary()
                                    }
                                )
                            }
                        }
                    }
                )
            }
        },
        bottomBar = {
            Column {
                MiniPlayerHost(
                    viewModel = viewModel,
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
                    tracks = sortedTracks,
                    playlists = uiState.playlists,
                    currentPlayingTrackId = currentPlayingTrackId,
                    selectedFolderName = uiState.selectedFolderName,
                    hasLoadedCatalog = uiState.hasLoadedCatalog,
                    onPickFolderClick = onPickFolderClick,
                    onTrackClick = { track -> viewModel.playTrack(sortedTracks, track) },
                    onToggleFavorite = { track -> viewModel.toggleFavorite(track) },
                    onAddToPlaylist = { playlistId, trackId ->
                        viewModel.addTrackToPlaylist(playlistId, trackId)
                    },
                    onAddToQueue = { track ->
                        viewModel.addTrackToQueue(track)
                        showQueueMessage("\"${track.title}\" aggiunto alla coda")
                    },
                    onPlayNext = { track ->
                        viewModel.playTrackNext(track)
                        showQueueMessage("\"${track.title}\" verrà riprodotto dopo")
                    }
                )

                LibraryTab.ALBUMS -> AlbumsTab(
                    albums = sortedAlbums,
                    selectedAlbum = uiState.selectedAlbum,
                    albumTracks = uiState.albumTracks,
                    playlists = uiState.playlists,
                    currentPlayingTrackId = currentPlayingTrackId,
                    hasLoadedCatalog = uiState.hasLoadedCatalog,
                    onAlbumClick = { album -> viewModel.selectAlbum(album) },
                    onBackClick = { viewModel.selectAlbum(null) },
                    onTrackClick = { track -> viewModel.playTrack(uiState.albumTracks, track) },
                    onPlayAllClick = { tracks ->
                        if (tracks.isNotEmpty()) viewModel.playQueue(tracks)
                    },
                    onShufflePlayClick = { tracks ->
                        if (tracks.isNotEmpty()) viewModel.shufflePlay(tracks)
                    },
                    onToggleFavorite = { track -> viewModel.toggleFavorite(track) },
                    onAddToPlaylist = { playlistId, trackId ->
                        viewModel.addTrackToPlaylist(playlistId, trackId)
                    },
                    onAddToQueue = { track ->
                        viewModel.addTrackToQueue(track)
                        showQueueMessage("\"${track.title}\" aggiunto alla coda")
                    },
                    onPlayNext = { track ->
                        viewModel.playTrackNext(track)
                        showQueueMessage("\"${track.title}\" verrà riprodotto dopo")
                    },
                    onAddAllToQueue = { tracks ->
                        if (tracks.isNotEmpty()) {
                            viewModel.addTracksToQueue(tracks)
                            showQueueMessage("${tracks.size} brani aggiunti alla coda")
                        }
                    }
                )

                LibraryTab.ARTISTS -> ArtistsTab(
                    artists = sortedArtists,
                    selectedArtist = uiState.selectedArtist,
                    artistTracks = uiState.artistTracks,
                    playlists = uiState.playlists,
                    currentPlayingTrackId = currentPlayingTrackId,
                    showArtistFavoriteCount = uiState.artistsSort.field == ArtistSortField.FAVORITE_COUNT,
                    hasLoadedCatalog = uiState.hasLoadedCatalog,
                    onArtistClick = { artist -> viewModel.selectArtist(artist) },
                    onBackClick = { viewModel.selectArtist(null) },
                    onTrackClick = { track -> viewModel.playTrack(uiState.artistTracks, track) },
                    onPlayAllClick = { tracks ->
                        if (tracks.isNotEmpty()) viewModel.playQueue(tracks)
                    },
                    onShufflePlayClick = { tracks ->
                        if (tracks.isNotEmpty()) viewModel.shufflePlay(tracks)
                    },
                    onToggleFavorite = { track -> viewModel.toggleFavorite(track) },
                    onAddToPlaylist = { playlistId, trackId ->
                        viewModel.addTrackToPlaylist(playlistId, trackId)
                    },
                    onAddToQueue = { track ->
                        viewModel.addTrackToQueue(track)
                        showQueueMessage("\"${track.title}\" aggiunto alla coda")
                    },
                    onPlayNext = { track ->
                        viewModel.playTrackNext(track)
                        showQueueMessage("\"${track.title}\" verrà riprodotto dopo")
                    },
                    onAddAllToQueue = { tracks ->
                        if (tracks.isNotEmpty()) {
                            viewModel.addTracksToQueue(tracks)
                            showQueueMessage("${tracks.size} brani aggiunti alla coda")
                        }
                    }
                )

                LibraryTab.FAVORITES -> FavoritesTab(
                    favoriteTracks = sortedFavoriteTracks,
                    playlists = uiState.playlists,
                    currentPlayingTrackId = currentPlayingTrackId,
                    onTrackClick = { track -> viewModel.playTrack(sortedFavoriteTracks, track) },
                    onPlayAllClick = { tracks ->
                        if (tracks.isNotEmpty()) viewModel.playQueue(tracks)
                    },
                    onShufflePlayClick = { tracks ->
                        if (tracks.isNotEmpty()) viewModel.shufflePlay(tracks)
                    },
                    onToggleFavorite = { track -> viewModel.toggleFavorite(track) },
                    onAddToPlaylist = { playlistId, trackId ->
                        viewModel.addTrackToPlaylist(playlistId, trackId)
                    },
                    onAddToQueue = { track ->
                        viewModel.addTrackToQueue(track)
                        showQueueMessage("\"${track.title}\" aggiunto alla coda")
                    },
                    onPlayNext = { track ->
                        viewModel.playTrackNext(track)
                        showQueueMessage("\"${track.title}\" verrà riprodotto dopo")
                    },
                    onAddAllToQueue = { tracks ->
                        if (tracks.isNotEmpty()) {
                            viewModel.addTracksToQueue(tracks)
                            showQueueMessage("${tracks.size} brani aggiunti alla coda")
                        }
                    }
                )

                LibraryTab.PLAYLISTS -> PlaylistsTab(
                    playlists = sortedPlaylists,
                    selectedPlaylist = uiState.selectedPlaylist,
                    playlistTracks = uiState.playlistTracks,
                    allTracks = uiState.tracks,
                    currentPlayingTrackId = currentPlayingTrackId,
                    onPlaylistClick = { playlist -> viewModel.selectPlaylist(playlist) },
                    onBackClick = { viewModel.selectPlaylist(null) },
                    onCreatePlaylist = { name -> viewModel.createPlaylist(name) },
                    onRenamePlaylist = { playlistId, name ->
                        viewModel.renamePlaylist(playlistId, name)
                    },
                    onDeletePlaylist = { playlistId -> viewModel.deletePlaylist(playlistId) },
                    onTrackClick = { track -> viewModel.playTrack(uiState.playlistTracks, track) },
                    onPlayAllClick = { tracks ->
                        if (tracks.isNotEmpty()) viewModel.playQueue(tracks)
                    },
                    onShufflePlayClick = { tracks ->
                        if (tracks.isNotEmpty()) viewModel.shufflePlay(tracks)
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
                    },
                    onAddToQueue = { track ->
                        viewModel.addTrackToQueue(track)
                        showQueueMessage("\"${track.title}\" aggiunto alla coda")
                    },
                    onPlayNext = { track ->
                        viewModel.playTrackNext(track)
                        showQueueMessage("\"${track.title}\" verrà riprodotto dopo")
                    },
                    onAddAllToQueue = { tracks ->
                        if (tracks.isNotEmpty()) {
                            viewModel.addTracksToQueue(tracks)
                            showQueueMessage("${tracks.size} brani aggiunti alla coda")
                        }
                    }
                )
            }

            if (uiState.isLoading) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            }
        }
    }

    if (showFullPlayer) {
        PlayerBottomSheetHost(
            viewModel = viewModel,
            onDismiss = { showFullPlayer = false }
        )
    }

    if (showQueueSheet) {
        QueueBottomSheetHost(
            viewModel = viewModel,
            onDismiss = { showQueueSheet = false }
        )
    }
}

@Composable
private fun MiniPlayerHost(
    viewModel: LibraryViewModel,
    onClick: () -> Unit
) {
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    MiniPlayerBar(
        playbackState = playbackState,
        onTogglePlayPause = { viewModel.togglePlayPause() },
        onSkipNext = { viewModel.skipNext() },
        onSkipPrevious = { viewModel.skipPrevious() },
        onClick = onClick
    )
}

@Composable
private fun PlayerBottomSheetHost(
    viewModel: LibraryViewModel,
    onDismiss: () -> Unit
) {
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    if (playbackState.currentTrack == null) {
        LaunchedEffect(Unit) {
            onDismiss()
        }
        return
    }
    PlayerBottomSheet(
        playbackState = playbackState,
        onDismiss = onDismiss,
        onTogglePlayPause = { viewModel.togglePlayPause() },
        onSkipNext = { viewModel.skipNext() },
        onSkipPrevious = { viewModel.skipPrevious() },
        onSeekTo = { positionMs -> viewModel.seekTo(positionMs) },
        onToggleFavorite = { track -> viewModel.toggleFavorite(track) },
        onSetRepeatMode = { mode -> viewModel.setRepeatMode(mode) },
        onSetShuffleEnabled = { enabled -> viewModel.setShuffleEnabled(enabled) },
        onPlayQueueItem = { index -> viewModel.playQueueItemAt(index) },
        onRemoveQueueItem = { index -> viewModel.removeFromQueue(index) },
        onMoveQueueItem = { fromIndex, toIndex -> viewModel.moveQueueItem(fromIndex, toIndex) },
        onClearQueue = {
            viewModel.clearQueue()
            onDismiss()
        }
    )
}

@Composable
private fun QueueBottomSheetHost(
    viewModel: LibraryViewModel,
    onDismiss: () -> Unit
) {
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    QueueBottomSheet(
        playbackState = playbackState,
        onDismiss = onDismiss,
        onPlayQueueItem = { index -> viewModel.playQueueItemAt(index) },
        onRemoveQueueItem = { index -> viewModel.removeFromQueue(index) },
        onMoveQueueItem = { fromIndex, toIndex -> viewModel.moveQueueItem(fromIndex, toIndex) },
        onClearQueue = { viewModel.clearQueue() }
    )
}

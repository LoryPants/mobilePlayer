package com.lorypants.musicplayer.ui.screens

import android.content.Context
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.HideImage
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueuePlayNext
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.lorypants.musicplayer.domain.model.Playlist
import com.lorypants.musicplayer.domain.model.PlaylistId
import com.lorypants.musicplayer.domain.model.Track
import com.lorypants.musicplayer.domain.model.TrackId
import com.lorypants.musicplayer.ui.components.ArtworkImage
import java.io.File

fun getPlaylistCoverUri(playlist: Playlist, allTracks: List<Track>): String? {
    if (!playlist.customArtworkUri.isNullOrBlank()) {
        return playlist.customArtworkUri
    }
    val tracksById = allTracks.associateBy { it.id.value }
    return playlist.trackIds.firstNotNullOfOrNull { id ->
        tracksById[id.value]?.artworkUri?.takeIf { it.isNotBlank() }
    }
}

fun savePlaylistCustomCover(context: Context, playlistId: String, uri: Uri): String? {
    return try {
        val dir = File(context.filesDir, "playlist_art").apply { mkdirs() }
        val destFile = File(dir, "cover_${playlistId}.jpg")
        context.contentResolver.openInputStream(uri)?.use { input ->
            destFile.outputStream().use { output ->
                input.copyTo(output)
            }
        }
        destFile.toURI().toString()
    } catch (_: Exception) {
        uri.toString()
    }
}

@Composable
fun PlaylistsTab(
    playlists: List<Playlist>,
    selectedPlaylist: Playlist?,
    playlistTracks: List<Track>,
    allTracks: List<Track>,
    currentPlayingTrackId: TrackId?,
    onPlaylistClick: (Playlist) -> Unit,
    onBackClick: () -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onRenamePlaylist: (PlaylistId, String) -> Unit,
    onDeletePlaylist: (PlaylistId) -> Unit,
    onTrackClick: (Track) -> Unit,
    onPlayAllClick: (List<Track>) -> Unit,
    onShufflePlayClick: (List<Track>) -> Unit,
    onRemoveTrackFromPlaylist: (PlaylistId, TrackId) -> Unit,
    onAddTracksToPlaylist: (PlaylistId, List<TrackId>) -> Unit,
    onRemoveTracksFromPlaylist: (PlaylistId, List<TrackId>) -> Unit,
    onUpdatePlaylistArtwork: (PlaylistId, String?) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddAllToQueue: (List<Track>) -> Unit,
    modifier: Modifier = Modifier
) {
    var showCreateDialog by remember { mutableStateOf(false) }

    if (showCreateDialog) {
        CreatePlaylistDialog(
            onDismiss = { showCreateDialog = false },
            onConfirm = { name ->
                onCreatePlaylist(name)
                showCreateDialog = false
            }
        )
    }

    if (selectedPlaylist != null) {
        PlaylistDetailView(
            playlist = selectedPlaylist,
            tracks = playlistTracks,
            allTracks = allTracks,
            currentPlayingTrackId = currentPlayingTrackId,
            onBackClick = onBackClick,
            onTrackClick = onTrackClick,
            onPlayAllClick = { onPlayAllClick(playlistTracks) },
            onShufflePlayClick = { onShufflePlayClick(playlistTracks) },
            onRenamePlaylist = { newName -> onRenamePlaylist(selectedPlaylist.id, newName) },
            onDeletePlaylist = {
                onDeletePlaylist(selectedPlaylist.id)
                onBackClick()
            },
            onRemoveTrack = { trackId -> onRemoveTrackFromPlaylist(selectedPlaylist.id, trackId) },
            onAddTracks = { trackIds -> onAddTracksToPlaylist(selectedPlaylist.id, trackIds) },
            onRemoveTracks = { trackIds -> onRemoveTracksFromPlaylist(selectedPlaylist.id, trackIds) },
            onUpdateArtwork = { artworkUri -> onUpdatePlaylistArtwork(selectedPlaylist.id, artworkUri) },
            onAddToQueue = onAddToQueue,
            onPlayNext = onPlayNext,
            onAddAllToQueue = { onAddAllToQueue(playlistTracks) },
            modifier = modifier
        )
    } else {
        Scaffold(
            modifier = modifier.fillMaxSize(),
            floatingActionButton = {
                FloatingActionButton(onClick = { showCreateDialog = true }) {
                    Icon(imageVector = Icons.Default.Add, contentDescription = "Nuova playlist")
                }
            }
        ) { paddingValues ->
            if (playlists.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Nessuna playlist creata.\nTocca il pulsante + per crearne una.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                ) {
                    items(
                        items = playlists,
                        key = { it.id.value },
                        contentType = { "playlist" }
                    ) { playlist ->
                        val coverUri = remember(playlist.customArtworkUri, playlist.trackIds, allTracks) {
                            getPlaylistCoverUri(playlist, allTracks)
                        }
                        PlaylistListItem(
                            playlist = playlist,
                            artworkUri = coverUri,
                            onClick = { onPlaylistClick(playlist) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PlaylistListItem(
    playlist: Playlist,
    artworkUri: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ArtworkImage(
            artworkUri = artworkUri,
            size = 54.dp,
            contentDescription = playlist.name
        )

        Spacer(modifier = Modifier.width(16.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = playlist.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${playlist.trackIds.size} brani",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun PlaylistDetailView(
    playlist: Playlist,
    tracks: List<Track>,
    allTracks: List<Track>,
    currentPlayingTrackId: TrackId?,
    onBackClick: () -> Unit,
    onTrackClick: (Track) -> Unit,
    onPlayAllClick: () -> Unit,
    onShufflePlayClick: () -> Unit,
    onRenamePlaylist: (String) -> Unit,
    onDeletePlaylist: () -> Unit,
    onRemoveTrack: (TrackId) -> Unit,
    onAddTracks: (List<TrackId>) -> Unit,
    onRemoveTracks: (List<TrackId>) -> Unit,
    onUpdateArtwork: (String?) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddAllToQueue: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showRenameDialog by remember { mutableStateOf(false) }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }
    var showOptionsDropdown by remember { mutableStateOf(false) }
    var showAddTracksDialog by remember { mutableStateOf(false) }
    var showRemoveTracksDialog by remember { mutableStateOf(false) }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            val savedUri = savePlaylistCustomCover(context, playlist.id.value, uri)
            onUpdateArtwork(savedUri)
        }
    }

    val coverUri = remember(playlist.customArtworkUri, tracks, allTracks) {
        getPlaylistCoverUri(playlist, allTracks)
    }

    if (showAddTracksDialog) {
        AddTracksToPlaylistDialog(
            allTracks = allTracks,
            existingTrackIds = playlist.trackIds.map { it.value }.toSet(),
            onDismiss = { showAddTracksDialog = false },
            onConfirm = { selectedIds ->
                onAddTracks(selectedIds)
                showAddTracksDialog = false
            }
        )
    }

    if (showRemoveTracksDialog) {
        RemoveTracksFromPlaylistDialog(
            playlistTracks = tracks,
            onDismiss = { showRemoveTracksDialog = false },
            onConfirm = { selectedIds ->
                onRemoveTracks(selectedIds)
                showRemoveTracksDialog = false
            }
        )
    }

    if (showRenameDialog) {
        CreatePlaylistDialog(
            title = "Rinomina playlist",
            initialName = playlist.name,
            onDismiss = { showRenameDialog = false },
            onConfirm = { newName ->
                onRenamePlaylist(newName)
                showRenameDialog = false
            }
        )
    }

    if (showDeleteConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmDialog = false },
            title = { Text("Elimina playlist") },
            text = { Text("Sei sicuro di voler eliminare \"${playlist.name}\"?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirmDialog = false
                        onDeletePlaylist()
                    }
                ) {
                    Text("Elimina", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmDialog = false }) {
                    Text("Annulla")
                }
            }
        )
    }

    BackHandler(onBack = onBackClick)

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { imagePickerLauncher.launch("image/*") },
                contentAlignment = Alignment.BottomEnd
            ) {
                ArtworkImage(
                    artworkUri = coverUri,
                    size = 80.dp,
                    contentDescription = playlist.name
                )
                Surface(
                    modifier = Modifier.padding(4.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                    shadowElevation = 2.dp
                ) {
                    Icon(
                        imageVector = Icons.Default.CameraAlt,
                        contentDescription = "Cambia copertina",
                        modifier = Modifier
                            .size(20.dp)
                            .padding(3.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = playlist.name,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    Box {
                        IconButton(onClick = { showOptionsDropdown = true }) {
                            Icon(imageVector = Icons.Default.MoreVert, contentDescription = "Opzioni")
                        }
                        DropdownMenu(
                            expanded = showOptionsDropdown,
                            onDismissRequest = { showOptionsDropdown = false }
                        ) {
                            if (tracks.isNotEmpty()) {
                                DropdownMenuItem(
                                    text = { Text("Riproduci in ordine casuale") },
                                    leadingIcon = {
                                        Icon(Icons.Default.Shuffle, contentDescription = null)
                                    },
                                    onClick = {
                                        showOptionsDropdown = false
                                        onShufflePlayClick()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Aggiungi alla coda") },
                                    leadingIcon = {
                                        Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = null)
                                    },
                                    onClick = {
                                        showOptionsDropdown = false
                                        onAddAllToQueue()
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Cambia copertina") },
                                leadingIcon = { Icon(Icons.Default.CameraAlt, contentDescription = null) },
                                onClick = {
                                    showOptionsDropdown = false
                                    imagePickerLauncher.launch("image/*")
                                }
                            )
                            if (!playlist.customArtworkUri.isNullOrBlank()) {
                                DropdownMenuItem(
                                    text = { Text("Ripristina copertina predefinita") },
                                    leadingIcon = { Icon(Icons.Default.HideImage, contentDescription = null) },
                                    onClick = {
                                        showOptionsDropdown = false
                                        onUpdateArtwork(null)
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Rinomina") },
                                leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                                onClick = {
                                    showOptionsDropdown = false
                                    showRenameDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Elimina", color = MaterialTheme.colorScheme.error) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                },
                                onClick = {
                                    showOptionsDropdown = false
                                    showDeleteConfirmDialog = true
                                }
                            )
                        }
                    }
                }

                Text(
                    text = "${tracks.size} brani",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (tracks.isNotEmpty()) {
                        Button(
                            onClick = onPlayAllClick,
                            modifier = Modifier.height(36.dp)
                        ) {
                            Icon(imageVector = Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Riproduci")
                        }
                    }

                    IconButton(
                        onClick = onAddAllToQueue,
                        enabled = tracks.isNotEmpty(),
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.PlaylistAdd,
                            contentDescription = "Aggiungi playlist alla coda"
                        )
                    }

                    FilledTonalIconButton(
                        onClick = { showAddTracksDialog = true },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(imageVector = Icons.Default.Add, contentDescription = "Aggiungi brani")
                    }

                    FilledTonalIconButton(
                        onClick = { showRemoveTracksDialog = true },
                        enabled = tracks.isNotEmpty(),
                        modifier = Modifier.size(36.dp),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f),
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        )
                    ) {
                        Icon(imageVector = Icons.Default.Remove, contentDescription = "Rimuovi brani")
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (tracks.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Nessun brano in questa playlist.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    FilledTonalButton(onClick = { showAddTracksDialog = true }) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Aggiungi brani (+)")
                    }
                }
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(
                    items = tracks,
                    key = { it.id.value },
                    contentType = { "track" }
                ) { track ->
                    val isPlaying = track.id == currentPlayingTrackId
                    val subtitle = remember(track.artistName, track.albumTitle, track.durationMs) {
                        listOfNotNull(
                            track.artistName.takeIf { it.isNotBlank() && !it.equals("Artista sconosciuto", ignoreCase = true) && !it.equals("<unknown>", ignoreCase = true) },
                            track.albumTitle.takeIf { it.isNotBlank() && !it.equals("Album sconosciuto", ignoreCase = true) && !it.equals("<unknown>", ignoreCase = true) },
                            formatDurationMs(track.durationMs)
                        ).joinToString(" • ")
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                if (isPlaying) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                                } else {
                                    Color.Transparent
                                }
                            )
                            .clickable { onTrackClick(track) }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ArtworkImage(
                            artworkUri = track.artworkUri,
                            size = 46.dp,
                            isHighlighted = isPlaying,
                            contentDescription = track.title
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Box {
                            var showTrackMenu by remember { mutableStateOf(false) }
                            IconButton(onClick = { showTrackMenu = true }) {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = "Opzioni brano",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (showTrackMenu) {
                                DropdownMenu(
                                    expanded = showTrackMenu,
                                    onDismissRequest = { showTrackMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Aggiungi alla coda") },
                                        leadingIcon = {
                                            Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = null)
                                        },
                                        onClick = {
                                            onAddToQueue(track)
                                            showTrackMenu = false
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Riproduci dopo") },
                                        leadingIcon = {
                                            Icon(Icons.Default.QueuePlayNext, contentDescription = null)
                                        },
                                        onClick = {
                                            onPlayNext(track)
                                            showTrackMenu = false
                                        }
                                    )
                                    HorizontalDivider()
                                    DropdownMenuItem(
                                        text = { Text("Rimuovi dalla playlist", color = MaterialTheme.colorScheme.error) },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Default.Delete,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        },
                                        onClick = {
                                            onRemoveTrack(track.id)
                                            showTrackMenu = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AddTracksToPlaylistDialog(
    allTracks: List<Track>,
    existingTrackIds: Set<String>,
    onDismiss: () -> Unit,
    onConfirm: (List<TrackId>) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedIds by remember { mutableStateOf(setOf<TrackId>()) }

    val candidateTracks = remember(allTracks, existingTrackIds) {
        allTracks.sortedBy { if (existingTrackIds.contains(it.id.value)) 1 else 0 }
    }

    val filteredTracks = remember(candidateTracks, searchQuery) {
        if (searchQuery.isBlank()) {
            candidateTracks
        } else {
            candidateTracks.filter {
                it.title.contains(searchQuery, ignoreCase = true) ||
                    it.artistName.contains(searchQuery, ignoreCase = true)
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.85f),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                Text(
                    text = "Aggiungi brani alla playlist",
                    style = MaterialTheme.typography.titleLarge
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Cerca brano o artista...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Clear, contentDescription = "Cancella")
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${selectedIds.size} selezionati",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row {
                        TextButton(
                            onClick = {
                                val selectable = filteredTracks.filterNot { existingTrackIds.contains(it.id.value) }.map { it.id }
                                selectedIds = selectedIds + selectable
                            }
                        ) {
                            Text("Seleziona tutti")
                        }
                        TextButton(
                            onClick = { selectedIds = emptySet() },
                            enabled = selectedIds.isNotEmpty()
                        ) {
                            Text("Deseleziona")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                if (filteredTracks.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Nessun brano trovato.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(modifier = Modifier.weight(1f)) {
                        items(filteredTracks, key = { it.id.value }) { track ->
                            val isAlreadyInPlaylist = existingTrackIds.contains(track.id.value)
                            val isSelected = selectedIds.contains(track.id)

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !isAlreadyInPlaylist) {
                                        selectedIds = if (isSelected) {
                                            selectedIds - track.id
                                        } else {
                                            selectedIds + track.id
                                        }
                                    }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = isSelected || isAlreadyInPlaylist,
                                    enabled = !isAlreadyInPlaylist,
                                    onCheckedChange = { checked ->
                                        selectedIds = if (checked) {
                                            selectedIds + track.id
                                        } else {
                                            selectedIds - track.id
                                        }
                                    }
                                )
                                ArtworkImage(
                                    artworkUri = track.artworkUri,
                                    size = 40.dp,
                                    contentDescription = track.title
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = track.title,
                                        style = MaterialTheme.typography.bodyLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val subtitle = if (isAlreadyInPlaylist) {
                                        "Già nella playlist"
                                    } else {
                                        listOfNotNull(
                                            track.artistName.takeIf { it.isNotBlank() && !it.equals("Artista sconosciuto", ignoreCase = true) },
                                            formatDurationMs(track.durationMs)
                                        ).joinToString(" • ")
                                    }
                                    Text(
                                        text = subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isAlreadyInPlaylist) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Annulla")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onConfirm(selectedIds.toList()) },
                        enabled = selectedIds.isNotEmpty()
                    ) {
                        Text(if (selectedIds.isNotEmpty()) "Aggiungi (${selectedIds.size})" else "Aggiungi")
                    }
                }
            }
        }
    }
}

@Composable
fun RemoveTracksFromPlaylistDialog(
    playlistTracks: List<Track>,
    onDismiss: () -> Unit,
    onConfirm: (List<TrackId>) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedIds by remember { mutableStateOf(setOf<TrackId>()) }

    val filteredTracks = remember(playlistTracks, searchQuery) {
        if (searchQuery.isBlank()) {
            playlistTracks
        } else {
            playlistTracks.filter {
                it.title.contains(searchQuery, ignoreCase = true) ||
                    it.artistName.contains(searchQuery, ignoreCase = true)
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.85f),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                Text(
                    text = "Rimuovi brani dalla playlist",
                    style = MaterialTheme.typography.titleLarge
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Cerca brano da rimuovere...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Clear, contentDescription = "Cancella")
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${selectedIds.size} selezionati",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                    Row {
                        TextButton(
                            onClick = { selectedIds = filteredTracks.map { it.id }.toSet() }
                        ) {
                            Text("Seleziona tutti")
                        }
                        TextButton(
                            onClick = { selectedIds = emptySet() },
                            enabled = selectedIds.isNotEmpty()
                        ) {
                            Text("Deseleziona")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                if (filteredTracks.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Nessun brano trovato.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(modifier = Modifier.weight(1f)) {
                        items(filteredTracks, key = { it.id.value }) { track ->
                            val isSelected = selectedIds.contains(track.id)

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedIds = if (isSelected) {
                                            selectedIds - track.id
                                        } else {
                                            selectedIds + track.id
                                        }
                                    }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = isSelected,
                                    onCheckedChange = { checked ->
                                        selectedIds = if (checked) {
                                            selectedIds + track.id
                                        } else {
                                            selectedIds - track.id
                                        }
                                    }
                                )
                                ArtworkImage(
                                    artworkUri = track.artworkUri,
                                    size = 40.dp,
                                    contentDescription = track.title
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = track.title,
                                        style = MaterialTheme.typography.bodyLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val subtitle = listOfNotNull(
                                        track.artistName.takeIf { it.isNotBlank() && !it.equals("Artista sconosciuto", ignoreCase = true) },
                                        formatDurationMs(track.durationMs)
                                    ).joinToString(" • ")
                                    Text(
                                        text = subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Annulla")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onConfirm(selectedIds.toList()) },
                        enabled = selectedIds.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        )
                    ) {
                        Text(if (selectedIds.isNotEmpty()) "Rimuovi (${selectedIds.size})" else "Rimuovi")
                    }
                }
            }
        }
    }
}

@Composable
fun CreatePlaylistDialog(
    title: String = "Nuova playlist",
    initialName: String = "",
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nome playlist") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(
                onClick = { if (name.isNotBlank()) onConfirm(name.trim()) },
                enabled = name.isNotBlank()
            ) {
                Text("Salva")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annulla")
            }
        }
    )
}

package com.lorypants.musicplayer.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lorypants.musicplayer.domain.model.Album
import com.lorypants.musicplayer.domain.model.Playlist
import com.lorypants.musicplayer.domain.model.PlaylistId
import com.lorypants.musicplayer.domain.model.Track
import com.lorypants.musicplayer.domain.model.TrackId
import com.lorypants.musicplayer.ui.components.ArtworkImage

@Composable
fun AlbumsTab(
    albums: List<Album>,
    selectedAlbum: Album?,
    albumTracks: List<Track>,
    playlists: List<Playlist>,
    currentPlayingTrackId: TrackId?,
    hasLoadedCatalog: Boolean = true,
    onAlbumClick: (Album) -> Unit,
    onBackClick: () -> Unit,
    onTrackClick: (Track) -> Unit,
    onPlayAllClick: (List<Track>) -> Unit,
    onShufflePlayClick: (List<Track>) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onAddToPlaylist: (PlaylistId, TrackId) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddAllToQueue: (List<Track>) -> Unit,
    modifier: Modifier = Modifier
) {
    if (selectedAlbum != null) {
        AlbumDetailView(
            album = selectedAlbum,
            tracks = albumTracks,
            playlists = playlists,
            currentPlayingTrackId = currentPlayingTrackId,
            onBackClick = onBackClick,
            onTrackClick = onTrackClick,
            onPlayAllClick = { onPlayAllClick(albumTracks) },
            onShufflePlayClick = { onShufflePlayClick(albumTracks) },
            onToggleFavorite = onToggleFavorite,
            onAddToPlaylist = onAddToPlaylist,
            onAddToQueue = onAddToQueue,
            onPlayNext = onPlayNext,
            onAddAllToQueue = { onAddAllToQueue(albumTracks) },
            modifier = modifier
        )
    } else {
        if (albums.isEmpty()) {
            if (!hasLoadedCatalog) {
                Box(modifier = modifier.fillMaxSize())
            } else {
                Box(
                    modifier = modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Nessun album trovato.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(modifier = modifier.fillMaxSize()) {
                items(
                    items = albums,
                    key = { it.id.value },
                    contentType = { "album" }
                ) { album ->
                    AlbumListItem(
                        album = album,
                        onClick = { onAlbumClick(album) }
                    )
                }
            }
        }
    }
}

@Composable
fun AlbumListItem(
    album: Album,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val subtitle = remember(album.artistName, album.year, album.trackCount) {
        listOfNotNull(
            album.artistName.takeIf { it.isNotBlank() },
            album.year?.takeIf { it.isNotBlank() },
            "${album.trackCount} brani"
        ).joinToString(" • ")
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ArtworkImage(
            artworkUri = album.artworkUri,
            size = 52.dp,
            fallbackIcon = Icons.Default.Album,
            contentDescription = album.title
        )

        Spacer(modifier = Modifier.width(16.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = album.title,
                style = MaterialTheme.typography.titleMedium,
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
    }
}

@Composable
fun AlbumDetailView(
    album: Album,
    tracks: List<Track>,
    playlists: List<Playlist>,
    currentPlayingTrackId: TrackId?,
    onBackClick: () -> Unit,
    onTrackClick: (Track) -> Unit,
    onPlayAllClick: () -> Unit,
    onShufflePlayClick: () -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onAddToPlaylist: (PlaylistId, TrackId) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddAllToQueue: () -> Unit,
    modifier: Modifier = Modifier
) {
    androidx.activity.compose.BackHandler(onBack = onBackClick)

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ArtworkImage(
                artworkUri = album.artworkUri,
                size = 64.dp,
                fallbackIcon = Icons.Default.Album,
                contentDescription = album.title
            )

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = album.title,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val sub = listOfNotNull(
                    album.artistName.takeIf { it.isNotBlank() },
                    album.year?.takeIf { it.isNotBlank() },
                    "${tracks.size} brani"
                ).joinToString(" • ")

                Text(
                    text = sub,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (tracks.isNotEmpty()) {
                IconButton(onClick = onAddAllToQueue) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.PlaylistAdd,
                        contentDescription = "Aggiungi alla coda"
                    )
                }
                IconButton(onClick = onShufflePlayClick) {
                    Icon(
                        imageVector = Icons.Default.Shuffle,
                        contentDescription = "Riproduci in ordine casuale"
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                FilledIconButton(
                    onClick = onPlayAllClick,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = "Riproduci"
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(
                items = tracks,
                key = { it.id.value },
                contentType = { "track" }
            ) { track ->
                TrackListItem(
                    track = track,
                    playlists = playlists,
                    isPlaying = track.id == currentPlayingTrackId,
                    onClick = { onTrackClick(track) },
                    onToggleFavorite = { onToggleFavorite(track) },
                    onAddToPlaylist = { playlistId -> onAddToPlaylist(playlistId, track.id) },
                    onAddToQueue = { onAddToQueue(track) },
                    onPlayNext = { onPlayNext(track) }
                )
            }
        }
    }
}

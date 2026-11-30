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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Person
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
import com.lorypants.musicplayer.domain.model.Artist
import com.lorypants.musicplayer.domain.model.Playlist
import com.lorypants.musicplayer.domain.model.PlaylistId
import com.lorypants.musicplayer.domain.model.Track
import com.lorypants.musicplayer.domain.model.TrackId
import com.lorypants.musicplayer.ui.components.ArtworkImage

@Composable
fun ArtistsTab(
    artists: List<Artist>,
    selectedArtist: Artist?,
    artistTracks: List<Track>,
    playlists: List<Playlist>,
    currentPlayingTrackId: TrackId?,
    showArtistFavoriteCount: Boolean = false,
    hasLoadedCatalog: Boolean = true,
    onArtistClick: (Artist) -> Unit,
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
    if (selectedArtist != null) {
        ArtistDetailView(
            artist = selectedArtist,
            tracks = artistTracks,
            playlists = playlists,
            currentPlayingTrackId = currentPlayingTrackId,
            onBackClick = onBackClick,
            onTrackClick = onTrackClick,
            onPlayAllClick = { onPlayAllClick(artistTracks) },
            onShufflePlayClick = { onShufflePlayClick(artistTracks) },
            onToggleFavorite = onToggleFavorite,
            onAddToPlaylist = onAddToPlaylist,
            onAddToQueue = onAddToQueue,
            onPlayNext = onPlayNext,
            onAddAllToQueue = { onAddAllToQueue(artistTracks) },
            modifier = modifier
        )
    } else {
        if (artists.isEmpty()) {
            if (!hasLoadedCatalog) {
                Box(modifier = modifier.fillMaxSize())
            } else {
                Box(
                    modifier = modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Nessun artista trovato.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(modifier = modifier.fillMaxSize()) {
                items(
                    items = artists,
                    key = { it.id.value },
                    contentType = { "artist" }
                ) { artist ->
                    ArtistListItem(
                        artist = artist,
                        showFavoriteCount = showArtistFavoriteCount,
                        onClick = { onArtistClick(artist) }
                    )
                }
            }
        }
    }
}

@Composable
fun ArtistListItem(
    artist: Artist,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showFavoriteCount: Boolean = false
) {
    val subtitle = remember(showFavoriteCount, artist.trackCount, artist.favoriteTrackCount) {
        if (showFavoriteCount || artist.favoriteTrackCount > 0) {
            "${artist.trackCount} brani • ${artist.favoriteTrackCount} preferiti"
        } else {
            "${artist.trackCount} brani"
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ArtworkImage(
            artworkUri = artist.artworkUri,
            size = 52.dp,
            shape = CircleShape,
            fallbackIcon = Icons.Default.Person,
            contentDescription = artist.name
        )

        Spacer(modifier = Modifier.width(16.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = artist.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun ArtistDetailView(
    artist: Artist,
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
                artworkUri = artist.artworkUri,
                size = 64.dp,
                shape = CircleShape,
                fallbackIcon = Icons.Default.Person,
                contentDescription = artist.name
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = artist.name,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${tracks.size} brani",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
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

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
    onArtistClick: (Artist) -> Unit,
    onBackClick: () -> Unit,
    onTrackClick: (Track) -> Unit,
    onPlayAllClick: (List<Track>) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onAddToPlaylist: (PlaylistId, TrackId) -> Unit,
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
            onToggleFavorite = onToggleFavorite,
            onAddToPlaylist = onAddToPlaylist,
            modifier = modifier
        )
    } else {
        if (artists.isEmpty()) {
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
        } else {
            LazyColumn(modifier = modifier.fillMaxSize()) {
                items(artists, key = { it.id.value }) { artist ->
                    ArtistListItem(
                        artist = artist,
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
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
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
                    text = "${artist.trackCount} brani",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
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
    onToggleFavorite: (Track) -> Unit,
    onAddToPlaylist: (PlaylistId, TrackId) -> Unit,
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
                Button(
                    onClick = onPlayAllClick,
                    modifier = Modifier.padding(start = 8.dp)
                ) {
                    Icon(imageVector = Icons.Default.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Riproduci")
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(tracks, key = { it.id.value }) { track ->
                TrackListItem(
                    track = track,
                    playlists = playlists,
                    isPlaying = track.id == currentPlayingTrackId,
                    onClick = { onTrackClick(track) },
                    onToggleFavorite = { onToggleFavorite(track) },
                    onAddToPlaylist = { playlistId -> onAddToPlaylist(playlistId, track.id) }
                )
            }
        }
    }
}

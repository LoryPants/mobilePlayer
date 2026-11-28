package com.lorypants.musicplayer.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.lorypants.musicplayer.domain.model.Playlist
import com.lorypants.musicplayer.domain.model.PlaylistId
import com.lorypants.musicplayer.domain.model.Track
import com.lorypants.musicplayer.domain.model.TrackId

@Composable
fun FavoritesTab(
    favoriteTracks: List<Track>,
    playlists: List<Playlist>,
    currentPlayingTrackId: TrackId?,
    onTrackClick: (Track) -> Unit,
    onPlayAllClick: (List<Track>) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onAddToPlaylist: (PlaylistId, TrackId) -> Unit,
    modifier: Modifier = Modifier
) {
    if (favoriteTracks.isEmpty()) {
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Nessun brano nei preferiti.\nTocca l'icona del cuore accanto a un brano per aggiungerlo.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    } else {
        Column(modifier = modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${favoriteTracks.size} brani preferiti",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                Button(onClick = { onPlayAllClick(favoriteTracks) }) {
                    Icon(imageVector = Icons.Default.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Riproduci tutti")
                }
            }

            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(favoriteTracks, key = { it.id.value }) { track ->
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
}

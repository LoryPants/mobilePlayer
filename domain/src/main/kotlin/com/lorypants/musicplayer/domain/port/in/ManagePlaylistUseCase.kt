package com.lorypants.musicplayer.domain.port.`in`

import com.lorypants.musicplayer.domain.model.PlaylistId
import com.lorypants.musicplayer.domain.model.TrackId

interface ManagePlaylistUseCase {
    suspend fun createPlaylist(name: String): Result<PlaylistId>
    suspend fun renamePlaylist(playlistId: PlaylistId, newName: String): Result<Unit>
    suspend fun deletePlaylist(playlistId: PlaylistId): Result<Unit>
    suspend fun addTrackToPlaylist(playlistId: PlaylistId, trackId: TrackId): Result<Unit>
    suspend fun addTracksToPlaylist(playlistId: PlaylistId, trackIds: List<TrackId>): Result<Unit>
    suspend fun removeTrackFromPlaylist(playlistId: PlaylistId, trackId: TrackId): Result<Unit>
    suspend fun removeTracksFromPlaylist(playlistId: PlaylistId, trackIds: List<TrackId>): Result<Unit>
    suspend fun updatePlaylistArtwork(playlistId: PlaylistId, customArtworkUri: String?): Result<Unit>
    suspend fun reorderPlaylistTracks(playlistId: PlaylistId, orderedTrackIds: List<TrackId>): Result<Unit>
}

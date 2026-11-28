package com.lorypants.musicplayer.domain.usecase

import com.lorypants.musicplayer.domain.model.PlaylistId
import com.lorypants.musicplayer.domain.model.TrackId
import com.lorypants.musicplayer.domain.port.`in`.ManagePlaylistUseCase
import com.lorypants.musicplayer.domain.port.out.LibraryPreferencesPort

class ManagePlaylistUseCaseImpl(
    private val preferencesPort: LibraryPreferencesPort
) : ManagePlaylistUseCase {
    override suspend fun createPlaylist(name: String): Result<PlaylistId> {
        return preferencesPort.createPlaylist(name)
    }

    override suspend fun renamePlaylist(playlistId: PlaylistId, newName: String): Result<Unit> {
        return preferencesPort.renamePlaylist(playlistId, newName)
    }

    override suspend fun deletePlaylist(playlistId: PlaylistId): Result<Unit> {
        return preferencesPort.deletePlaylist(playlistId)
    }

    override suspend fun addTrackToPlaylist(playlistId: PlaylistId, trackId: TrackId): Result<Unit> {
        return preferencesPort.addTrackToPlaylist(playlistId, trackId)
    }

    override suspend fun addTracksToPlaylist(playlistId: PlaylistId, trackIds: List<TrackId>): Result<Unit> {
        return preferencesPort.addTracksToPlaylist(playlistId, trackIds)
    }

    override suspend fun removeTrackFromPlaylist(playlistId: PlaylistId, trackId: TrackId): Result<Unit> {
        return preferencesPort.removeTrackFromPlaylist(playlistId, trackId)
    }

    override suspend fun removeTracksFromPlaylist(playlistId: PlaylistId, trackIds: List<TrackId>): Result<Unit> {
        return preferencesPort.removeTracksFromPlaylist(playlistId, trackIds)
    }

    override suspend fun updatePlaylistArtwork(playlistId: PlaylistId, customArtworkUri: String?): Result<Unit> {
        return preferencesPort.updatePlaylistArtwork(playlistId, customArtworkUri)
    }

    override suspend fun reorderPlaylistTracks(playlistId: PlaylistId, orderedTrackIds: List<TrackId>): Result<Unit> {
        return preferencesPort.reorderPlaylistTracks(playlistId, orderedTrackIds)
    }
}

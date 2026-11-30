package com.lorypants.musicplayer.data.repository

import com.lorypants.musicplayer.data.local.db.FavoriteTrackEntity
import com.lorypants.musicplayer.data.local.db.LibraryDao
import com.lorypants.musicplayer.data.local.db.PlaylistEntity
import com.lorypants.musicplayer.data.local.prefs.FolderPreferences
import com.lorypants.musicplayer.data.mapper.toDomain
import com.lorypants.musicplayer.domain.model.Playlist
import com.lorypants.musicplayer.domain.model.PlaylistFolderScope
import com.lorypants.musicplayer.domain.model.PlaylistId
import com.lorypants.musicplayer.domain.model.Track
import com.lorypants.musicplayer.domain.model.TrackId
import com.lorypants.musicplayer.domain.port.out.LibraryPreferencesPort
import com.lorypants.musicplayer.domain.port.out.MusicCatalogPort
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.util.UUID

class LibraryPreferencesRepositoryImpl(
    private val libraryDao: LibraryDao,
    private val musicCatalogPort: MusicCatalogPort,
    private val folderPreferences: FolderPreferences
) : LibraryPreferencesPort {

    override fun observeFavoriteTracks(): Flow<List<Track>> {
        return musicCatalogPort.observeTracks().map { tracks ->
            tracks.filter { it.isFavorite }
        }
    }

    override suspend fun setFavorite(trackId: TrackId, isFavorite: Boolean): Result<Unit> = runCatching {
        if (isFavorite) {
            libraryDao.insertFavorite(FavoriteTrackEntity(trackId = trackId.value))
        } else {
            libraryDao.deleteFavorite(trackId = trackId.value)
        }
    }

    override fun observePlaylists(): Flow<List<Playlist>> {
        return combine(
            libraryDao.observePlaylists(),
            libraryDao.observeAllPlaylistTracks(),
            musicCatalogPort.observeSelectedFolder()
        ) { playlists, crossRefs, selectedFolderUri ->
            val grouped = crossRefs.groupBy { it.playlistId }
            playlists
                .filter { PlaylistFolderScope.belongsToFolder(it.folderUri, selectedFolderUri) }
                .map { entity ->
                    val trackIds = grouped[entity.playlistId]
                        ?.sortedBy { it.position }
                        ?.map { TrackId(it.trackId) }
                        ?: emptyList()
                    entity.toDomain(trackIds)
                }
        }
    }

    override fun observePlaylist(playlistId: PlaylistId): Flow<Playlist?> {
        return combine(
            libraryDao.observePlaylist(playlistId.value),
            libraryDao.observePlaylistTracks(playlistId.value),
            musicCatalogPort.observeSelectedFolder()
        ) { entity, crossRefs, selectedFolderUri ->
            entity
                ?.takeIf { PlaylistFolderScope.belongsToFolder(it.folderUri, selectedFolderUri) }
                ?.let {
                    val trackIds = crossRefs.sortedBy { ref -> ref.position }.map { ref -> TrackId(ref.trackId) }
                    it.toDomain(trackIds)
                }
        }
    }

    override suspend fun createPlaylist(name: String): Result<PlaylistId> = runCatching {
        val id = UUID.randomUUID().toString()
        val entity = PlaylistEntity(
            playlistId = id,
            name = name.trim(),
            folderUri = PlaylistFolderScope.normalizeFolderUri(folderPreferences.getSelectedFolderUri())
        )
        libraryDao.insertPlaylist(entity)
        PlaylistId(id)
    }

    override suspend fun renamePlaylist(playlistId: PlaylistId, newName: String): Result<Unit> = runCatching {
        libraryDao.updatePlaylistName(playlistId.value, newName.trim())
    }

    override suspend fun deletePlaylist(playlistId: PlaylistId): Result<Unit> = runCatching {
        libraryDao.deletePlaylistWithTracks(playlistId.value)
    }

    override suspend fun addTrackToPlaylist(playlistId: PlaylistId, trackId: TrackId): Result<Unit> = runCatching {
        libraryDao.addTrackToPlaylist(playlistId.value, trackId.value)
    }

    override suspend fun addTracksToPlaylist(
        playlistId: PlaylistId,
        trackIds: List<TrackId>
    ): Result<Unit> = runCatching {
        libraryDao.addTracksToPlaylist(playlistId.value, trackIds.map { it.value })
    }

    override suspend fun removeTrackFromPlaylist(playlistId: PlaylistId, trackId: TrackId): Result<Unit> = runCatching {
        libraryDao.removeTrackFromPlaylist(playlistId.value, trackId.value)
    }

    override suspend fun removeTracksFromPlaylist(
        playlistId: PlaylistId,
        trackIds: List<TrackId>
    ): Result<Unit> = runCatching {
        libraryDao.removeTracksFromPlaylist(playlistId.value, trackIds.map { it.value })
    }

    override suspend fun updatePlaylistArtwork(
        playlistId: PlaylistId,
        customArtworkUri: String?
    ): Result<Unit> = runCatching {
        libraryDao.updatePlaylistArtwork(playlistId.value, customArtworkUri)
    }

    override suspend fun reorderPlaylistTracks(
        playlistId: PlaylistId,
        orderedTrackIds: List<TrackId>
    ): Result<Unit> = runCatching {
        libraryDao.reorderPlaylistTracks(playlistId.value, orderedTrackIds.map { it.value })
    }
}

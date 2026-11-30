package com.lorypants.musicplayer.domain.port.out

import com.lorypants.musicplayer.domain.model.Album
import com.lorypants.musicplayer.domain.model.AlbumId
import com.lorypants.musicplayer.domain.model.Artist
import com.lorypants.musicplayer.domain.model.ArtistId
import com.lorypants.musicplayer.domain.model.Track
import kotlinx.coroutines.flow.Flow

interface MusicCatalogPort {
    fun observeTracks(): Flow<List<Track>>
    fun observeAlbums(): Flow<List<Album>>
    fun observeArtists(): Flow<List<Artist>>
    fun observeTracksByAlbum(albumId: AlbumId): Flow<List<Track>>
    fun observeTracksByArtist(artistId: ArtistId): Flow<List<Track>>
    fun observeSelectedFolder(): Flow<String?>
    suspend fun hasCachedTracks(): Boolean
    suspend fun setSelectedFolder(folderUri: String?): Result<Unit>
    suspend fun refreshLocalLibrary(forceMetadataRefresh: Boolean = false): Result<Unit>
    suspend fun syncIfFolderChanged(): Result<Boolean>
}

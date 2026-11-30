package com.lorypants.musicplayer.data.local.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface LibraryDao {

    @Query("SELECT trackId FROM favorite_tracks ORDER BY addedAt DESC")
    fun observeFavoriteTrackIds(): Flow<List<String>>

    @Query("SELECT * FROM cached_tracks ORDER BY title ASC")
    fun observeCachedTracks(): Flow<List<CachedTrackEntity>>

    @Query("SELECT * FROM cached_tracks")
    suspend fun getAllCachedTracks(): List<CachedTrackEntity>

    @Query("SELECT COUNT(*) FROM cached_tracks")
    suspend fun getCachedTrackCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCachedTracks(tracks: List<CachedTrackEntity>)

    @Query("DELETE FROM cached_tracks")
    suspend fun clearCachedTracks()

    @Transaction
    suspend fun updateCachedTracks(tracks: List<CachedTrackEntity>) {
        clearCachedTracks()
        insertCachedTracks(tracks)
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFavorite(entity: FavoriteTrackEntity)

    @Query("DELETE FROM favorite_tracks WHERE trackId = :trackId")
    suspend fun deleteFavorite(trackId: String)

    @Query("SELECT EXISTS(SELECT 1 FROM favorite_tracks WHERE trackId = :trackId)")
    suspend fun isFavorite(trackId: String): Boolean

    @Query("SELECT * FROM playlists ORDER BY createdAt ASC")
    fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlists WHERE playlistId = :playlistId")
    fun observePlaylist(playlistId: String): Flow<PlaylistEntity?>

    @Query("SELECT * FROM playlist_tracks ORDER BY position ASC")
    fun observeAllPlaylistTracks(): Flow<List<PlaylistTrackCrossRef>>

    @Query("SELECT * FROM playlist_tracks WHERE playlistId = :playlistId ORDER BY position ASC")
    fun observePlaylistTracks(playlistId: String): Flow<List<PlaylistTrackCrossRef>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(entity: PlaylistEntity)

    @Query("UPDATE playlists SET name = :newName WHERE playlistId = :playlistId")
    suspend fun updatePlaylistName(playlistId: String, newName: String)

    @Query("DELETE FROM playlists WHERE playlistId = :playlistId")
    suspend fun deletePlaylist(playlistId: String)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun deletePlaylistTracks(playlistId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylistTrack(ref: PlaylistTrackCrossRef)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylistTracks(refs: List<PlaylistTrackCrossRef>)

    @Query("UPDATE playlists SET customArtworkUri = :customArtworkUri WHERE playlistId = :playlistId")
    suspend fun updatePlaylistArtwork(playlistId: String, customArtworkUri: String?)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId AND trackId = :trackId")
    suspend fun removeTrackFromPlaylist(playlistId: String, trackId: String)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId AND trackId IN (:trackIds)")
    suspend fun removeTracksFromPlaylist(playlistId: String, trackIds: List<String>)

    @Query("SELECT MAX(position) FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun getMaxPosition(playlistId: String): Int?

    @Transaction
    suspend fun addTrackToPlaylist(playlistId: String, trackId: String) {
        val maxPos = getMaxPosition(playlistId) ?: -1
        insertPlaylistTrack(PlaylistTrackCrossRef(playlistId, trackId, maxPos + 1))
    }

    @Transaction
    suspend fun addTracksToPlaylist(playlistId: String, trackIds: List<String>) {
        var maxPos = getMaxPosition(playlistId) ?: -1
        val refs = trackIds.map { trackId ->
            maxPos++
            PlaylistTrackCrossRef(playlistId, trackId, maxPos)
        }
        insertPlaylistTracks(refs)
    }

    @Transaction
    suspend fun reorderPlaylistTracks(playlistId: String, orderedTrackIds: List<String>) {
        deletePlaylistTracks(playlistId)
        val refs = orderedTrackIds.mapIndexed { index, trackId ->
            PlaylistTrackCrossRef(playlistId = playlistId, trackId = trackId, position = index)
        }
        insertPlaylistTracks(refs)
    }

    @Transaction
    suspend fun deletePlaylistWithTracks(playlistId: String) {
        deletePlaylistTracks(playlistId)
        deletePlaylist(playlistId)
    }
}

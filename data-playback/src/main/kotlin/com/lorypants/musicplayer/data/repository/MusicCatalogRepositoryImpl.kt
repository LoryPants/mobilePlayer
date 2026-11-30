package com.lorypants.musicplayer.data.repository

import android.net.Uri
import com.lorypants.musicplayer.data.local.db.LibraryDao
import com.lorypants.musicplayer.data.local.prefs.FolderPreferences
import com.lorypants.musicplayer.data.local.scanner.LocalMp3Scanner
import com.lorypants.musicplayer.data.mapper.toDomain
import com.lorypants.musicplayer.data.mapper.toEntity
import com.lorypants.musicplayer.data.mapper.toRawScannedTrack
import com.lorypants.musicplayer.domain.model.Album
import com.lorypants.musicplayer.domain.model.AlbumId
import com.lorypants.musicplayer.domain.model.Artist
import com.lorypants.musicplayer.domain.model.ArtistId
import com.lorypants.musicplayer.domain.model.Track
import com.lorypants.musicplayer.domain.port.out.MusicCatalogPort
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

class MusicCatalogRepositoryImpl(
    private val scanner: LocalMp3Scanner,
    private val libraryDao: LibraryDao,
    private val folderPreferences: FolderPreferences
) : MusicCatalogPort {

    private val selectedFolderFlow = MutableStateFlow(folderPreferences.getSelectedFolderUri())

    override fun observeTracks(): Flow<List<Track>> {
        return combine(
            libraryDao.observeCachedTracks(),
            libraryDao.observeFavoriteTrackIds()
        ) { cachedEntities, favIds ->
            val favSet = favIds.toSet()
            cachedEntities.map { entity ->
                entity.toRawScannedTrack().toDomain(isFavorite = favSet.contains(entity.id))
            }
        }
    }

    private fun isUnknownAlbum(title: String): Boolean {
        val clean = title.trim().lowercase()
        return clean.isBlank() ||
            clean == "album sconosciuto" ||
            clean == "unknown album" ||
            clean == "unknown" ||
            clean == "<unknown>"
    }

    private fun isUnknownArtist(name: String): Boolean {
        val clean = name.trim().lowercase()
        return clean.isBlank() ||
            clean == "artista sconosciuto" ||
            clean == "unknown artist" ||
            clean == "unknown" ||
            clean == "<unknown>"
    }

    override fun observeAlbums(): Flow<List<Album>> = observeTracks().map { tracks ->
        tracks.groupBy { it.albumId }
            .map { (albumId, albumTracks) ->
                val firstWithArtwork = albumTracks.firstOrNull { !it.artworkUri.isNullOrBlank() }
                Album(
                    id = albumId,
                    title = albumTracks.first().albumTitle,
                    artistName = albumTracks.first().artistName,
                    trackCount = albumTracks.size,
                    artworkUri = firstWithArtwork?.artworkUri,
                    year = albumTracks.mapNotNull { it.year }.firstOrNull()
                )
            }
            .filterNot { isUnknownAlbum(it.title) }
            .sortedBy { it.title.lowercase() }
    }

    private fun chooseBetterArtistName(current: String, candidate: String): String {
        if (current.isBlank()) return candidate
        if (candidate.isBlank()) return current
        // Prefer mixed-case/title-case over ALL UPPERCASE (e.g. "Coez" over "COEZ")
        val currentIsUpper = current.length > 3 && current == current.uppercase()
        val candidateIsUpper = candidate.length > 3 && candidate == candidate.uppercase()
        if (currentIsUpper && !candidateIsUpper) return candidate
        return current
    }

    override fun observeArtists(): Flow<List<Artist>> = observeTracks().map { tracks ->
        val artistMap = mutableMapOf<ArtistId, Pair<String, MutableList<Track>>>()

        for (track in tracks) {
            val names = track.artistNames.ifEmpty { listOf(track.artistName) }
            val ids = track.artistIds.ifEmpty { listOf(track.artistId) }

            for (i in ids.indices) {
                val rawId = ids[i]
                val normalizedId = ArtistId(rawId.value.trim().lowercase())
                val aName = names.getOrNull(i)?.ifBlank { null } ?: rawId.value

                if (isUnknownArtist(normalizedId.value) || isUnknownArtist(aName)) {
                    continue
                }

                val existing = artistMap[normalizedId]
                if (existing == null) {
                    artistMap[normalizedId] = aName to mutableListOf(track)
                } else {
                    val betterName = chooseBetterArtistName(existing.first, aName)
                    if (existing.second.none { it.id == track.id }) {
                        existing.second.add(track)
                    }
                    artistMap[normalizedId] = betterName to existing.second
                }
            }
        }

        artistMap.map { (artistId, pair) ->
            val (artistName, artistTracks) = pair
            val firstWithArtwork = artistTracks.firstOrNull { !it.artworkUri.isNullOrBlank() }
            Artist(
                id = artistId,
                name = artistName,
                trackCount = artistTracks.size,
                favoriteTrackCount = artistTracks.count { it.isFavorite },
                artworkUri = firstWithArtwork?.artworkUri
            )
        }
        .filterNot { isUnknownArtist(it.name) || isUnknownArtist(it.id.value) }
        .sortedBy { it.name.lowercase() }
    }

    override fun observeTracksByAlbum(albumId: AlbumId): Flow<List<Track>> = observeTracks().map { tracks ->
        tracks.filter { it.albumId == albumId }
    }

    override fun observeTracksByArtist(artistId: ArtistId): Flow<List<Track>> = observeTracks().map { tracks ->
        tracks.filter {
            it.artistIds.any { id -> id.value.equals(artistId.value, ignoreCase = true) } ||
            it.artistId.value.equals(artistId.value, ignoreCase = true)
        }
    }

    override fun observeSelectedFolder(): Flow<String?> = selectedFolderFlow

    override suspend fun hasCachedTracks(): Boolean = libraryDao.getCachedTrackCount() > 0

    override suspend fun setSelectedFolder(folderUri: String?): Result<Unit> = runCatching {
        folderPreferences.setSelectedFolderUri(folderUri)
        selectedFolderFlow.value = folderUri
        refreshLocalLibrary(forceMetadataRefresh = true).getOrThrow()
    }

    override suspend fun refreshLocalLibrary(forceMetadataRefresh: Boolean): Result<Unit> = runCatching {
        val folderUriStr = folderPreferences.getSelectedFolderUri()
        val cachedMap = if (forceMetadataRefresh) {
            emptyMap()
        } else {
            libraryDao.getAllCachedTracks().associateBy({ it.id }, { it.toRawScannedTrack() })
        }
        val scanned = if (!folderUriStr.isNullOrBlank()) {
            scanner.scanFolder(Uri.parse(folderUriStr), cachedMap)
        } else {
            scanner.scanMp3Files(cachedMap)
        }
        libraryDao.updateCachedTracks(scanned.map { it.toEntity() })
        scanner.pruneUnusedCoverArt(scanned.mapNotNull { it.artworkUri }.toSet())
    }

    override suspend fun syncIfFolderChanged(): Result<Boolean> = runCatching {
        val folderUriStr = folderPreferences.getSelectedFolderUri()
        val cachedIds = libraryDao.getAllCachedTracks().map { it.id }.toSet()
        val actualIds = if (!folderUriStr.isNullOrBlank()) {
            scanner.listFolderMp3Ids(Uri.parse(folderUriStr))
        } else {
            scanner.listMediaStoreMp3Ids()
        } ?: return@runCatching false

        if (actualIds != cachedIds) {
            refreshLocalLibrary(forceMetadataRefresh = false).getOrThrow()
            true
        } else {
            false
        }
    }
}

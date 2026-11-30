package com.lorypants.musicplayer.data.mapper

import com.lorypants.musicplayer.data.local.db.CachedTrackEntity
import com.lorypants.musicplayer.data.local.db.PlaylistEntity
import com.lorypants.musicplayer.data.local.scanner.RawScannedTrack
import com.lorypants.musicplayer.domain.model.AlbumAggregator
import com.lorypants.musicplayer.domain.model.AlbumId
import com.lorypants.musicplayer.domain.model.ArtistId
import com.lorypants.musicplayer.domain.model.Playlist
import com.lorypants.musicplayer.domain.model.PlaylistId
import com.lorypants.musicplayer.domain.model.Track
import com.lorypants.musicplayer.domain.model.TrackId

fun CachedTrackEntity.toRawScannedTrack(): RawScannedTrack {
    val artists = if (individualArtists.isBlank()) {
        emptyList()
    } else {
        individualArtists.split("\n").filter { it.isNotBlank() }
    }
    return RawScannedTrack(
        id = id,
        title = title,
        artistName = artistName,
        albumTitle = albumTitle,
        durationMs = durationMs,
        contentUri = contentUri,
        artworkUri = artworkUri,
        year = year,
        trackNumber = trackNumber,
        relativePath = relativePath,
        individualArtists = artists
    )
}

fun RawScannedTrack.toEntity(): CachedTrackEntity {
    return CachedTrackEntity(
        id = id,
        title = title,
        artistName = artistName,
        albumTitle = albumTitle,
        durationMs = durationMs,
        contentUri = contentUri,
        artworkUri = artworkUri,
        year = year,
        trackNumber = trackNumber,
        relativePath = relativePath,
        individualArtists = individualArtists.joinToString("\n")
    )
}

fun RawScannedTrack.toDomain(isFavorite: Boolean = false): Track {
    val parsedArtists = if (individualArtists.isNotEmpty()) {
        individualArtists
    } else {
        listOf(artistName)
    }
    val allArtistIds = parsedArtists.map { ArtistId(it.trim().lowercase()) }
    val displayArtist = if (parsedArtists.isNotEmpty()) {
        parsedArtists.joinToString(", ")
    } else {
        artistName
    }

    val primaryArtistKey = allArtistIds.firstOrNull()?.value ?: artistName.trim().lowercase()
    val albumKey = AlbumAggregator.normalizeAlbumKey(albumTitle)

    return Track(
        id = TrackId(id),
        title = title,
        artistId = allArtistIds.firstOrNull() ?: ArtistId(primaryArtistKey),
        artistName = displayArtist,
        albumId = AlbumId(albumKey),
        albumTitle = albumTitle,
        durationMs = durationMs,
        sourceRef = contentUri,
        artworkUri = artworkUri,
        year = year,
        trackNumber = trackNumber,
        isFavorite = isFavorite,
        artistIds = allArtistIds,
        artistNames = parsedArtists
    )
}

fun PlaylistEntity.toDomain(trackIds: List<TrackId>): Playlist {
    return Playlist(
        id = PlaylistId(playlistId),
        name = name,
        trackIds = trackIds,
        customArtworkUri = customArtworkUri
    )
}

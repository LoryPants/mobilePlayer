package com.lorypants.musicplayer.domain.model

data class Track(
    val id: TrackId,
    val title: String,
    val artistId: ArtistId,
    val artistName: String,
    val albumId: AlbumId,
    val albumTitle: String,
    val durationMs: Long,
    val sourceRef: String,
    val artworkUri: String? = null,
    val year: String? = null,
    val trackNumber: Int? = null,
    val isFavorite: Boolean = false,
    val artistIds: List<ArtistId> = listOf(artistId),
    val artistNames: List<String> = listOf(artistName)
)

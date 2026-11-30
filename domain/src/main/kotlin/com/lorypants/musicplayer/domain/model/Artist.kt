package com.lorypants.musicplayer.domain.model

data class Artist(
    val id: ArtistId,
    val name: String,
    val trackCount: Int,
    val favoriteTrackCount: Int = 0,
    val artworkUri: String? = null
)

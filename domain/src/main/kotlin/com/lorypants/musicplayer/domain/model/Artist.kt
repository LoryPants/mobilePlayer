package com.lorypants.musicplayer.domain.model

data class Artist(
    val id: ArtistId,
    val name: String,
    val trackCount: Int,
    val artworkUri: String? = null
)

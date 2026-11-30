package com.lorypants.musicplayer.domain.model

data class Album(
    val id: AlbumId,
    val title: String,
    val artistName: String,
    val trackCount: Int,
    val artworkUri: String? = null,
    val year: String? = null,
    val artistNames: List<String> = emptyList()
)

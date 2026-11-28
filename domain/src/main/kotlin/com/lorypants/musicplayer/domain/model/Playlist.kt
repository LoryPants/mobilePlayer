package com.lorypants.musicplayer.domain.model

data class Playlist(
    val id: PlaylistId,
    val name: String,
    val trackIds: List<TrackId> = emptyList(),
    val customArtworkUri: String? = null
)

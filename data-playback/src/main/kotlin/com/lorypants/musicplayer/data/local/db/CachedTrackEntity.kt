package com.lorypants.musicplayer.data.local.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "cached_tracks")
data class CachedTrackEntity(
    @PrimaryKey
    val id: String,
    val title: String,
    val artistName: String,
    val albumTitle: String,
    val durationMs: Long,
    val contentUri: String,
    val artworkUri: String? = null,
    val year: String? = null,
    val trackNumber: Int? = null,
    val relativePath: String? = null,
    val individualArtists: String = ""
)

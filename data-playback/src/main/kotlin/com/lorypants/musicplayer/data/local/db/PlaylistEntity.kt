package com.lorypants.musicplayer.data.local.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey
    val playlistId: String,
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
    val customArtworkUri: String? = null,
    val folderUri: String? = null
)

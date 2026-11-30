package com.lorypants.musicplayer.domain.model

/**
 * Represents a single entry in the playback queue with a unique instance identity
 * so duplicate tracks can be displayed, highlighted, removed, and reordered independently.
 */
data class QueueItem(
    val id: String,
    val track: Track
)

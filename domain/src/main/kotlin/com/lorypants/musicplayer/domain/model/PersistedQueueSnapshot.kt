package com.lorypants.musicplayer.domain.model

data class PersistedQueueItem(
    val queueItemId: String,
    val trackId: String
)

data class PersistedQueueSnapshot(
    val items: List<PersistedQueueItem> = emptyList(),
    val currentIndex: Int = -1,
    val positionMs: Long = 0L,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val shuffleEnabled: Boolean = false,
    val originalOrderIds: List<String>? = null
)

data class PlaybackModePreferences(
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val shuffleEnabled: Boolean = false
)

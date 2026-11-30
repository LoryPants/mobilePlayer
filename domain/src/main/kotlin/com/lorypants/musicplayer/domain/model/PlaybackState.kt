package com.lorypants.musicplayer.domain.model

enum class RepeatMode {
    OFF,
    ONE,
    ALL
}

data class PlaybackState(
    val currentTrack: Track? = null,
    val queue: List<QueueItem> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val shuffleEnabled: Boolean = false
) {
    val hasQueue: Boolean
        get() = queue.isNotEmpty()

    val currentQueueItemId: String?
        get() = queue.getOrNull(currentIndex)?.id
}

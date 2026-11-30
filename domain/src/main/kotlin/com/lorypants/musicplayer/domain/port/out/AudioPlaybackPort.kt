package com.lorypants.musicplayer.domain.port.out

import com.lorypants.musicplayer.domain.model.PlaybackState
import com.lorypants.musicplayer.domain.model.RepeatMode
import com.lorypants.musicplayer.domain.model.Track
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

interface AudioPlaybackPort {
    val playbackState: StateFlow<PlaybackState>
    val catalogDesyncEvents: SharedFlow<Unit>
    fun playQueue(
        tracks: List<Track>,
        startIndex: Int = 0,
        preserveStartTrackOnShuffle: Boolean = false
    ): Result<Unit>
    fun shufflePlayQueue(tracks: List<Track>): Result<Unit>
    fun enqueueTracks(tracks: List<Track>): Result<Unit>
    fun enqueueTracksNext(tracks: List<Track>): Result<Unit>
    fun playQueueItemAt(index: Int): Result<Unit>
    fun removeFromQueue(index: Int): Result<Unit>
    fun moveQueueItem(fromIndex: Int, toIndex: Int): Result<Unit>
    fun clearQueue(): Result<Unit>
    fun restoreQueue(availableTracks: List<Track>): Result<Unit>
    fun syncQueueWithCatalog(availableTracks: List<Track>): Result<Unit>
    fun playOrTogglePause(): Result<Unit>
    fun pause(): Result<Unit>
    fun seekTo(positionMs: Long): Result<Unit>
    fun skipNext(): Result<Unit>
    fun skipPrevious(): Result<Unit>
    fun setRepeatMode(mode: RepeatMode): Result<Unit>
    fun setShuffleEnabled(enabled: Boolean): Result<Unit>
    fun release(): Result<Unit> = Result.success(Unit)
}

package com.lorypants.musicplayer.domain.port.`in`

import com.lorypants.musicplayer.domain.model.Track

interface ManageQueueUseCase {
    fun playTracks(tracks: List<Track>, startIndex: Int = 0): Result<Unit>
    fun shufflePlayTracks(tracks: List<Track>): Result<Unit>
    fun addTrackToQueue(track: Track): Result<Unit>
    fun addTracksToQueue(tracks: List<Track>): Result<Unit>
    fun playTrackNext(track: Track): Result<Unit>
    fun playTracksNext(tracks: List<Track>): Result<Unit>
    fun playQueueItemAt(index: Int): Result<Unit>
    fun removeFromQueue(index: Int): Result<Unit>
    fun moveQueueItem(fromIndex: Int, toIndex: Int): Result<Unit>
    fun clearQueue(): Result<Unit>
}

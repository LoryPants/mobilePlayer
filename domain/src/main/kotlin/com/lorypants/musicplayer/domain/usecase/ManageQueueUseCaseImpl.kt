package com.lorypants.musicplayer.domain.usecase

import com.lorypants.musicplayer.domain.model.Track
import com.lorypants.musicplayer.domain.port.`in`.ManageQueueUseCase
import com.lorypants.musicplayer.domain.port.out.AudioPlaybackPort

/**
 * Coordinates playback queue mutations and playback initiation through [AudioPlaybackPort].
 */
class ManageQueueUseCaseImpl(
    private val audioPlaybackPort: AudioPlaybackPort
) : ManageQueueUseCase {

    override fun playTracks(tracks: List<Track>, startIndex: Int): Result<Unit> {
        return audioPlaybackPort.playQueue(tracks = tracks, startIndex = startIndex)
    }

    override fun shufflePlayTracks(tracks: List<Track>): Result<Unit> {
        if (tracks.isEmpty()) return Result.success(Unit)
        return audioPlaybackPort.shufflePlayQueue(tracks)
    }

    override fun addTrackToQueue(track: Track): Result<Unit> {
        return audioPlaybackPort.enqueueTracks(listOf(track))
    }

    override fun addTracksToQueue(tracks: List<Track>): Result<Unit> {
        if (tracks.isEmpty()) return Result.success(Unit)
        return audioPlaybackPort.enqueueTracks(tracks)
    }

    override fun playTrackNext(track: Track): Result<Unit> {
        return audioPlaybackPort.enqueueTracksNext(listOf(track))
    }

    override fun playTracksNext(tracks: List<Track>): Result<Unit> {
        if (tracks.isEmpty()) return Result.success(Unit)
        return audioPlaybackPort.enqueueTracksNext(tracks)
    }

    override fun playQueueItemAt(index: Int): Result<Unit> {
        return audioPlaybackPort.playQueueItemAt(index)
    }

    override fun removeFromQueue(index: Int): Result<Unit> {
        return audioPlaybackPort.removeFromQueue(index)
    }

    override fun moveQueueItem(fromIndex: Int, toIndex: Int): Result<Unit> {
        return audioPlaybackPort.moveQueueItem(fromIndex = fromIndex, toIndex = toIndex)
    }

    override fun clearQueue(): Result<Unit> {
        return audioPlaybackPort.clearQueue()
    }
}

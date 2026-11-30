package com.lorypants.musicplayer.domain.usecase

import com.lorypants.musicplayer.domain.model.Track
import com.lorypants.musicplayer.domain.port.`in`.PlayTrackFromListUseCase
import com.lorypants.musicplayer.domain.port.out.AudioPlaybackPort

class PlayTrackFromListUseCaseImpl(
    private val audioPlaybackPort: AudioPlaybackPort
) : PlayTrackFromListUseCase {
    override fun invoke(tracks: List<Track>, selectedTrack: Track): Result<Unit> {
        val startIndex = tracks.indexOfFirst { it.id == selectedTrack.id }.let {
            if (it >= 0) it else 0
        }
        return audioPlaybackPort.playQueue(
            tracks = tracks,
            startIndex = startIndex,
            preserveStartTrackOnShuffle = true
        )
    }
}

package com.lorypants.musicplayer.domain.port.`in`

import com.lorypants.musicplayer.domain.model.Track

interface PlayTrackFromListUseCase {
    operator fun invoke(tracks: List<Track>, selectedTrack: Track): Result<Unit>
}

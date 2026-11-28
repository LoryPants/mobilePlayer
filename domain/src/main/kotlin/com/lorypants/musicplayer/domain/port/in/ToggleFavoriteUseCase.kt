package com.lorypants.musicplayer.domain.port.`in`

import com.lorypants.musicplayer.domain.model.TrackId

interface ToggleFavoriteUseCase {
    suspend operator fun invoke(trackId: TrackId, isCurrentlyFavorite: Boolean): Result<Unit>
}

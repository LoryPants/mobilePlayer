package com.lorypants.musicplayer.domain.usecase

import com.lorypants.musicplayer.domain.model.TrackId
import com.lorypants.musicplayer.domain.port.`in`.ToggleFavoriteUseCase
import com.lorypants.musicplayer.domain.port.out.LibraryPreferencesPort

class ToggleFavoriteUseCaseImpl(
    private val preferencesPort: LibraryPreferencesPort
) : ToggleFavoriteUseCase {
    override suspend fun invoke(trackId: TrackId, isCurrentlyFavorite: Boolean): Result<Unit> {
        return preferencesPort.setFavorite(trackId = trackId, isFavorite = !isCurrentlyFavorite)
    }
}

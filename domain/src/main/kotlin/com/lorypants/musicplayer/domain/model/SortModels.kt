package com.lorypants.musicplayer.domain.model

enum class SortDirection {
    ASCENDING,
    DESCENDING;

    fun toggled(): SortDirection = when (this) {
        ASCENDING -> DESCENDING
        DESCENDING -> ASCENDING
    }
}

enum class TrackSortField {
    ALPHABETICAL,
    DURATION
}

enum class AlbumSortField {
    ALPHABETICAL,
    TRACK_COUNT,
    YEAR
}

enum class ArtistSortField {
    ALPHABETICAL,
    TRACK_COUNT,
    FAVORITE_COUNT
}

enum class PlaylistSortField {
    ALPHABETICAL,
    TRACK_COUNT
}

data class SortConfig<T : Enum<T>>(
    val field: T,
    val direction: SortDirection = SortDirection.ASCENDING
)

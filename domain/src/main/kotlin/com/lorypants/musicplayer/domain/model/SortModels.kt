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

data class LibrarySortPreferences(
    val tracks: SortConfig<TrackSortField> = SortConfig(TrackSortField.ALPHABETICAL),
    val albums: SortConfig<AlbumSortField> = SortConfig(AlbumSortField.ALPHABETICAL),
    val artists: SortConfig<ArtistSortField> = SortConfig(ArtistSortField.ALPHABETICAL),
    val favorites: SortConfig<TrackSortField> = SortConfig(TrackSortField.ALPHABETICAL),
    val playlists: SortConfig<PlaylistSortField> = SortConfig(PlaylistSortField.ALPHABETICAL)
)

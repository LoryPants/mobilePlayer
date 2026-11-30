package com.lorypants.musicplayer.domain.model

/**
 * Pure sorting helpers for each library section.
 * Only the primary criterion flips with [SortDirection]; secondary tie-breakers
 * remain alphabetical A->Z and deterministic by entity ID.
 */
object LibrarySorter {

    fun sortTracks(tracks: List<Track>, sort: SortConfig<TrackSortField>): List<Track> {
        if (tracks.size <= 1) return tracks
        return tracks.sortedWith { a, b ->
            val primary = when (sort.field) {
                TrackSortField.ALPHABETICAL -> a.title.compareTo(b.title, ignoreCase = true)
                TrackSortField.DURATION -> a.durationMs.compareTo(b.durationMs)
            }.withDirection(sort.direction)
            if (primary != 0) return@sortedWith primary

            val secondary = when (sort.field) {
                TrackSortField.ALPHABETICAL -> a.artistName.compareTo(b.artistName, ignoreCase = true)
                TrackSortField.DURATION -> a.title.compareTo(b.title, ignoreCase = true)
            }
            if (secondary != 0) return@sortedWith secondary

            a.id.value.compareTo(b.id.value)
        }
    }

    fun sortAlbums(albums: List<Album>, sort: SortConfig<AlbumSortField>): List<Album> {
        if (albums.size <= 1) return albums
        return albums.sortedWith { a, b ->
            val primary = when (sort.field) {
                AlbumSortField.ALPHABETICAL ->
                    a.title.compareTo(b.title, ignoreCase = true).withDirection(sort.direction)
                AlbumSortField.TRACK_COUNT ->
                    a.trackCount.compareTo(b.trackCount).withDirection(sort.direction)
                AlbumSortField.YEAR -> compareYears(a.year, b.year, sort.direction)
            }
            if (primary != 0) return@sortedWith primary

            val secondary = when (sort.field) {
                AlbumSortField.ALPHABETICAL -> a.artistName.compareTo(b.artistName, ignoreCase = true)
                AlbumSortField.TRACK_COUNT,
                AlbumSortField.YEAR -> a.title.compareTo(b.title, ignoreCase = true)
            }
            if (secondary != 0) return@sortedWith secondary

            a.id.value.compareTo(b.id.value)
        }
    }

    fun sortArtists(artists: List<Artist>, sort: SortConfig<ArtistSortField>): List<Artist> {
        if (artists.size <= 1) return artists
        return artists.sortedWith { a, b ->
            val primary = when (sort.field) {
                ArtistSortField.ALPHABETICAL -> a.name.compareTo(b.name, ignoreCase = true)
                ArtistSortField.TRACK_COUNT -> a.trackCount.compareTo(b.trackCount)
                ArtistSortField.FAVORITE_COUNT -> a.favoriteTrackCount.compareTo(b.favoriteTrackCount)
            }.withDirection(sort.direction)
            if (primary != 0) return@sortedWith primary

            if (sort.field != ArtistSortField.ALPHABETICAL) {
                val secondary = a.name.compareTo(b.name, ignoreCase = true)
                if (secondary != 0) return@sortedWith secondary
            }

            a.id.value.compareTo(b.id.value)
        }
    }

    fun sortPlaylists(playlists: List<Playlist>, sort: SortConfig<PlaylistSortField>): List<Playlist> {
        if (playlists.size <= 1) return playlists
        return playlists.sortedWith { a, b ->
            val primary = when (sort.field) {
                PlaylistSortField.ALPHABETICAL -> a.name.compareTo(b.name, ignoreCase = true)
                PlaylistSortField.TRACK_COUNT -> a.trackIds.size.compareTo(b.trackIds.size)
            }.withDirection(sort.direction)
            if (primary != 0) return@sortedWith primary

            if (sort.field != PlaylistSortField.ALPHABETICAL) {
                val secondary = a.name.compareTo(b.name, ignoreCase = true)
                if (secondary != 0) return@sortedWith secondary
            }

            a.id.value.compareTo(b.id.value)
        }
    }

    private fun Int.withDirection(direction: SortDirection): Int {
        return if (direction == SortDirection.ASCENDING) this else -this
    }

    private fun parseYear(raw: String?): Int? {
        return raw?.trim()?.take(4)?.toIntOrNull()
    }

    private fun compareYears(rawA: String?, rawB: String?, direction: SortDirection): Int {
        val yearA = parseYear(rawA)
        val yearB = parseYear(rawB)
        return when {
            yearA == null && yearB == null -> 0
            yearA == null -> 1
            yearB == null -> -1
            else -> yearA.compareTo(yearB).withDirection(direction)
        }
    }
}

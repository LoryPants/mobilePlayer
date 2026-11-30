package com.lorypants.musicplayer.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class LibrarySorterTest {

    private fun track(
        id: String,
        title: String,
        artistName: String = "Artist",
        durationMs: Long = 100_000L
    ) = Track(
        id = TrackId(id),
        title = title,
        artistId = ArtistId("artist-1"),
        artistName = artistName,
        albumId = AlbumId("album-1"),
        albumTitle = "Album",
        durationMs = durationMs,
        sourceRef = "content://track/$id"
    )

    private fun artist(
        id: String,
        name: String,
        trackCount: Int,
        favoriteTrackCount: Int
    ) = Artist(
        id = ArtistId(id),
        name = name,
        trackCount = trackCount,
        favoriteTrackCount = favoriteTrackCount
    )

    private fun album(
        id: String,
        title: String,
        artistName: String = "Artist",
        trackCount: Int = 5,
        year: String? = null
    ) = Album(
        id = AlbumId(id),
        title = title,
        artistName = artistName,
        trackCount = trackCount,
        year = year
    )

    private fun playlist(
        id: String,
        name: String,
        trackCount: Int
    ) = Playlist(
        id = PlaylistId(id),
        name = name,
        trackIds = (1..trackCount).map { TrackId("t-$it") }
    )

    @Test
    fun `SortDirection toggled flips between ASCENDING and DESCENDING`() {
        assertEquals(SortDirection.DESCENDING, SortDirection.ASCENDING.toggled())
        assertEquals(SortDirection.ASCENDING, SortDirection.DESCENDING.toggled())
    }

    @Test
    fun `sortTracks sorts alphabetically case-insensitive ascending and descending`() {
        val tracks = listOf(
            track("1", "charlie"),
            track("2", "Alpha", artistName = "Zed"),
            track("3", "bravo"),
            track("4", "alpha", artistName = "Ada")
        )

        val asc = LibrarySorter.sortTracks(
            tracks,
            SortConfig(TrackSortField.ALPHABETICAL, SortDirection.ASCENDING)
        )
        assertEquals(listOf("4", "2", "3", "1"), asc.map { it.id.value })

        val desc = LibrarySorter.sortTracks(
            tracks,
            SortConfig(TrackSortField.ALPHABETICAL, SortDirection.DESCENDING)
        )
        // Primary reversed (charlie -> bravo -> alpha), tie-breaker stays A->Z (Ada before Zed)
        assertEquals(listOf("1", "3", "4", "2"), desc.map { it.id.value })
    }

    @Test
    fun `sortTracks sorts by duration ascending and descending with alphabetical tie-breaker`() {
        val tracks = listOf(
            track("1", "Zebra", durationMs = 200_000L),
            track("2", "Apple", durationMs = 200_000L),
            track("3", "Middle", durationMs = 150_000L),
            track("4", "Short", durationMs = 90_000L)
        )

        val asc = LibrarySorter.sortTracks(
            tracks,
            SortConfig(TrackSortField.DURATION, SortDirection.ASCENDING)
        )
        assertEquals(listOf("4", "3", "2", "1"), asc.map { it.id.value })

        val desc = LibrarySorter.sortTracks(
            tracks,
            SortConfig(TrackSortField.DURATION, SortDirection.DESCENDING)
        )
        assertEquals(listOf("2", "1", "3", "4"), desc.map { it.id.value })
    }

    @Test
    fun `sortArtists sorts alphabetically, by trackCount, and by favoriteTrackCount`() {
        val artists = listOf(
            artist("1", "beta", trackCount = 10, favoriteTrackCount = 2),
            artist("2", "Alpha", trackCount = 10, favoriteTrackCount = 5),
            artist("3", "Gamma", trackCount = 3, favoriteTrackCount = 5)
        )

        val alphaAsc = LibrarySorter.sortArtists(
            artists,
            SortConfig(ArtistSortField.ALPHABETICAL, SortDirection.ASCENDING)
        )
        assertEquals(listOf("2", "1", "3"), alphaAsc.map { it.id.value })

        val alphaDesc = LibrarySorter.sortArtists(
            artists,
            SortConfig(ArtistSortField.ALPHABETICAL, SortDirection.DESCENDING)
        )
        assertEquals(listOf("3", "1", "2"), alphaDesc.map { it.id.value })

        val tracksDesc = LibrarySorter.sortArtists(
            artists,
            SortConfig(ArtistSortField.TRACK_COUNT, SortDirection.DESCENDING)
        )
        assertEquals(listOf("2", "1", "3"), tracksDesc.map { it.id.value })

        val tracksAsc = LibrarySorter.sortArtists(
            artists,
            SortConfig(ArtistSortField.TRACK_COUNT, SortDirection.ASCENDING)
        )
        assertEquals(listOf("3", "2", "1"), tracksAsc.map { it.id.value })

        val favDesc = LibrarySorter.sortArtists(
            artists,
            SortConfig(ArtistSortField.FAVORITE_COUNT, SortDirection.DESCENDING)
        )
        assertEquals(listOf("2", "3", "1"), favDesc.map { it.id.value })

        val favAsc = LibrarySorter.sortArtists(
            artists,
            SortConfig(ArtistSortField.FAVORITE_COUNT, SortDirection.ASCENDING)
        )
        assertEquals(listOf("1", "2", "3"), favAsc.map { it.id.value })
    }

    @Test
    fun `sortPlaylists sorts alphabetically and by trackCount ascending and descending`() {
        val playlists = listOf(
            playlist("1", "Workout", trackCount = 12),
            playlist("2", "chill", trackCount = 12),
            playlist("3", "Ambient", trackCount = 4)
        )

        val alphaAsc = LibrarySorter.sortPlaylists(
            playlists,
            SortConfig(PlaylistSortField.ALPHABETICAL, SortDirection.ASCENDING)
        )
        assertEquals(listOf("3", "2", "1"), alphaAsc.map { it.id.value })

        val alphaDesc = LibrarySorter.sortPlaylists(
            playlists,
            SortConfig(PlaylistSortField.ALPHABETICAL, SortDirection.DESCENDING)
        )
        assertEquals(listOf("1", "2", "3"), alphaDesc.map { it.id.value })

        val countAsc = LibrarySorter.sortPlaylists(
            playlists,
            SortConfig(PlaylistSortField.TRACK_COUNT, SortDirection.ASCENDING)
        )
        assertEquals(listOf("3", "2", "1"), countAsc.map { it.id.value })

        val countDesc = LibrarySorter.sortPlaylists(
            playlists,
            SortConfig(PlaylistSortField.TRACK_COUNT, SortDirection.DESCENDING)
        )
        assertEquals(listOf("2", "1", "3"), countDesc.map { it.id.value })
    }

    @Test
    fun `sortAlbums sorts alphabetically, by trackCount, and by year keeping null years last`() {
        val albums = listOf(
            album("1", "Zeta", trackCount = 8, year = "2020-05-01"),
            album("2", "Alpha", trackCount = 8, year = null),
            album("3", "Beta", trackCount = 12, year = "2018"),
            album("4", "Delta", trackCount = 4, year = " ")
        )

        val alphaAsc = LibrarySorter.sortAlbums(
            albums,
            SortConfig(AlbumSortField.ALPHABETICAL, SortDirection.ASCENDING)
        )
        assertEquals(listOf("2", "3", "4", "1"), alphaAsc.map { it.id.value })

        val countDesc = LibrarySorter.sortAlbums(
            albums,
            SortConfig(AlbumSortField.TRACK_COUNT, SortDirection.DESCENDING)
        )
        assertEquals(listOf("3", "2", "1", "4"), countDesc.map { it.id.value })

        val yearAsc = LibrarySorter.sortAlbums(
            albums,
            SortConfig(AlbumSortField.YEAR, SortDirection.ASCENDING)
        )
        assertEquals(listOf("3", "1", "2", "4"), yearAsc.map { it.id.value })

        val yearDesc = LibrarySorter.sortAlbums(
            albums,
            SortConfig(AlbumSortField.YEAR, SortDirection.DESCENDING)
        )
        assertEquals(listOf("1", "3", "2", "4"), yearDesc.map { it.id.value })
    }
}

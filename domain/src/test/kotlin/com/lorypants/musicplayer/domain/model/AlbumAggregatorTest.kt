package com.lorypants.musicplayer.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class AlbumAggregatorTest {

    private fun track(
        id: String,
        albumTitle: String,
        artistNames: List<String>,
        artistName: String = artistNames.joinToString(", "),
        artworkUri: String? = null,
        year: String? = null
    ) = Track(
        id = TrackId(id),
        title = "Track $id",
        artistId = ArtistId(artistNames.firstOrNull()?.lowercase() ?: "unknown"),
        artistName = artistName,
        albumId = AlbumId(AlbumAggregator.normalizeAlbumKey(albumTitle)),
        albumTitle = albumTitle,
        durationMs = 180_000L,
        sourceRef = "content://track/$id",
        artworkUri = artworkUri,
        year = year,
        artistIds = artistNames.map { ArtistId(it.lowercase()) },
        artistNames = artistNames
    )

    @Test
    fun `merges tracks with same album title across different artists into one album`() {
        val t1 = track(
            id = "1",
            albumTitle = "No Hooks",
            artistNames = listOf("Ernia", "neezyboy"),
            artworkUri = "file:///cover1.jpg",
            year = "2016"
        )
        val t2 = track(
            id = "2",
            albumTitle = "  no   hooks ",
            artistNames = listOf("Ernia", "Tradez"),
            year = "2016"
        )
        val t3 = track(
            id = "3",
            albumTitle = "Red Bull 64 Bars, The Album",
            artistNames = listOf("Ernia"),
            year = "2021"
        )
        val t4 = track(
            id = "4",
            albumTitle = "Red Bull 64 Bars, The Album",
            artistNames = listOf("Marracash", "Marz"),
            artworkUri = "file:///redbull.jpg",
            year = "2021"
        )

        val albums = AlbumAggregator.aggregateAlbums(listOf(t1, t2, t3, t4))
        assertEquals(2, albums.size)

        val noHooks = albums[0]
        assertEquals("No Hooks", noHooks.title)
        assertEquals(2, noHooks.trackCount)
        // Ernia participated in 2 tracks; neezyboy and Tradez in 1 track each -> tie broken alphabetically (neezyboy before Tradez)
        assertEquals(listOf("Ernia", "neezyboy", "Tradez"), noHooks.artistNames)
        assertEquals("Ernia, neezyboy, Tradez", noHooks.artistName)
        assertEquals("file:///cover1.jpg", noHooks.artworkUri)
        assertEquals("2016", noHooks.year)

        val redBull = albums[1]
        assertEquals("Red Bull 64 Bars, The Album", redBull.title)
        assertEquals(2, redBull.trackCount)
        assertEquals(listOf("Ernia", "Marracash", "Marz"), redBull.artistNames)
        assertEquals("Ernia, Marracash, Marz", redBull.artistName)
        assertEquals("file:///redbull.jpg", redBull.artworkUri)
    }

    @Test
    fun `orders collaborating artists strictly by track participation count descending then alphabetically`() {
        val tracks = listOf(
            track("1", "Collab Album", listOf("Zed", "Beta")),
            track("2", "Collab Album", listOf("Alpha", "Beta")),
            track("3", "Collab Album", listOf("Beta", "Alpha", "Gamma")),
            track("4", "Collab Album", listOf("Zed", "Delta"))
        )

        val albums = AlbumAggregator.aggregateAlbums(tracks)
        assertEquals(1, albums.size)
        // Counts: Beta = 3, Alpha = 2, Zed = 2, Delta = 1, Gamma = 1
        // Ties: Alpha vs Zed -> Alpha first; Delta vs Gamma -> Delta first
        assertEquals(listOf("Beta", "Alpha", "Zed", "Delta", "Gamma"), albums.first().artistNames)
        assertEquals("Beta, Alpha, Zed, Delta, Gamma", albums.first().artistName)
    }

    @Test
    fun `deduplicates artist mentions within same track and expands unicode commas`() {
        val t1 = track(
            id = "1",
            albumTitle = "Test Album",
            artistNames = listOf("Ernia，  Tradez", "ernia")
        )
        val t2 = track(
            id = "2",
            albumTitle = "Test Album",
            artistNames = listOf("Tradez")
        )

        val albums = AlbumAggregator.aggregateAlbums(listOf(t1, t2))
        assertEquals(1, albums.size)
        // Tradez appears on 2 tracks, Ernia on 1 unique track (despite being mentioned twice on track 1)
        assertEquals(listOf("Tradez", "Ernia"), albums.first().artistNames)
    }

    @Test
    fun `filters unknown albums and unknown artists and prefers non-uppercase casing`() {
        val unknownAlbum = track("1", "Album sconosciuto", listOf("Artist"))
        val t1 = track("2", "MIXED CASE", listOf("ARTIST ONE", "Artista sconosciuto"))
        val t2 = track("3", "Mixed Case", listOf("Artist One", "Artist Two"))

        val albums = AlbumAggregator.aggregateAlbums(listOf(unknownAlbum, t1, t2))
        assertEquals(1, albums.size)
        assertEquals("Mixed Case", albums.first().title)
        assertEquals(listOf("Artist One", "Artist Two"), albums.first().artistNames)
    }
}

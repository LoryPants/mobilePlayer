package com.lorypants.musicplayer.domain.model

/**
 * Groups tracks into albums strictly by normalized album title and builds the
 * union of collaborating artists ordered by participated track count descending.
 */
object AlbumAggregator {

    private val whitespaceRegex = Regex("""\s+""")
    private val fallbackCommaSplitRegex = Regex("""[,，、]+""")

    fun normalizeAlbumKey(title: String): String {
        return title.trim().replace(whitespaceRegex, " ").lowercase()
    }

    fun isUnknownAlbum(title: String): Boolean {
        val clean = normalizeAlbumKey(title)
        return clean.isBlank() ||
            clean == "album sconosciuto" ||
            clean == "unknown album" ||
            clean == "unknown" ||
            clean == "<unknown>"
    }

    fun isUnknownArtist(name: String): Boolean {
        val clean = name.trim().replace(whitespaceRegex, " ").lowercase()
        return clean.isBlank() ||
            clean == "artista sconosciuto" ||
            clean == "unknown artist" ||
            clean == "unknown" ||
            clean == "<unknown>"
    }

    private fun chooseBetterCasing(current: String, candidate: String): String {
        if (current.isBlank()) return candidate
        if (candidate.isBlank()) return current
        val currentIsUpper = current.length > 3 && current == current.uppercase()
        val candidateIsUpper = candidate.length > 3 && candidate == candidate.uppercase()
        if (currentIsUpper && !candidateIsUpper) return candidate
        return current
    }

    fun aggregateAlbums(tracks: List<Track>): List<Album> {
        if (tracks.isEmpty()) return emptyList()

        return tracks
            .filterNot { isUnknownAlbum(it.albumTitle) }
            .groupBy { normalizeAlbumKey(it.albumTitle) }
            .map { (albumKey, albumTracks) ->
                var displayTitle = albumTracks.first().albumTitle.trim().replace(whitespaceRegex, " ")
                val artistStats = mutableMapOf<String, Pair<String, MutableSet<String>>>()

                for (track in albumTracks) {
                    val cleanTitle = track.albumTitle.trim().replace(whitespaceRegex, " ")
                    displayTitle = chooseBetterCasing(displayTitle, cleanTitle)

                    val rawNames = track.artistNames.ifEmpty { listOf(track.artistName) }
                    val expandedNames = rawNames
                        .flatMap { it.split(fallbackCommaSplitRegex) }
                        .map { it.trim().replace(whitespaceRegex, " ") }
                        .filterNot { isUnknownArtist(it) }

                    for (artistName in expandedNames) {
                        val artistKey = artistName.lowercase()
                        val existing = artistStats[artistKey]
                        if (existing == null) {
                            artistStats[artistKey] = artistName to mutableSetOf(track.id.value)
                        } else {
                            val betterName = chooseBetterCasing(existing.first, artistName)
                            existing.second.add(track.id.value)
                            if (betterName != existing.first) {
                                artistStats[artistKey] = betterName to existing.second
                            }
                        }
                    }
                }

                val sortedArtists = artistStats.values
                    .sortedWith(
                        compareByDescending<Pair<String, MutableSet<String>>> { it.second.size }
                            .thenBy { it.first.lowercase() }
                    )
                    .map { it.first }

                val displayArtists = sortedArtists
                    .joinToString(", ")
                    .ifBlank { albumTracks.first().artistName }

                val firstWithArtwork = albumTracks.firstOrNull { !it.artworkUri.isNullOrBlank() }
                val firstYear = albumTracks.mapNotNull { it.year?.takeIf { y -> y.isNotBlank() } }.firstOrNull()

                Album(
                    id = AlbumId(albumKey),
                    title = displayTitle,
                    artistName = displayArtists,
                    trackCount = albumTracks.size,
                    artworkUri = firstWithArtwork?.artworkUri,
                    year = firstYear,
                    artistNames = sortedArtists
                )
            }
            .sortedBy { it.title.lowercase() }
    }
}

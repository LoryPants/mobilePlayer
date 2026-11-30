package com.lorypants.musicplayer.domain.model

/**
 * Normalizes and matches folder URIs used to scope playlists to their source library folder.
 */
object PlaylistFolderScope {

    fun normalizeFolderUri(uri: String?): String? =
        uri?.trim()?.trimEnd('/')?.ifBlank { null }

    fun belongsToFolder(playlistFolderUri: String?, selectedFolderUri: String?): Boolean =
        normalizeFolderUri(playlistFolderUri) == normalizeFolderUri(selectedFolderUri)

    fun extractTreeUriFromDocumentUri(trackId: String): String? {
        val treeIdx = trackId.indexOf("/tree/")
        val docIdx = trackId.indexOf("/document/")
        return if (treeIdx != -1 && docIdx > treeIdx) {
            normalizeFolderUri(trackId.substring(0, docIdx))
        } else {
            null
        }
    }

    fun inferFolderUriFromTracks(
        trackIds: List<String>,
        fallbackFolderUri: String?
    ): String? {
        if (trackIds.isEmpty()) {
            return normalizeFolderUri(fallbackFolderUri)
        }
        for (trackId in trackIds) {
            val extracted = extractTreeUriFromDocumentUri(trackId)
            if (extracted != null) {
                return extracted
            }
        }
        if (trackIds.any { it.startsWith("content://media/", ignoreCase = true) }) {
            return null
        }
        return normalizeFolderUri(fallbackFolderUri)
    }
}

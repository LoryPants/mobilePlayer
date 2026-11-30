package com.lorypants.musicplayer.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaylistFolderScopeTest {

    @Test
    fun `normalizeFolderUri trims whitespace and trailing slashes`() {
        assertNull(PlaylistFolderScope.normalizeFolderUri(null))
        assertNull(PlaylistFolderScope.normalizeFolderUri("   "))
        assertEquals(
            "content://com.android.externalstorage.documents/tree/primary%3AMusic",
            PlaylistFolderScope.normalizeFolderUri("  content://com.android.externalstorage.documents/tree/primary%3AMusic/  ")
        )
    }

    @Test
    fun `belongsToFolder matches same folder even with trailing slash or whitespace and isolates other folders`() {
        val folderA = "content://com.android.externalstorage.documents/tree/primary%3AFolderA"
        val folderASlash = " content://com.android.externalstorage.documents/tree/primary%3AFolderA/ "
        val folderB = "content://com.android.externalstorage.documents/tree/primary%3AFolderB"

        assertTrue(PlaylistFolderScope.belongsToFolder(folderA, folderASlash))
        assertFalse(PlaylistFolderScope.belongsToFolder(folderA, folderB))
        assertFalse(PlaylistFolderScope.belongsToFolder(folderA, null))
        assertFalse(PlaylistFolderScope.belongsToFolder(null, folderA))
        assertTrue(PlaylistFolderScope.belongsToFolder(null, null))
    }

    @Test
    fun `extractTreeUriFromDocumentUri parses root and nested SAF document URIs`() {
        val rootTrack = "content://com.android.externalstorage.documents/tree/primary%3AMusic/document/primary%3AMusic%2Fsong.mp3"
        val nestedTrack = "content://com.android.externalstorage.documents/tree/primary%3AMusic/document/primary%3AMusic%2FSub%2Fsong.mp3"
        val expectedTree = "content://com.android.externalstorage.documents/tree/primary%3AMusic"

        assertEquals(expectedTree, PlaylistFolderScope.extractTreeUriFromDocumentUri(rootTrack))
        assertEquals(expectedTree, PlaylistFolderScope.extractTreeUriFromDocumentUri(nestedTrack))
        assertNull(PlaylistFolderScope.extractTreeUriFromDocumentUri("content://media/external/audio/media/42"))
        assertNull(PlaylistFolderScope.extractTreeUriFromDocumentUri("invalid-uri"))
    }

    @Test
    fun `inferFolderUriFromTracks recovers SAF folder from tracks even if fallback differs`() {
        val folderA = "content://com.android.externalstorage.documents/tree/primary%3AFolderA"
        val folderB = "content://com.android.externalstorage.documents/tree/primary%3AFolderB"
        val trackInA = "$folderA/document/primary%3AFolderA%2Ftrack.mp3"

        assertEquals(
            folderA,
            PlaylistFolderScope.inferFolderUriFromTracks(listOf(trackInA), fallbackFolderUri = folderB)
        )
    }

    @Test
    fun `inferFolderUriFromTracks uses fallback for empty playlists and null for MediaStore tracks`() {
        val folderB = "content://com.android.externalstorage.documents/tree/primary%3AFolderB"

        assertEquals(
            folderB,
            PlaylistFolderScope.inferFolderUriFromTracks(emptyList(), fallbackFolderUri = folderB)
        )
        assertNull(
            PlaylistFolderScope.inferFolderUriFromTracks(
                listOf("content://media/external/audio/media/101"),
                fallbackFolderUri = folderB
            )
        )
    }
}

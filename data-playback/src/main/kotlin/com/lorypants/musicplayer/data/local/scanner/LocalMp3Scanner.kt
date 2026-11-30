package com.lorypants.musicplayer.data.local.scanner

import android.content.ContentUris
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.MediaStore
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

data class RawScannedTrack(
    val id: String,
    val title: String,
    val artistName: String,
    val albumTitle: String,
    val durationMs: Long,
    val contentUri: String,
    val artworkUri: String? = null,
    val year: String? = null,
    val trackNumber: Int? = null,
    val relativePath: String? = null,
    val individualArtists: List<String> = emptyList()
)

class LocalMp3Scanner(
    private val context: Context
) {
    private val artDir = File(context.cacheDir, "album_art").apply { mkdirs() }

    private fun saveCoverArt(identifier: String, pictureBytes: ByteArray): String? {
        return try {
            val safeKey = identifier.hashCode().toUInt().toString(16)
            val artFile = File(artDir, "cover_$safeKey.jpg")
            if (!artFile.exists() || artFile.length() == 0L) {
                artFile.outputStream().use { it.write(pictureBytes) }
            }
            artFile.toURI().toString()
        } catch (_: Exception) {
            null
        }
    }

    private fun isCachedArtworkValid(artworkUri: String?): Boolean {
        if (artworkUri.isNullOrBlank()) return true
        val uri = runCatching { Uri.parse(artworkUri) }.getOrNull() ?: return false
        if (uri.scheme != "file") return true
        val path = uri.path ?: return false
        val file = File(path)
        return file.exists() && file.length() > 0L
    }

    suspend fun pruneUnusedCoverArt(activeArtworkUris: Set<String>) = withContext(Dispatchers.IO) {
        val artDirPath = runCatching { artDir.canonicalPath }.getOrElse { artDir.absolutePath }
        val activeFileNames = activeArtworkUris.mapNotNull { uriStr ->
            val uri = runCatching { Uri.parse(uriStr) }.getOrNull() ?: return@mapNotNull null
            if (uri.scheme != "file") return@mapNotNull null
            val file = uri.path?.let { File(it) } ?: return@mapNotNull null
            val parentPath = runCatching { file.parentFile?.canonicalPath }.getOrNull()
            if (parentPath == artDirPath) file.name else null
        }.toSet()

        artDir.listFiles()?.forEach { file ->
            if (file.isFile && !activeFileNames.contains(file.name)) {
                runCatching { file.delete() }
            }
        }
    }

    suspend fun listFolderMp3Ids(treeUri: Uri): Set<String>? = withContext(Dispatchers.IO) {
        val rootDoc = runCatching { DocumentFile.fromTreeUri(context, treeUri) }.getOrNull()
            ?: return@withContext null
        if (!rootDoc.exists()) return@withContext null

        val ids = mutableSetOf<String>()
        val queue = ArrayDeque<DocumentFile>()
        queue.add(rootDoc)
        try {
            while (queue.isNotEmpty()) {
                val dir = queue.removeFirst()
                val files = dir.listFiles()
                for (file in files) {
                    if (file.isDirectory) {
                        queue.add(file)
                    } else {
                        val fileName = file.name ?: ""
                        val mimeType = file.type ?: ""
                        val isMp3 = fileName.endsWith(".mp3", ignoreCase = true) ||
                            mimeType.equals("audio/mpeg", ignoreCase = true) ||
                            mimeType.equals("audio/mp3", ignoreCase = true)
                        if (isMp3) {
                            ids.add(file.uri.toString())
                        }
                    }
                }
            }
            ids
        } catch (_: Exception) {
            null
        }
    }

    suspend fun listMediaStoreMp3Ids(): Set<String>? = withContext(Dispatchers.IO) {
        val uri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(MediaStore.Audio.Media._ID)
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND (" +
            "${MediaStore.Audio.Media.MIME_TYPE} = ? OR " +
            "${MediaStore.Audio.Media.MIME_TYPE} = ? OR " +
            "${MediaStore.Audio.Media.DATA} LIKE '%.mp3')"
        val selectionArgs = arrayOf("audio/mpeg", "audio/mp3")

        try {
            context.contentResolver.query(
                uri,
                projection,
                selection,
                selectionArgs,
                null
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val ids = mutableSetOf<String>()
                while (cursor.moveToNext()) {
                    ids.add(cursor.getLong(idCol).toString())
                }
                ids
            }
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        fun cleanSingleArtist(raw: String): String {
            var name = raw.trim().trim('"', '\'', '(', ')', '[', ']', '-', '_', ':', ',', ';', '/', '\\')

            // Remove YouTube auto-generated channel suffix: e.g. " - Topic", " Topic", "_Topic"
            name = name.replace(Regex("""(?i)[_\s-]*topic$"""), "").trim()

            // Remove video/audio indicators: "(Official Video)", "[Official Audio]", "(Video Ufficiale)", etc.
            name = name.replace(Regex("""(?i)[(\[]\s*(?:official\s*(?:video|audio)|video\s*ufficiale|audio\s*ufficiale|testo|lyric\s*video|visualizer|hq|hd)\s*[)\]]"""), "").trim()

            // Remove "Official" if attached or separated: e.g. "CoezOfficial", "Coez Official", "Coez_Official"
            name = name.replace(Regex("""(?i)[_\s-]*official(?:\s*channel|\s*page|\s*audio|\s*video)?$"""), "").trim()

            // Remove "VEVO" if attached or separated: e.g. "CoezVEVO", "Coez VEVO"
            name = name.replace(Regex("""(?i)[_\s-]*vevo$"""), "").trim()

            return name.trim()
                .trim('"', '\'', '(', ')', '[', ']', '-', '_', ':', ',', ';', '/', '\\')
                .replace(Regex("""\s+"""), " ")
        }

        fun formatArtistName(name: String): String {
            var s = cleanSingleArtist(name)
            if (s.isBlank()) return s

            // If all uppercase and longer than 3 characters, or if all lowercase, convert to Title Case (e.g. "COEZ" -> "Coez", "coez" -> "Coez", "CLUB DOGO" -> "Club Dogo")
            val isAllUpper = s.length > 3 && s == s.uppercase(Locale.getDefault()) && s.any { it.isLetter() }
            val isAllLower = s == s.lowercase(Locale.getDefault()) && s.any { it.isLetter() }

            if (isAllUpper || isAllLower) {
                s = s.split(" ").joinToString(" ") { word ->
                    if (word.length > 1) {
                        word.lowercase(Locale.getDefault())
                            .replaceFirstChar { it.titlecase(Locale.getDefault()) }
                    } else {
                        word.uppercase(Locale.getDefault())
                    }
                }
            }
            return s
        }

        fun parseArtists(rawArtist: String, rawTitle: String = ""): List<String> {
            if (rawArtist.isBlank() || rawArtist.equals("Artista sconosciuto", ignoreCase = true) || rawArtist.equals("<unknown>", ignoreCase = true)) {
                return listOf("Artista sconosciuto")
            }

            val candidates = mutableListOf<String>()

            // 1. Detect and separate producer tags in artist field (e.g. "COEZ - (Prod. Frenetik", "Ernia (prod. by 67)")
            val prodRegex = Regex("""(?i)\s*[-–—]?\s*[\(\[]?\s*prod(?:uced)?\.?(?:\s+by)?\s*[:\-]?\s*([^\)\]]+)[\)\]]?""")
            val prodMatch = prodRegex.find(rawArtist)
            val (artistWithoutProd, prodPart) = if (prodMatch != null) {
                val mainPart = rawArtist.substring(0, prodMatch.range.first).trim()
                val prod = prodMatch.groupValues[1].trim()
                mainPart to prod
            } else {
                rawArtist to null
            }

            // 2. Split artists and producers on collaboration delimiters
            val splitRegex = Regex("""(?i)\s+(?:feat\.?|ft\.?|featuring|with|vs\.?|x)\s+|\s+[-–—]\s+|[,，、;&/\\|+]+""")
            if (artistWithoutProd.isNotBlank()) {
                val splitParts = artistWithoutProd.split(splitRegex)
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                candidates.addAll(splitParts)
            }

            if (!prodPart.isNullOrBlank()) {
                val prodParts = prodPart.split(splitRegex)
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                candidates.addAll(prodParts)
            }

            // 3. Extract any featured artists mentioned in the title: "(feat. X)", "[ft. X]", or "feat. X"
            val titleFeatRegex = Regex("""(?i)(?:[\(\[]\s*|\s+)(?:feat\.?|ft\.?|featuring|with)\s+([^\)\]\-,]+)[\)\]]?""")
            val titleMatch = titleFeatRegex.find(rawTitle)
            if (titleMatch != null) {
                val featGroup = titleMatch.groupValues[1]
                val featParts = featGroup.split(splitRegex)
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                candidates.addAll(featParts)
            }

            // 4. Format each candidate and deduplicate case-insensitively
            val seenLower = mutableSetOf<String>()
            val result = mutableListOf<String>()

            for (c in candidates) {
                val formatted = formatArtistName(c)
                if (formatted.isNotBlank()) {
                    val key = formatted.lowercase(Locale.getDefault())
                    if (seenLower.add(key)) {
                        result.add(formatted)
                    }
                }
            }

            return if (result.isEmpty()) listOf("Artista sconosciuto") else result
        }
    }

    fun getFolderName(treeUri: Uri): String {
        val doc = DocumentFile.fromTreeUri(context, treeUri)
        val name = doc?.name
        if (!name.isNullOrBlank()) return name

        val decoded = Uri.decode(treeUri.toString())
        return decoded.substringAfterLast("%3A", decoded.substringAfterLast(':')).substringAfterLast('/')
    }

    suspend fun scanFolder(
        treeUri: Uri,
        cachedTracks: Map<String, RawScannedTrack> = emptyMap()
    ): List<RawScannedTrack> = withContext(Dispatchers.IO) {
        val tracks = mutableListOf<RawScannedTrack>()
        val rootDoc = DocumentFile.fromTreeUri(context, treeUri) ?: return@withContext emptyList()

        val queue = ArrayDeque<DocumentFile>()
        queue.add(rootDoc)

        val retriever = MediaMetadataRetriever()
        try {
            while (queue.isNotEmpty()) {
                val dir = queue.removeFirst()
                val files = dir.listFiles()

                // Look for common album art files inside this directory (e.g. cover.jpg, folder.jpg)
                val folderCoverFile = files.firstOrNull { file ->
                    val n = (file.name ?: "").lowercase(Locale.getDefault())
                    (n.startsWith("cover") || n.startsWith("folder") || n.startsWith("album") || n.startsWith("front")) &&
                        (n.endsWith(".jpg") || n.endsWith(".jpeg") || n.endsWith(".png") || n.endsWith(".webp"))
                }
                val folderCoverUri = folderCoverFile?.uri?.toString()

                for (file in files) {
                    if (file.isDirectory) {
                        queue.add(file)
                    } else {
                        val fileName = file.name ?: ""
                        val mimeType = file.type ?: ""
                        val isMp3 = fileName.endsWith(".mp3", ignoreCase = true) ||
                            mimeType.equals("audio/mpeg", ignoreCase = true) ||
                            mimeType.equals("audio/mp3", ignoreCase = true)

                        if (isMp3) {
                            val fileUri = file.uri
                            val uriStr = fileUri.toString()
                            val existing = cachedTracks[uriStr]
                            if (existing != null &&
                                existing.durationMs > 0L &&
                                isCachedArtworkValid(existing.artworkUri)
                            ) {
                                tracks.add(existing)
                                continue
                            }

                            var title: String? = null
                            var artist: String? = null
                            var album: String? = null
                            var durationMs = 0L
                            var year: String? = null
                            var trackNumber: Int? = null
                            var artworkUri: String? = null

                            try {
                                retriever.setDataSource(context, fileUri)
                                title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                                artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                                album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                                val dStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                                durationMs = dStr?.toLongOrNull() ?: 0L

                                year = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_YEAR)
                                    ?: retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DATE)

                                trackNumber = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER)
                                    ?.substringBefore('/')?.toIntOrNull()

                                val picBytes = retriever.embeddedPicture
                                if (picBytes != null) {
                                    artworkUri = saveCoverArt(fileUri.toString(), picBytes)
                                }
                            } catch (_: Exception) {
                                // Fallback to file name
                            }

                            if (artworkUri == null) {
                                artworkUri = folderCoverUri
                            }

                            val finalTitle = when {
                                !title.isNullOrBlank() && title != "<unknown>" -> title.trim()
                                fileName.isNotBlank() -> fileName.substringBeforeLast('.').trim()
                                else -> "Brano sconosciuto"
                            }

                            val finalArtist = when {
                                !artist.isNullOrBlank() && !artist.equals("<unknown>", ignoreCase = true) -> artist.trim()
                                else -> "Artista sconosciuto"
                            }

                            val finalAlbum = when {
                                !album.isNullOrBlank() && !album.equals("<unknown>", ignoreCase = true) -> album.trim()
                                else -> "Album sconosciuto"
                            }

                            val parsedArtists = parseArtists(finalArtist, finalTitle)

                            tracks.add(
                                RawScannedTrack(
                                    id = fileUri.toString(),
                                    title = finalTitle,
                                    artistName = finalArtist,
                                    albumTitle = finalAlbum,
                                    durationMs = durationMs.coerceAtLeast(0L),
                                    contentUri = fileUri.toString(),
                                    artworkUri = artworkUri,
                                    year = year,
                                    trackNumber = trackNumber,
                                    relativePath = fileName,
                                    individualArtists = parsedArtists
                                )
                            )
                        }
                    }
                }
            }
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }

        tracks.sortedWith(
            compareBy(
                { it.albumTitle.lowercase(Locale.getDefault()) },
                { it.trackNumber ?: 0 },
                { it.title.lowercase(Locale.getDefault()) }
            )
        )
    }

    suspend fun scanMp3Files(
        cachedTracks: Map<String, RawScannedTrack> = emptyMap()
    ): List<RawScannedTrack> = withContext(Dispatchers.IO) {
        val tracks = mutableListOf<RawScannedTrack>()
        val uri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.YEAR,
            MediaStore.Audio.Media.TRACK,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.MIME_TYPE
        )

        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND (" +
            "${MediaStore.Audio.Media.MIME_TYPE} = ? OR " +
            "${MediaStore.Audio.Media.MIME_TYPE} = ? OR " +
            "${MediaStore.Audio.Media.DATA} LIKE '%.mp3')"
        val selectionArgs = arrayOf("audio/mpeg", "audio/mp3")
        val sortOrder = "${MediaStore.Audio.Media.TITLE} ASC"

        try {
            context.contentResolver.query(
                uri,
                projection,
                selection,
                selectionArgs,
                sortOrder
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM_ID)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val yearCol = cursor.getColumnIndex(MediaStore.Audio.Media.YEAR)
                val trackCol = cursor.getColumnIndex(MediaStore.Audio.Media.TRACK)
                val dataCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                val displayNameCol = cursor.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val contentUri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id).toString()
                    val existing = cachedTracks[id.toString()] ?: cachedTracks[contentUri]
                    if (existing != null &&
                        existing.durationMs > 0L &&
                        isCachedArtworkValid(existing.artworkUri)
                    ) {
                        tracks.add(existing)
                        continue
                    }

                    val rawTitle = cursor.getString(titleCol)
                    val rawArtist = cursor.getString(artistCol)
                    val rawAlbum = cursor.getString(albumCol)
                    val albumId = if (albumIdCol != -1) cursor.getLong(albumIdCol) else null
                    var duration = cursor.getLong(durationCol)
                    val year = if (yearCol != -1) cursor.getString(yearCol) else null
                    val trackNum = if (trackCol != -1) cursor.getInt(trackCol).takeIf { it > 0 } else null
                    val dataPath = if (dataCol != -1) cursor.getString(dataCol) else null
                    val displayName = if (displayNameCol != -1) cursor.getString(displayNameCol) else null

                    val title = when {
                        !rawTitle.isNullOrBlank() && rawTitle != "<unknown>" -> rawTitle.trim()
                        !displayName.isNullOrBlank() -> displayName.substringBeforeLast('.').trim()
                        !dataPath.isNullOrBlank() -> File(dataPath).nameWithoutExtension.trim()
                        else -> "Brano sconosciuto"
                    }

                    val artist = if (rawArtist.isNullOrBlank() || rawArtist.equals("<unknown>", ignoreCase = true)) {
                        "Artista sconosciuto"
                    } else {
                        rawArtist.trim()
                    }

                    val album = if (rawAlbum.isNullOrBlank() || rawAlbum.equals("<unknown>", ignoreCase = true)) {
                        "Album sconosciuto"
                    } else {
                        rawAlbum.trim()
                    }

                    var artworkUri: String? = null
                    try {
                        val retriever = MediaMetadataRetriever()
                        retriever.setDataSource(context, Uri.parse(contentUri))
                        if (duration <= 0L) {
                            val dStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                            duration = dStr?.toLongOrNull() ?: 0L
                        }
                        val pic = retriever.embeddedPicture
                        if (pic != null) {
                            artworkUri = saveCoverArt(contentUri, pic)
                        }
                        retriever.release()
                    } catch (_: Exception) {
                    }

                    if (artworkUri == null && albumId != null) {
                        artworkUri = ContentUris.withAppendedId(
                            Uri.parse("content://media/external/audio/albumart"),
                            albumId
                        ).toString()
                    }

                    val parsedArtists = parseArtists(artist, title)

                    tracks.add(
                        RawScannedTrack(
                            id = id.toString(),
                            title = title,
                            artistName = artist,
                            albumTitle = album,
                            durationMs = duration.coerceAtLeast(0L),
                            contentUri = contentUri,
                            artworkUri = artworkUri,
                            year = year,
                            trackNumber = trackNum,
                            relativePath = dataPath,
                            individualArtists = parsedArtists
                        )
                    )
                }
            }
        } catch (_: Exception) {
            // Log or handle gracefully
        }

        tracks
    }
}

package com.example.data

import android.content.ContentUris
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class ScannedAudioFile(
    val id: Long,
    val contentUri: String,
    val filePath: String,
    val folderPath: String,
    val folderName: String,
    val rawTitle: String,
    val rawArtist: String,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val sizeBytes: Long,
    val dateAddedSec: Long,
    val companionLrcText: String? = null
)

object MediaLibraryScanner {

    suspend fun scanDeviceAudio(context: Context): List<ScannedAudioFile> = withContext(Dispatchers.IO) {
        val results = mutableListOf<ScannedAudioFile>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.ALBUM_ID)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.SIZE)
            add(MediaStore.Audio.Media.DATE_ADDED)
            add(MediaStore.Audio.Media.DATA)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.RELATIVE_PATH)
            }
        }.toTypedArray()

        val selection = "${MediaStore.Audio.Media.DURATION} >= ?"
        val selectionArgs = arrayOf("10000")
        val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"

        runCatching {
            context.contentResolver.query(collection, projection, selection, selectionArgs, sortOrder)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
                val dataCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
                } else -1

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val title = cursor.getString(titleCol).orEmpty().ifBlank { "ללא שם" }
                    val artist = cursor.getString(artistCol).orEmpty()
                    val album = cursor.getString(albumCol).orEmpty()
                    val albumId = cursor.getLong(albumIdCol)
                    val durationMs = cursor.getLong(durCol)
                    val sizeBytes = cursor.getLong(sizeCol)
                    val dateAdded = cursor.getLong(dateCol)
                    val filePath = if (dataCol >= 0) cursor.getString(dataCol).orEmpty() else ""
                    val relPath = if (relPathCol >= 0) cursor.getString(relPathCol).orEmpty() else ""

                    val folderPath = when {
                        filePath.isNotBlank() -> File(filePath).parent.orEmpty()
                        relPath.isNotBlank() -> relPath.trimEnd('/')
                        else -> "מוזיקה"
                    }
                    val folderName = folderPath.substringAfterLast('/').ifBlank { "תיקייה ראשית" }
                    val uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id).toString()

                    val companionLrc = findCompanionLrc(filePath)

                    results += ScannedAudioFile(
                        id = id,
                        contentUri = uri,
                        filePath = filePath,
                        folderPath = folderPath,
                        folderName = folderName,
                        rawTitle = title,
                        rawArtist = artist,
                        album = album,
                        albumId = albumId,
                        durationMs = durationMs,
                        sizeBytes = sizeBytes,
                        dateAddedSec = dateAdded,
                        companionLrcText = companionLrc
                    )
                }
            }
        }
        results
    }

    suspend fun inspectPickedUri(context: Context, uri: Uri): ScannedAudioFile? = withContext(Dispatchers.IO) {
        runCatching {
            val retriever = MediaMetadataRetriever()
            retriever.setDataSource(context, uri)
            val titleMeta = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
            val artistMeta = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
            val albumMeta = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
            val durStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            retriever.release()

            var displayName = "שיר מיובא"
            var sizeBytes = 0L
            context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val nameIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = c.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) displayName = c.getString(nameIdx).orEmpty()
                    if (sizeIdx >= 0) sizeBytes = c.getLong(sizeIdx)
                }
            }

            val fallbackTitle = displayName.substringBeforeLast('.').ifBlank { "שיר מיובא" }
            val stableId = (uri.toString().hashCode().toLong() and 0x7FFFFFFFL) + 9_000_000_000L

            ScannedAudioFile(
                id = stableId,
                contentUri = uri.toString(),
                filePath = uri.path.orEmpty(),
                folderPath = "קבצים מיובאים",
                folderName = "קבצים מיובאים",
                rawTitle = titleMeta?.takeIf { it.isNotBlank() } ?: fallbackTitle,
                rawArtist = artistMeta.orEmpty(),
                album = albumMeta.orEmpty().ifBlank { "ייבוא מקומי" },
                albumId = 0L,
                durationMs = durStr?.toLongOrNull() ?: 180_000L,
                sizeBytes = sizeBytes,
                dateAddedSec = System.currentTimeMillis() / 1000L
            )
        }.getOrNull()
    }

    private fun findCompanionLrc(audioPath: String): String? {
        if (audioPath.isBlank()) return null
        val dot = audioPath.lastIndexOf('.')
        if (dot <= 0) return null
        val lrcFile = File(audioPath.substring(0, dot) + ".lrc")
        return if (lrcFile.exists() && lrcFile.canRead() && lrcFile.length() < 512_000L) {
            runCatching { lrcFile.readText(Charsets.UTF_8) }.getOrNull()
        } else null
    }
}

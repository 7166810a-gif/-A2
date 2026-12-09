package com.example.audio

import com.example.data.model.Playlist
import com.example.data.model.Track
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class ExportedPlaylistJson(
    val name: String,
    val tracks: List<ExportedTrackRef>
)

@Serializable
data class ExportedTrackRef(
    val title: String,
    val artist: String,
    val filePath: String,
    val durationMs: Long
)

object PlaylistSerializer {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    fun exportToM3u(playlist: Playlist): String {
        val sb = StringBuilder()
        sb.appendLine("#EXTM3U")
        sb.appendLine("#PLAYLIST:${playlist.name}")
        for (track in playlist.tracks) {
            val sec = (track.durationMs / 1000L).coerceAtLeast(0L)
            sb.appendLine("#EXTINF:$sec,${track.artist} - ${track.title}")
            sb.appendLine(track.filePath.ifBlank { track.contentUri })
        }
        return sb.toString()
    }

    fun exportToJson(playlist: Playlist): String {
        val payload = ExportedPlaylistJson(
            name = playlist.name,
            tracks = playlist.tracks.map {
                ExportedTrackRef(
                    title = it.title,
                    artist = it.artist,
                    filePath = it.filePath,
                    durationMs = it.durationMs
                )
            }
        )
        return json.encodeToString(payload)
    }

    fun importPlaylist(
        rawContent: String,
        fallbackName: String,
        libraryTracks: List<Track>
    ): Pair<String, List<Track>> {
        val trimmed = rawContent.trim()
        if (trimmed.startsWith("{")) {
            val parsed = runCatching { json.decodeFromString<ExportedPlaylistJson>(trimmed) }.getOrNull()
            if (parsed != null) {
                val matched = parsed.tracks.mapNotNull { ref ->
                    findBestMatch(ref.filePath, ref.title, ref.artist, libraryTracks)
                }.distinctBy { it.id }
                return parsed.name.ifBlank { fallbackName } to matched
            }
        }

        // Parse M3U / M3U8
        var playlistName = fallbackName
        var pendingExtInfo: String? = null
        val matched = mutableListOf<Track>()

        for (line in trimmed.lines()) {
            val l = line.trim()
            if (l.isBlank()) continue
            when {
                l.startsWith("#PLAYLIST:", ignoreCase = true) -> {
                    playlistName = l.substringAfter(":").trim().ifBlank { fallbackName }
                }
                l.startsWith("#EXTINF:", ignoreCase = true) -> {
                    pendingExtInfo = l.substringAfter(",").trim()
                }
                l.startsWith("#") -> Unit
                else -> {
                    val parts = pendingExtInfo?.split(" - ", limit = 2)
                    val artistHint = parts?.getOrNull(0)?.trim().orEmpty()
                    val titleHint = parts?.getOrNull(1)?.trim().orEmpty()
                    val found = findBestMatch(l, titleHint, artistHint, libraryTracks)
                    if (found != null) matched += found
                    pendingExtInfo = null
                }
            }
        }

        return playlistName to matched.distinctBy { it.id }
    }

    private fun findBestMatch(
        pathOrUri: String,
        titleHint: String,
        artistHint: String,
        libraryTracks: List<Track>
    ): Track? {
        val fileName = pathOrUri.substringAfterLast('/').substringAfterLast('\\')
        return libraryTracks.firstOrNull {
            it.filePath.equals(pathOrUri, ignoreCase = true) ||
                it.contentUri == pathOrUri
        } ?: libraryTracks.firstOrNull {
            fileName.isNotBlank() && it.filePath.endsWith(fileName, ignoreCase = true)
        } ?: libraryTracks.firstOrNull {
            titleHint.isNotBlank() &&
                it.title.equals(titleHint, ignoreCase = true) &&
                (artistHint.isBlank() || it.artist.contains(artistHint, ignoreCase = true))
        }
    }
}

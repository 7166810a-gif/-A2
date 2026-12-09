package com.example.audio

import com.example.data.model.LrcLine

object LrcParser {

    private val timeTagRegex = Regex("""\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?]""")

    fun isSyncedLrc(rawContent: String): Boolean {
        return timeTagRegex.containsMatchIn(rawContent)
    }

    fun parseLrc(rawContent: String): List<LrcLine> {
        if (rawContent.isBlank()) return emptyList()
        val lines = mutableListOf<LrcLine>()

        for (rawLine in rawContent.lines()) {
            val matches = timeTagRegex.findAll(rawLine).toList()
            if (matches.isEmpty()) continue

            val text = rawLine.replace(timeTagRegex, "").trim()
            if (text.isBlank()) continue

            for (match in matches) {
                val minutes = match.groupValues[1].toLongOrNull() ?: 0L
                val seconds = match.groupValues[2].toLongOrNull() ?: 0L
                val fracStr = match.groupValues[3]
                val millis = when (fracStr.length) {
                    0 -> 0L
                    1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
                    2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
                    else -> fracStr.take(3).toLongOrNull() ?: 0L
                }
                val totalMs = minutes * 60_000L + seconds * 1000L + millis
                lines += LrcLine(timeMs = totalMs, text = text)
            }
        }
        return lines.sortedBy { it.timeMs }
    }

    fun findActiveLineIndex(lines: List<LrcLine>, positionMs: Long): Int {
        if (lines.isEmpty()) return -1
        var active = -1
        for (i in lines.indices) {
            if (lines[i].timeMs <= positionMs + 150L) {
                active = i
            } else {
                break
            }
        }
        return active
    }

    fun extractPlainLyrics(rawContent: String): String {
        if (rawContent.isBlank()) return ""
        return rawContent.lines()
            .map { it.replace(timeTagRegex, "").trim() }
            .filter { line ->
                line.isNotBlank() && !line.matches(Regex("""^\[(ti|ar|al|by|offset):.*]$""", RegexOption.IGNORE_CASE))
            }
            .joinToString("\n")
    }

    fun findMatchingSnippet(rawContent: String, query: String): String? {
        if (rawContent.isBlank() || query.isBlank()) return null
        val q = query.trim().lowercase()
        val plainLines = extractPlainLyrics(rawContent).lines()
        return plainLines.firstOrNull { it.lowercase().contains(q) }
    }
}

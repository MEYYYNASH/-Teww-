package com.example.data

import java.net.URLDecoder

data class ParsedTrackEntry(
    val title: String,
    val artist: String
)

/**
 * Port of AURIX.html's tracklist parser supporting:
 * 1. M3U / M3U8 playlists (#EXTINF)
 * 2. Spotify CSV exports (Track Name / Artist Name columns)
 * 3. Plain text lines formatted as "Title - Artist"
 */
object TracklistParser {

    fun normalizeForMatch(input: String): String {
        val ignored = " -_.,()[]'’\"!?&/:;+"
        return input.lowercase().filter { it !in ignored }
    }

    fun parse(raw: String): List<ParsedTrackEntry> {
        val lines = raw.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) return emptyList()

        // M3U / M3U8 format
        val isM3u = lines.any { it.startsWith("#EXTINF", ignoreCase = true) } ||
            lines.first().startsWith("#EXTM3U", ignoreCase = true)
        if (isM3u) {
            val out = mutableListOf<ParsedTrackEntry>()
            var pending: ParsedTrackEntry? = null
            for (line in lines) {
                when {
                    line.startsWith("#EXTINF", ignoreCase = true) -> {
                        val afterComma = line.substringAfter(',', "").trim()
                        pending = splitArtistTitle(afterComma)
                    }
                    !line.startsWith("#") -> {
                        val entry = pending ?: run {
                            val file = decodeSafe(line.substringAfterLast('/').substringAfterLast('\\'))
                                .substringBeforeLast('.')
                            splitArtistTitle(file)
                        }
                        if (entry.title.isNotBlank()) out.add(entry)
                        pending = null
                    }
                }
            }
            pending?.takeIf { it.title.isNotBlank() }?.let { out.add(it) }
            return out
        }

        // Spotify / generic CSV format
        val headerCells = parseCsvCells(lines.first()).map { it.lowercase().trim() }
        val titleIdx = headerCells.indexOfFirst {
            it.contains("track name") || it == "title" || it == "name"
        }
        val artistIdx = headerCells.indexOfFirst { it.contains("artist") }
        if (titleIdx >= 0) {
            return lines.drop(1).mapNotNull { row ->
                val cols = parseCsvCells(row)
                val title = cols.getOrNull(titleIdx)?.trim().orEmpty()
                if (title.isBlank()) return@mapNotNull null
                val artist = if (artistIdx >= 0) {
                    cols.getOrNull(artistIdx)?.substringBefore(';')?.trim().orEmpty()
                } else ""
                ParsedTrackEntry(title = title, artist = artist)
            }
        }

        // Plain "Title - Artist" lines
        return lines.mapNotNull { line ->
            val parts = line.split(" - ")
            val title = parts.firstOrNull()?.trim().orEmpty()
            if (title.isBlank()) return@mapNotNull null
            val artist = parts.drop(1).joinToString(" - ").trim()
            ParsedTrackEntry(title = title, artist = artist)
        }
    }

    private fun splitArtistTitle(raw: String): ParsedTrackEntry {
        val parts = raw.split(" - ")
        return if (parts.size > 1) {
            ParsedTrackEntry(
                title = parts.drop(1).joinToString(" - ").trim(),
                artist = parts.first().trim()
            )
        } else {
            ParsedTrackEntry(title = raw.trim(), artist = "")
        }
    }

    private fun parseCsvCells(line: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        for (ch in line) {
            when {
                ch == '"' -> inQuotes = !inQuotes
                ch == ',' && !inQuotes -> {
                    result.add(current.toString())
                    current.clear()
                }
                else -> current.append(ch)
            }
        }
        result.add(current.toString())
        return result
    }

    private fun decodeSafe(value: String): String =
        runCatching { URLDecoder.decode(value, "UTF-8") }.getOrDefault(value)
}

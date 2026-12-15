package com.example.data

data class LyricLine(
    val timeMs: Long?, // null for unsynced plain lyrics
    val text: String
)

data class ParsedLyrics(
    val lines: List<LyricLine>,
    val isSynced: Boolean
)

/**
 * Parses standard timestamped `.lrc` lyrics (`[mm:ss.xx]` / `[mm:ss.xxx]` / `[mm:ss]`)
 * as well as plain multi-line lyrics.
 */
object LyricsParser {
    private val TIMESTAMP_REGEX = Regex("\\[(\\d{1,3}):(\\d{2})(?:[.:](\\d{1,3}))?]")
    private val META_TAG_REGEX = Regex("^\\[(?:ti|ar|al|by|offset|re|ve|length):.*]$", RegexOption.IGNORE_CASE)

    fun parse(raw: String?): ParsedLyrics {
        if (raw.isNullOrBlank()) return ParsedLyrics(emptyList(), isSynced = false)

        val synced = mutableListOf<LyricLine>()
        val plain = mutableListOf<LyricLine>()

        for (rawLine in raw.lineSequence()) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) continue
            if (META_TAG_REGEX.matches(trimmed)) continue

            val matches = TIMESTAMP_REGEX.findAll(trimmed).toList()
            if (matches.isNotEmpty()) {
                val lyricText = TIMESTAMP_REGEX.replace(trimmed, "").trim()
                if (lyricText.isEmpty()) continue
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
                    val totalMs = minutes * 60_000L + seconds * 1_000L + millis
                    synced.add(LyricLine(timeMs = totalMs, text = lyricText))
                }
            } else {
                plain.add(LyricLine(timeMs = null, text = trimmed))
            }
        }

        return if (synced.isNotEmpty()) {
            ParsedLyrics(lines = synced.sortedBy { it.timeMs ?: 0L }, isSynced = true)
        } else {
            ParsedLyrics(lines = plain, isSynced = false)
        }
    }

    fun findActiveLineIndex(lines: List<LyricLine>, positionMs: Long): Int {
        if (lines.isEmpty()) return -1
        var active = -1
        for (i in lines.indices) {
            val t = lines[i].timeMs ?: continue
            if (t <= positionMs + 150L) {
                active = i
            } else {
                break
            }
        }
        return active
    }
}

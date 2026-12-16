package com.example.data

import java.text.BreakIterator
import java.util.Locale

data class LyricWord(
    val startTimeMs: Long,
    val endTimeMs: Long?,
    val text: String
)

data class LyricLine(
    val timeMs: Long?, // null for unsynced plain lyrics
    val text: String,
    val words: List<LyricWord> = emptyList()
)

data class ParsedLyrics(
    val lines: List<LyricLine>,
    val isSynced: Boolean
)

/**
 * Parses standard timestamped `.lrc` lyrics (`[mm:ss.xx]` / `[mm:ss.xxx]` / `[mm:ss]`),
 * enhanced word-level karaoke `<mm:ss.xx>` tags, `[offset:+/-ms]` synchronization tags,
 * manual timing offset adjustments, and plain multi-line lyrics.
 * Also provides grapheme-cluster-safe splitting so Khmer vowel & subscript clusters never split.
 */
object LyricsParser {
    private val TIMESTAMP_REGEX = Regex("\\[(\\d{1,3}):(\\d{2})(?:[.:](\\d{1,3}))?]")
    private val WORD_TAG_REGEX = Regex("<(\\d{1,3}):(\\d{2})(?:[.:](\\d{1,3}))?>")
    private val OFFSET_TAG_REGEX = Regex("^\\[offset:\\s*([+-]?\\d+)\\s*]$", RegexOption.IGNORE_CASE)
    private val META_TAG_REGEX = Regex("^\\[(?:ti|ar|al|by|offset|re|ve|length|au):.*]$", RegexOption.IGNORE_CASE)

    fun hasSyncedTimestamps(raw: String?): Boolean {
        if (raw.isNullOrBlank()) return false
        return TIMESTAMP_REGEX.containsMatchIn(raw)
    }

    fun lyricsTagLabel(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        return if (hasSyncedTimestamps(raw)) "LRC" else "LYRICS"
    }

    fun parse(raw: String?): ParsedLyrics {
        if (raw.isNullOrBlank()) return ParsedLyrics(emptyList(), isSynced = false)

        val synced = mutableListOf<LyricLine>()
        val plain = mutableListOf<LyricLine>()
        var offsetMs = 0L

        for (rawLine in raw.lineSequence()) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) continue

            val offsetMatch = OFFSET_TAG_REGEX.matchEntire(trimmed)
            if (offsetMatch != null) {
                offsetMs = offsetMatch.groupValues[1].toLongOrNull() ?: 0L
                continue
            }
            if (META_TAG_REGEX.matches(trimmed)) continue

            val matches = TIMESTAMP_REGEX.findAll(trimmed).toList()
            if (matches.isNotEmpty()) {
                val rawBody = TIMESTAMP_REGEX.replace(trimmed, "").trim()
                val cleanText = WORD_TAG_REGEX.replace(rawBody, "").replace(Regex("\\s{2,}"), " ").trim()
                if (cleanText.isEmpty()) continue

                for (match in matches) {
                    val lineTimeMs = parseTimeGroup(
                        match.groupValues[1],
                        match.groupValues[2],
                        match.groupValues[3],
                        offsetMs
                    )
                    val parsedWords = parseWordKaraokeTags(rawBody, lineTimeMs, offsetMs)
                    synced.add(LyricLine(timeMs = lineTimeMs, text = cleanText, words = parsedWords))
                }
            } else {
                val cleanPlain = WORD_TAG_REGEX.replace(trimmed, "").trim()
                if (cleanPlain.isNotEmpty()) {
                    plain.add(LyricLine(timeMs = null, text = cleanPlain))
                }
            }
        }

        return if (synced.isNotEmpty()) {
            ParsedLyrics(lines = synced.sortedBy { it.timeMs ?: 0L }, isSynced = true)
        } else {
            ParsedLyrics(lines = plain, isSynced = false)
        }
    }

    private fun parseTimeGroup(minStr: String, secStr: String, fracStr: String, offsetMs: Long): Long {
        val minutes = minStr.toLongOrNull() ?: 0L
        val seconds = secStr.toLongOrNull() ?: 0L
        val millis = when (fracStr.length) {
            0 -> 0L
            1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
            2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
            else -> fracStr.take(3).toLongOrNull() ?: 0L
        }
        return (minutes * 60_000L + seconds * 1_000L + millis - offsetMs).coerceAtLeast(0L)
    }

    private fun parseWordKaraokeTags(rawBody: String, lineStartMs: Long, offsetMs: Long): List<LyricWord> {
        val tagMatches = WORD_TAG_REGEX.findAll(rawBody).toList()
        if (tagMatches.isEmpty()) return emptyList()

        val result = mutableListOf<LyricWord>()
        // Optional leading text before the first <mm:ss.xx> tag
        val firstRange = tagMatches.first().range
        if (firstRange.first > 0) {
            val lead = rawBody.substring(0, firstRange.first)
            if (lead.isNotBlank()) {
                val firstTagTime = parseTimeGroup(
                    tagMatches.first().groupValues[1],
                    tagMatches.first().groupValues[2],
                    tagMatches.first().groupValues[3],
                    offsetMs
                )
                result.add(LyricWord(lineStartMs, firstTagTime, lead))
            }
        }

        for (i in tagMatches.indices) {
            val m = tagMatches[i]
            val startMs = parseTimeGroup(m.groupValues[1], m.groupValues[2], m.groupValues[3], offsetMs)
            val textStart = m.range.last + 1
            val textEnd = if (i + 1 < tagMatches.size) tagMatches[i + 1].range.first else rawBody.length
            val segment = if (textStart <= textEnd) rawBody.substring(textStart, textEnd) else ""
            val endMs = if (i + 1 < tagMatches.size) {
                val next = tagMatches[i + 1]
                parseTimeGroup(next.groupValues[1], next.groupValues[2], next.groupValues[3], offsetMs)
            } else null
            if (segment.isNotEmpty()) {
                result.add(LyricWord(startTimeMs = startMs, endTimeMs = endMs, text = segment))
            }
        }
        return result
    }

    fun findActiveLineIndex(
        lines: List<LyricLine>,
        positionMs: Long,
        manualOffsetMs: Long = 0L
    ): Int {
        if (lines.isEmpty()) return -1
        val adjustedPos = (positionMs + manualOffsetMs).coerceAtLeast(0L)
        var active = -1
        for (i in lines.indices) {
            val t = lines[i].timeMs ?: continue
            if (t <= adjustedPos + 140L) {
                active = i
            } else {
                break
            }
        }
        return active
    }

    /**
     * Computes a smooth 0f..1f progress fraction across the currently active lyric line.
     * Uses enhanced word-level `<mm:ss.xx>` karaoke timestamps when present, and falls back
     * to interpolating between the active line's start timestamp and the next line's timestamp.
     */
    fun computeLineProgress(
        lines: List<LyricLine>,
        activeIndex: Int,
        positionMs: Long,
        manualOffsetMs: Long = 0L
    ): Float {
        val line = lines.getOrNull(activeIndex) ?: return 0f
        val startMs = line.timeMs ?: return 1f
        val adjustedPos = (positionMs + manualOffsetMs).coerceAtLeast(0L)
        val nextStartMs = lines.getOrNull(activeIndex + 1)?.timeMs
        val lineDuration = ((nextStartMs ?: (startMs + 3600L)) - startMs).coerceIn(700L, 12_000L)

        if (line.words.isNotEmpty()) {
            val totalChars = line.words.sumOf { it.text.length }.coerceAtLeast(1)
            var accumulatedChars = 0f
            for (idx in line.words.indices) {
                val w = line.words[idx]
                val wEnd = w.endTimeMs ?: (nextStartMs ?: (w.startTimeMs + 500L))
                if (adjustedPos >= wEnd) {
                    accumulatedChars += w.text.length
                } else if (adjustedPos >= w.startTimeMs) {
                    val dur = (wEnd - w.startTimeMs).coerceAtLeast(80L)
                    val frac = ((adjustedPos - w.startTimeMs).toFloat() / dur.toFloat()).coerceIn(0f, 1f)
                    accumulatedChars += w.text.length * frac
                    break
                } else {
                    break
                }
            }
            return (accumulatedChars / totalChars.toFloat()).coerceIn(0f, 1f)
        }

        val elapsed = (adjustedPos - startMs).coerceAtLeast(0L)
        // Slight ease finish so lines complete right before the next cue
        val effectiveDur = (lineDuration * 0.90f).coerceAtLeast(500f)
        return (elapsed.toFloat() / effectiveDur).coerceIn(0f, 1f)
    }

    /**
     * Splits text into grapheme clusters using ICU/JDK BreakIterator so Khmer subscript consonants
     * (ជើងអក្សរ, U+17D2 + consonant), dependent vowels, and diacritic stacks NEVER split mid-cluster.
     */
    fun splitGraphemeClusters(text: String): List<String> {
        if (text.isEmpty()) return emptyList()
        val iterator = BreakIterator.getCharacterInstance(Locale.ROOT)
        iterator.setText(text)
        val rawClusters = mutableListOf<String>()
        var start = iterator.first()
        var end = iterator.next()
        while (end != BreakIterator.DONE) {
            rawClusters.add(text.substring(start, end))
            start = end
            end = iterator.next()
        }
        // Extra safety pass for Khmer coeng (U+17D2) & combining marks on older Android ICU builds
        val merged = mutableListOf<String>()
        var i = 0
        while (i < rawClusters.size) {
            val sb = StringBuilder(rawClusters[i])
            while (i + 1 < rawClusters.size && shouldAttachToPreviousKhmerCluster(sb, rawClusters[i + 1])) {
                i++
                sb.append(rawClusters[i])
            }
            merged.add(sb.toString())
            i++
        }
        return merged
    }

    private fun shouldAttachToPreviousKhmerCluster(current: CharSequence, next: String): Boolean {
        if (current.isEmpty() || next.isEmpty()) return false
        val lastChar = current[current.length - 1].code
        val firstNext = next[0].code
        // Previous ended with Khmer Coeng (U+17D2) -> must attach following consonant
        if (lastChar == 0x17D2) return true
        // Next starts with Khmer Coeng, dependent vowel (U+17B6..U+17C5), or sign (U+17C6..U+17D3, U+17DD)
        if (firstNext == 0x17D2 || firstNext in 0x17B6..0x17D3 || firstNext == 0x17DD) return true
        // Zero-width joiner
        if (lastChar == 0x200D || firstNext == 0x200D) return true
        return false
    }
}

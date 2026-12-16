package com.example.data

import com.example.data.local.SongEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.abs

data class ArtistStat(
    val artist: String,
    val seconds: Long,
    val playCount: Int
)

data class FormatStat(
    val label: String,
    val count: Int,
    val share: Float
)

data class MonthlyRecapStat(
    val monthKey: String,
    val monthLabel: String,
    val totalSeconds: Long,
    val activeDays: Int
)

data class ListeningWrappedSummary(
    val totalSeconds: Long = 0L,
    val todaySeconds: Long = 0L,
    val currentStreakDays: Int = 0,
    val longestStreakDays: Int = 0,
    val totalPlays: Int = 0,
    val khmerTracksSeconds: Long = 0L,
    val globalTracksSeconds: Long = 0L,
    val peakHour: Int = 20,
    val peakHourLabel: String = "Evening Vibes",
    val topArtists: List<ArtistStat> = emptyList(),
    val topTrack: SongEntity? = null,
    val formatBreakdown: List<FormatStat> = emptyList(),
    val monthlyRecaps: List<MonthlyRecapStat> = emptyList(),
    val uniqueArtistsCount: Int = 0
) {
    val totalMinutes: Long get() = totalSeconds / 60L
    val todayMinutes: Long get() = todaySeconds / 60L
    val khmerShare: Float
        get() {
            val total = khmerTracksSeconds + globalTracksSeconds
            return if (total > 0L) khmerTracksSeconds.toFloat() / total.toFloat() else 0f
        }
}

data class DailyMix(
    val id: String,
    val title: String,
    val khmerSubtitle: String,
    val moodTag: String,
    val accentHue: Float,
    val songs: List<SongEntity>
)

data class ListeningStatsSnapshot(
    val totalSeconds: Long = 0L,
    val totalPlays: Int = 0,
    val khmerSeconds: Long = 0L,
    val globalSeconds: Long = 0L,
    val dailySeconds: Map<String, Long> = emptyMap(),
    val artistSeconds: Map<String, Long> = emptyMap(),
    val artistPlays: Map<String, Int> = emptyMap(),
    val trackSeconds: Map<Long, Long> = emptyMap(),
    val hourSeconds: List<Long> = List(24) { 0L }
)

/**
 * Local JSON persistence store for TEWW Listening Wrapped & Stats Dashboard.
 * Records active playback seconds, daily streaks, artist rankings, hour histogram,
 * and Khmer vs. international listening split without any cloud account or tracking SDK.
 */
class ListeningStatsStore(private val storageFile: File) {

    private var snapshot: ListeningStatsSnapshot = loadSnapshot()
    private val _snapshotFlow = MutableStateFlow(snapshot)
    val snapshotFlow: StateFlow<ListeningStatsSnapshot> = _snapshotFlow.asStateFlow()

    @Synchronized
    fun recordPlayStarted(song: SongEntity, dayKey: String = todayKey()) {
        val artistKey = song.artist.trim().ifBlank { "Unknown Artist" }
        val updatedArtistPlays = snapshot.artistPlays.toMutableMap().apply {
            this[artistKey] = (this[artistKey] ?: 0) + 1
        }
        val updatedDaily = snapshot.dailySeconds.toMutableMap().apply {
            if (!containsKey(dayKey)) this[dayKey] = 0L
        }
        snapshot = snapshot.copy(
            totalPlays = snapshot.totalPlays + 1,
            artistPlays = updatedArtistPlays,
            dailySeconds = updatedDaily
        )
        _snapshotFlow.value = snapshot
        saveSnapshot(snapshot)
    }

    @Synchronized
    fun recordListeningTick(
        song: SongEntity,
        deltaSeconds: Int = 5,
        dayKey: String = todayKey(),
        hourOfDay: Int = LocalTime.now().hour,
        persistNow: Boolean = true
    ) {
        if (deltaSeconds <= 0) return
        val inc = deltaSeconds.toLong()
        val artistKey = song.artist.trim().ifBlank { "Unknown Artist" }
        val isKhmer = isKhmerSong(song)
        val safeHour = hourOfDay.coerceIn(0, 23)

        val updatedDaily = snapshot.dailySeconds.toMutableMap().apply {
            this[dayKey] = (this[dayKey] ?: 0L) + inc
        }
        val updatedArtistSec = snapshot.artistSeconds.toMutableMap().apply {
            this[artistKey] = (this[artistKey] ?: 0L) + inc
        }
        val updatedTrackSec = if (song.id > 0L) {
            snapshot.trackSeconds.toMutableMap().apply {
                this[song.id] = (this[song.id] ?: 0L) + inc
            }
        } else {
            snapshot.trackSeconds
        }
        val updatedHours = snapshot.hourSeconds.toMutableList().also { list ->
            while (list.size < 24) list.add(0L)
            list[safeHour] = list[safeHour] + inc
        }

        snapshot = snapshot.copy(
            totalSeconds = snapshot.totalSeconds + inc,
            khmerSeconds = snapshot.khmerSeconds + if (isKhmer) inc else 0L,
            globalSeconds = snapshot.globalSeconds + if (!isKhmer) inc else 0L,
            dailySeconds = updatedDaily,
            artistSeconds = updatedArtistSec,
            trackSeconds = updatedTrackSec,
            hourSeconds = updatedHours
        )
        _snapshotFlow.value = snapshot
        if (persistNow) {
            saveSnapshot(snapshot)
        }
    }

    @Synchronized
    fun clearStats() {
        snapshot = ListeningStatsSnapshot()
        _snapshotFlow.value = snapshot
        runCatching { storageFile.delete() }
    }

    private fun loadSnapshot(): ListeningStatsSnapshot = runCatching {
        if (!storageFile.exists()) return ListeningStatsSnapshot()
        val raw = storageFile.readText()
        if (raw.isBlank()) return ListeningStatsSnapshot()
        val root = JSONObject(raw)

        val dailyMap = mutableMapOf<String, Long>()
        root.optJSONObject("dailySeconds")?.let { obj ->
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                dailyMap[k] = obj.optLong(k, 0L)
            }
        }

        val artistSecMap = mutableMapOf<String, Long>()
        root.optJSONObject("artistSeconds")?.let { obj ->
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                artistSecMap[k] = obj.optLong(k, 0L)
            }
        }

        val artistPlayMap = mutableMapOf<String, Int>()
        root.optJSONObject("artistPlays")?.let { obj ->
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                artistPlayMap[k] = obj.optInt(k, 0)
            }
        }

        val trackSecMap = mutableMapOf<Long, Long>()
        root.optJSONObject("trackSeconds")?.let { obj ->
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                k.toLongOrNull()?.let { id -> trackSecMap[id] = obj.optLong(k, 0L) }
            }
        }

        val hoursArr = root.optJSONArray("hourSeconds")
        val hours = List(24) { idx ->
            hoursArr?.optLong(idx, 0L) ?: 0L
        }

        ListeningStatsSnapshot(
            totalSeconds = root.optLong("totalSeconds", 0L),
            totalPlays = root.optInt("totalPlays", 0),
            khmerSeconds = root.optLong("khmerSeconds", 0L),
            globalSeconds = root.optLong("globalSeconds", 0L),
            dailySeconds = dailyMap,
            artistSeconds = artistSecMap,
            artistPlays = artistPlayMap,
            trackSeconds = trackSecMap,
            hourSeconds = hours
        )
    }.getOrDefault(ListeningStatsSnapshot())

    private fun saveSnapshot(data: ListeningStatsSnapshot) {
        runCatching {
            storageFile.parentFile?.mkdirs()
            val root = JSONObject().apply {
                put("totalSeconds", data.totalSeconds)
                put("totalPlays", data.totalPlays)
                put("khmerSeconds", data.khmerSeconds)
                put("globalSeconds", data.globalSeconds)
                put("dailySeconds", JSONObject().apply {
                    data.dailySeconds.entries
                        .sortedByDescending { it.key }
                        .take(180)
                        .forEach { (k, v) -> put(k, v) }
                })
                put("artistSeconds", JSONObject().apply {
                    data.artistSeconds.entries
                        .sortedByDescending { it.value }
                        .take(120)
                        .forEach { (k, v) -> put(k, v) }
                })
                put("artistPlays", JSONObject().apply {
                    data.artistPlays.entries
                        .sortedByDescending { it.value }
                        .take(120)
                        .forEach { (k, v) -> put(k, v) }
                })
                put("trackSeconds", JSONObject().apply {
                    data.trackSeconds.entries
                        .sortedByDescending { it.value }
                        .take(200)
                        .forEach { (k, v) -> put(k.toString(), v) }
                })
                put("hourSeconds", org.json.JSONArray(data.hourSeconds))
            }
            storageFile.writeText(root.toString())
        }
    }

    companion object {
        fun todayKey(): String = LocalDate.now().toString()

        fun isKhmerSong(song: SongEntity): Boolean {
            return containsKhmerScript(song.title) ||
                containsKhmerScript(song.artist) ||
                containsKhmerScript(song.album) ||
                containsKhmerScript(song.lyricsText.orEmpty()) ||
                song.genre.contains("khmer", ignoreCase = true) ||
                song.genre.contains("cambodia", ignoreCase = true)
        }

        fun containsKhmerScript(text: String): Boolean =
            text.any { ch -> ch in '\u1780'..'\u17FF' }

        fun buildWrappedSummary(
            snap: ListeningStatsSnapshot,
            librarySongs: List<SongEntity>,
            todayKey: String = todayKey()
        ): ListeningWrappedSummary {
            val todaySec = snap.dailySeconds[todayKey] ?: 0L
            val activeDays = snap.dailySeconds.filterValues { it >= 10L }.keys
            val (currentStreak, longestStreak) = computeStreaks(activeDays, todayKey)

            val combinedArtistNames = (snap.artistSeconds.keys + snap.artistPlays.keys +
                librarySongs.mapNotNull { it.artist.trim().takeIf(String::isNotEmpty) }).toSet()

            val topArtists = snap.artistSeconds.entries
                .sortedByDescending { it.value }
                .take(5)
                .map { (artist, sec) ->
                    ArtistStat(
                        artist = artist,
                        seconds = sec,
                        playCount = snap.artistPlays[artist] ?: librarySongs
                            .filter { it.artist.equals(artist, ignoreCase = true) }
                            .sumOf { it.playCount }
                    )
                }
                .ifEmpty {
                    librarySongs
                        .groupBy { it.artist.ifBlank { "Unknown Artist" } }
                        .map { (artist, tracks) ->
                            ArtistStat(
                                artist = artist,
                                seconds = tracks.sumOf { (it.durationMs / 1000L) * it.playCount.coerceAtLeast(0) },
                                playCount = tracks.sumOf { it.playCount }
                            )
                        }
                        .filter { it.playCount > 0 }
                        .sortedByDescending { it.playCount }
                        .take(5)
                }

            val topTrack = snap.trackSeconds.entries
                .sortedByDescending { it.value }
                .firstNotNullOfOrNull { (id, _) -> librarySongs.firstOrNull { it.id == id } }
                ?: librarySongs.filter { it.playCount > 0 }.maxByOrNull { it.playCount }
                ?: librarySongs.firstOrNull { it.isLiked }

            val peakIdx = snap.hourSeconds.indices.maxByOrNull { snap.hourSeconds[it] } ?: 20
            val peakLabel = when (peakIdx) {
                in 5..11 -> "Morning Listener · ${String.format(java.util.Locale.US, "%02d:00", peakIdx)}"
                in 12..16 -> "Afternoon Flow · ${String.format(java.util.Locale.US, "%02d:00", peakIdx)}"
                in 17..20 -> "Golden Hour · ${String.format(java.util.Locale.US, "%02d:00", peakIdx)}"
                else -> "Night Owl · ${String.format(java.util.Locale.US, "%02d:00", peakIdx)}"
            }

            val totalLibraryCount = librarySongs.size.coerceAtLeast(1)
            val formatBreakdown = librarySongs
                .groupBy { it.formatLabel.uppercase().ifBlank { "AUDIO" } }
                .entries
                .sortedByDescending { it.value.size }
                .take(4)
                .map { (label, group) ->
                    FormatStat(
                        label = label,
                        count = group.size,
                        share = group.size.toFloat() / totalLibraryCount.toFloat()
                    )
                }

            val totalPlaysComputed = maxOf(snap.totalPlays, librarySongs.sumOf { it.playCount })
            val uniqueArtists = maxOf(combinedArtistNames.size, topArtists.size)

            val monthlyRecaps = snap.dailySeconds.entries
                .mapNotNull { (dayKey, secs) ->
                    val parsed = runCatching { LocalDate.parse(dayKey) }.getOrNull() ?: return@mapNotNull null
                    val monthKey = dayKey.take(7)
                    Triple(monthKey, parsed, secs)
                }
                .groupBy { it.first }
                .entries
                .sortedByDescending { it.key }
                .take(6)
                .map { (monthKey, entries) ->
                    val sampleDate = entries.first().second
                    val monthTitle = sampleDate.month.name.lowercase()
                        .replaceFirstChar { it.uppercase() }
                        .take(3) + " " + sampleDate.year
                    MonthlyRecapStat(
                        monthKey = monthKey,
                        monthLabel = monthTitle,
                        totalSeconds = entries.sumOf { it.third },
                        activeDays = entries.count { it.third >= 10L }
                    )
                }

            return ListeningWrappedSummary(
                totalSeconds = snap.totalSeconds,
                todaySeconds = todaySec,
                currentStreakDays = currentStreak,
                longestStreakDays = longestStreak,
                totalPlays = totalPlaysComputed,
                khmerTracksSeconds = snap.khmerSeconds,
                globalTracksSeconds = snap.globalSeconds,
                peakHour = peakIdx,
                peakHourLabel = peakLabel,
                topArtists = topArtists,
                topTrack = topTrack,
                formatBreakdown = formatBreakdown,
                monthlyRecaps = monthlyRecaps,
                uniqueArtistsCount = uniqueArtists
            )
        }

        fun computeStreaks(
            activeDayKeys: Set<String>,
            todayKey: String = todayKey()
        ): Pair<Int, Int> {
            if (activeDayKeys.isEmpty()) return 0 to 0
            val parsedDates = activeDayKeys
                .mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }
                .toSortedSet()
            if (parsedDates.isEmpty()) return 0 to 0

            val today = runCatching { LocalDate.parse(todayKey) }.getOrNull() ?: LocalDate.now()

            // Longest consecutive streak
            var longest = 0
            var run = 0
            var prevDate: LocalDate? = null
            for (d in parsedDates) {
                run = if (prevDate != null && prevDate.plusDays(1) == d) run + 1 else 1
                if (run > longest) longest = run
                prevDate = d
            }

            // Current streak ending today or yesterday
            var cursor = when {
                today in parsedDates -> today
                today.minusDays(1) in parsedDates -> today.minusDays(1)
                else -> return 0 to longest
            }
            var current = 0
            while (cursor in parsedDates) {
                current++
                cursor = cursor.minusDays(1)
            }
            return current to maxOf(longest, current)
        }
    }
}

/**
 * Generates personalized offline Daily Mixes & Mood Playlists from library metadata and play history.
 */
object SmartMixGenerator {

    fun generateMixes(
        songs: List<SongEntity>,
        nowHour: Int = LocalTime.now().hour
    ): List<DailyMix> {
        if (songs.isEmpty()) return emptyList()
        val mixes = mutableListOf<DailyMix>()

        // 1. Daily Rotation: balanced blend of liked, most played, and under-played discoveries
        val likedAndPlayed = songs
            .sortedWith(
                compareByDescending<SongEntity> { it.isLiked }
                    .thenByDescending { it.playCount }
                    .thenByDescending { it.lastPlayedAt }
            )
            .take(8)
        val freshPicks = songs
            .filter { song -> likedAndPlayed.none { it.id == song.id } }
            .sortedBy { it.playCount }
            .take(7)
        val rotation = (likedAndPlayed + freshPicks).distinctBy { it.id }.take(15)
        if (rotation.isNotEmpty()) {
            mixes += DailyMix(
                id = "mix_daily_rotation",
                title = "Daily Rotation",
                khmerSubtitle = "ចម្រៀងប្រចាំថ្ងៃ",
                moodTag = "PERSONALIZED · ${rotation.size} TRACKS",
                accentHue = rotation.firstOrNull()?.hue ?: 218f,
                songs = rotation
            )
        }

        // 2. Khmer Vibes (ខ្មែរ)
        val khmerSongs = songs.filter { ListeningStatsStore.isKhmerSong(it) }
        if (khmerSongs.isNotEmpty()) {
            mixes += DailyMix(
                id = "mix_khmer_vibes",
                title = "Khmer Vibes",
                khmerSubtitle = "បទចម្រៀងខ្មែរ ពិរោះៗ",
                moodTag = "ខ្មែរ CURATED · ${khmerSongs.size} TRACKS",
                accentHue = 32f,
                songs = khmerSongs.sortedByDescending { it.isLiked || it.playCount > 0 }.take(20)
            )
        }

        // 3. Time-of-Day Adaptive Mood Mix
        val (moodId, moodTitle, moodKh, moodTag, moodHue) = when (nowHour) {
            in 5..11 -> listOf("mix_morning", "Morning Lift", "ថាមពលពេលព្រឹក", "SUNRISE ENERGY", 44f)
            in 12..17 -> listOf("mix_focus", "Afternoon Flow", "ផ្តោតអារម្មណ៍ពេលថ្ងៃ", "DAYLIGHT GROOVE", 192f)
            in 18..21 -> listOf("mix_evening", "Golden Hour", "សម្រាកពេលល្ងាច", "SUNSET DRIVE", 18f)
            else -> listOf("mix_night", "Late Night Chill", "សម្រាកពេលយប់ស្ងាត់", "MIDNIGHT LOUNGE", 268f)
        }
        val moodSongs = when (nowHour) {
            in 22..23, in 0..4 -> songs.sortedWith(
                compareByDescending<SongEntity> {
                    it.genre.contains("chill", true) ||
                        it.genre.contains("acoustic", true) ||
                        it.genre.contains("ambient", true) ||
                        it.genre.contains("ballad", true) ||
                        it.genre.contains("lofi", true)
                }.thenByDescending { it.durationMs }
            )
            in 5..11 -> songs.sortedWith(
                compareByDescending<SongEntity> {
                    it.genre.contains("pop", true) ||
                        it.genre.contains("dance", true) ||
                        it.genre.contains("rock", true) ||
                        it.isLiked
                }.thenBy { abs(it.durationMs - 210_000L) }
            )
            else -> songs.sortedByDescending { it.playCount * 2 + if (it.isLiked) 3 else 0 }
        }.take(16)
        if (moodSongs.isNotEmpty()) {
            mixes += DailyMix(
                id = moodId as String,
                title = moodTitle as String,
                khmerSubtitle = moodKh as String,
                moodTag = "$moodTag · ${moodSongs.size} TRACKS",
                accentHue = moodHue as Float,
                songs = moodSongs
            )
        }

        // 4. Forgotten Gems (songs not played recently or with <= 1 play)
        val gems = songs
            .filter { it.playCount <= 1 || it.lastPlayedAt == 0L }
            .sortedBy { it.lastPlayedAt }
            .take(15)
        if (gems.size >= 2) {
            mixes += DailyMix(
                id = "mix_forgotten_gems",
                title = "Hidden Gems",
                khmerSubtitle = "បទល្អៗដែលខានស្តាប់",
                moodTag = "REDISCOVER · ${gems.size} TRACKS",
                accentHue = 156f,
                songs = gems
            )
        }

        // 5. High Energy (120+ BPM) & Chill (<90 BPM) Smart Mixes
        val highEnergy = songs.filter {
            it.bpm >= 120 ||
                it.title.contains("sped up", true) ||
                it.title.contains("remix", true) ||
                it.genre.contains("dance", true) ||
                it.genre.contains("edm", true)
        }.sortedByDescending { it.bpm }.take(18)
        if (highEnergy.size >= 2) {
            mixes += DailyMix(
                id = "mix_high_energy",
                title = "High Energy (120+ BPM)",
                khmerSubtitle = "ចង្វាក់ញាប់ & ថាមពល",
                moodTag = "UPBEAT TEMPO · ${highEnergy.size} TRACKS",
                accentHue = 8f,
                songs = highEnergy
            )
        }

        val chillSlow = songs.filter {
            (it.bpm in 1..89) ||
                it.title.contains("slow", true) ||
                it.genre.contains("chill", true) ||
                it.genre.contains("acoustic", true) ||
                it.genre.contains("lofi", true)
        }.sortedBy { if (it.bpm > 0) it.bpm else 80 }.take(18)
        if (chillSlow.size >= 2) {
            mixes += DailyMix(
                id = "mix_chill_tempo",
                title = "Chill & Slowed",
                khmerSubtitle = "សំឡេងស្រទន់ ស្ងប់ស្ងាត់",
                moodTag = "DOWNTEMPO · ${chillSlow.size} TRACKS",
                accentHue = 248f,
                songs = chillSlow
            )
        }

        // 6. High-Res & Fresh Imports
        val fresh = songs.sortedByDescending { it.createdAt }.take(15)
        if (fresh.size >= 2 && fresh.map { it.id } != rotation.map { it.id }) {
            mixes += DailyMix(
                id = "mix_fresh_imports",
                title = "Fresh Imports",
                khmerSubtitle = "បទទើបបន្ថែមថ្មី",
                moodTag = "NEWEST · ${fresh.size} TRACKS",
                accentHue = 312f,
                songs = fresh
            )
        }

        return mixes
    }
}

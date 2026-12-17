package com.example

import com.example.data.ArtworkFramingEngine
import com.example.data.AudioFileImporter
import com.example.data.DuplicateScanner
import com.example.data.EqSettings
import com.example.data.LibraryRepository
import com.example.data.ListeningStatsSnapshot
import com.example.data.ListeningStatsStore
import com.example.data.LyricsParser
import com.example.data.MissingFileScanner
import com.example.data.SettingsDataStore
import com.example.data.SmartAutoplayPicker
import com.example.data.SmartMixGenerator
import com.example.data.TracklistParser
import com.example.data.local.SongEntity
import com.example.network.ApkUpdateDownloader
import com.example.network.DownloadManagerEngine
import com.example.network.GitHubUpdateChecker
import com.example.network.KhmerLyricsTranslator
import com.example.network.KhmerTranslationResult
import com.example.network.LinkImportService
import com.example.network.LyricsFetchService
import com.example.network.NewPipeMusicEngine
import com.example.network.ScriptFamily
import com.example.network.StreamHeaderRegistry
import com.example.network.StreamingProvider
import com.example.playback.PlaybackControlBridge
import com.example.playback.PlaybackService
import com.example.playback.REVERB_PRESET_OPTIONS
import com.example.playback.SpectrumFftMath
import com.example.playback.TewwAudioEffectsEngine
import com.example.ui.LibrarySubTab
import com.example.ui.components.MoodSoundPreset
import com.example.ui.screens.SPLASH_AUTO_FINISH_MS
import com.example.ui.theme.GlassThemeId
import com.example.ui.theme.KhmerFontOption
import com.example.ui.theme.LyricsAnimationStyle
import com.example.ui.theme.NavBarStyle
import com.example.ui.theme.NavDensity
import com.example.ui.theme.NavHighlightStyle
import com.example.ui.theme.NavLabelMode
import com.example.ui.theme.OpticalGlassConfig
import com.example.ui.theme.PlayerSkinId
import com.example.ui.theme.containsKhmerScript
import com.example.ui.theme.paletteForTheme
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun semverComparisonDetectsNewerAndSameVersions() {
        assertTrue(GitHubUpdateChecker.isNewerVersion("1.1.0", "1.0.0"))
        assertTrue(GitHubUpdateChecker.isNewerVersion("v2.0.0", "1.9.9"))
        assertTrue(GitHubUpdateChecker.isNewerVersion("1.0.1", "1.0.0"))
        assertFalse(GitHubUpdateChecker.isNewerVersion("1.0.0", "1.0.0"))
        assertFalse(GitHubUpdateChecker.isNewerVersion("0.9.9", "1.0.0"))
        assertTrue(GitHubUpdateChecker.isSameVersion("v2.0.0", "2.0.0"))
        assertFalse(GitHubUpdateChecker.isSameVersion("v2.0.0", "1.2.0"))
    }

    @Test
    fun streamingProviderDetectionMatchesExpectedHosts() {
        assertEquals(StreamingProvider.YOUTUBE, LinkImportService.detectStreamingProvider("youtu.be"))
        assertEquals(StreamingProvider.YOUTUBE, LinkImportService.detectStreamingProvider("www.youtube.com"))
        assertEquals(StreamingProvider.YOUTUBE_MUSIC, LinkImportService.detectStreamingProvider("music.youtube.com"))
        assertEquals(StreamingProvider.SPOTIFY, LinkImportService.detectStreamingProvider("open.spotify.com"))
        assertEquals(StreamingProvider.APPLE_MUSIC, LinkImportService.detectStreamingProvider("music.apple.com"))
        assertEquals(StreamingProvider.DEEZER, LinkImportService.detectStreamingProvider("www.deezer.com"))
        assertEquals(StreamingProvider.SOUNDCLOUD, LinkImportService.detectStreamingProvider("soundcloud.com"))
        assertNull(LinkImportService.detectStreamingProvider("cdn.example.com"))
    }

    @Test
    fun filenameCleaningStripsExtensionsAndUnderscores() {
        assertEquals("Midnight Vinyl", AudioFileImporter.cleanFilenameToTitle("Midnight_Vinyl.mp3"))
        assertEquals("Studio Demo 04", AudioFileImporter.cleanFilenameToTitle("Studio___Demo_04.flac"))
        assertEquals("Untitled Track", AudioFileImporter.cleanFilenameToTitle(".mp3"))
    }

    @Test
    fun deterministicHueIsStableWithinRange() {
        val hueA = AudioFileImporter.deterministicHue("Track::Artist")
        val hueB = AudioFileImporter.deterministicHue("Track::Artist")
        assertEquals(hueA, hueB, 0.001f)
        assertTrue(hueA in 0f..360f)
    }

    @Test
    fun tracklistParserHandlesPlainCsvAndM3u() {
        val plain = TracklistParser.parse("Time to Rise - VannDa\nSolo Track")
        assertEquals(2, plain.size)
        assertEquals("Time to Rise", plain[0].title)
        assertEquals("VannDa", plain[0].artist)

        val csv = TracklistParser.parse("Track Name,Artist Name(s)\n\"Blue Hour\",\"TXT;Guest\"")
        assertEquals(1, csv.size)
        assertEquals("Blue Hour", csv[0].title)
        assertEquals("TXT", csv[0].artist)

        val m3u = TracklistParser.parse("#EXTM3U\n#EXTINF:210,Suly Pheng - Midnight Rain\n/music/midnight.mp3")
        assertEquals(1, m3u.size)
        assertEquals("Midnight Rain", m3u[0].title)
        assertEquals("Suly Pheng", m3u[0].artist)
    }

    @Test
    fun youtubeVideoIdExtractionHandlesAllStandardFormats() {
        assertEquals("dQw4w9WgXcQ", LinkImportService.extractYouTubeVideoId("https://www.youtube.com/watch?v=dQw4w9WgXcQ"))
        assertEquals("dQw4w9WgXcQ", LinkImportService.extractYouTubeVideoId("https://music.youtube.com/watch?v=dQw4w9WgXcQ&list=RDAMVM"))
        assertEquals("dQw4w9WgXcQ", LinkImportService.extractYouTubeVideoId("https://youtu.be/dQw4w9WgXcQ?si=abc"))
        assertEquals("dQw4w9WgXcQ", LinkImportService.extractYouTubeVideoId("https://www.youtube.com/shorts/dQw4w9WgXcQ"))
        assertEquals("dQw4w9WgXcQ", LinkImportService.extractYouTubeVideoId("https://www.youtube.com/embed/dQw4w9WgXcQ"))
        assertNull(LinkImportService.extractYouTubeVideoId("https://www.youtube.com/watch?v=short"))
        assertNull(LinkImportService.extractYouTubeVideoId("https://open.spotify.com/track/4cOdK2wGLETKBW3PvgPWqT"))
    }

    @Test
    fun appleMusicIdExtractionPrefersTrackParamOverAlbumPath() {
        assertEquals(
            "1440857786",
            LinkImportService.extractAppleMusicId("https://music.apple.com/us/album/example/1440857781?i=1440857786")
        )
        assertEquals(
            "1440857781",
            LinkImportService.extractAppleMusicId("https://music.apple.com/us/album/example/1440857781")
        )
        assertNull(LinkImportService.extractAppleMusicId("https://music.apple.com/us/browse"))
    }

    @Test
    fun spotifyAndCloudUrlHelpersNormalizeCorrectly() {
        assertEquals(
            "4cOdK2wGLETKBW3PvgPWqT",
            LinkImportService.extractSpotifyId("https://open.spotify.com/track/4cOdK2wGLETKBW3PvgPWqT?si=12345")
        )
        assertEquals(
            "37i9dQZF1DXcBWIGoYBM5M",
            LinkImportService.extractSpotifyId("https://open.spotify.com/playlist/37i9dQZF1DXcBWIGoYBM5M")
        )
        assertEquals(
            "https://drive.google.com/uc?export=download&id=1AbCdEfGhIjKlMnOpQrStUv",
            LinkImportService.normalizeCloudDownloadUrl("https://drive.google.com/file/d/1AbCdEfGhIjKlMnOpQrStUv/view?usp=sharing")
        )
        assertEquals(
            "https://www.dropbox.com/s/abc123/song.mp3?dl=1",
            LinkImportService.normalizeCloudDownloadUrl("https://www.dropbox.com/s/abc123/song.mp3?dl=0")
        )
    }

    @Test
    fun newPipeTitleCleanerStripsNoiseAndExtractsArtist() {
        val (title1, artist1) = NewPipeMusicEngine.cleanTrackMetadata(
            "The Weeknd - Blinding Lights (Official Video) [4K]",
            "TheWeekndVEVO"
        )
        assertEquals("Blinding Lights", title1)
        assertEquals("The Weeknd", artist1)

        val (title2, artist2) = NewPipeMusicEngine.cleanTrackMetadata(
            "Time to Rise (Lyrics)",
            "VannDa - Topic"
        )
        assertEquals("Time to Rise", title2)
        assertEquals("VannDa", artist2)

        assertEquals(
            NewPipeMusicEngine.normalizeDuplicateKey("Blinding Lights!", "The Weeknd"),
            NewPipeMusicEngine.normalizeDuplicateKey("blinding lights", "the weeknd")
        )
    }

    @Test
    fun chunkedDownloaderContentRangeAndHeaderRegistryWork() {
        assertEquals(4_194_304L, DownloadManagerEngine.parseContentRangeTotal("bytes 0-524287/4194304"))
        assertEquals(0L, DownloadManagerEngine.parseContentRangeTotal("bytes 0-524287/*"))
        assertEquals(2L * 1024L * 1024L, DownloadManagerEngine.CHUNK_SIZE_BYTES)

        val testUrl = "https://rr1---sn-example.googlevideo.com/videoplayback?id=abc"
        StreamHeaderRegistry.register(testUrl, "Custom-Agent/1.0")
        assertEquals("Custom-Agent/1.0", StreamHeaderRegistry.getUserAgent(testUrl))
        assertEquals(
            StreamHeaderRegistry.DEFAULT_USER_AGENT,
            StreamHeaderRegistry.getUserAgent("https://unregistered.example.com/audio.m4a")
        )
    }

    @Test
    fun apkUpdateDownloaderValidatesGitHubHttpsApkUrls() {
        assertTrue(
            ApkUpdateDownloader.isTrustedReleaseApkUrl(
                "https://github.com/MEYYYNASH/-Teww-/releases/download/v2.1.0/TEWW-Music-v2.1.0.apk"
            )
        )
        assertTrue(
            ApkUpdateDownloader.isTrustedReleaseApkUrl(
                "https://objects.githubusercontent.com/github-production-release-asset/TEWW-Music-v2.1.0.apk?token=abc"
            )
        )
        assertFalse(ApkUpdateDownloader.isTrustedReleaseApkUrl("http://github.com/MEYYYNASH/-Teww-/app.apk"))
        assertFalse(ApkUpdateDownloader.isTrustedReleaseApkUrl("https://evil.example.com/fake.apk"))
        assertFalse(ApkUpdateDownloader.isTrustedReleaseApkUrl("https://github.com/MEYYYNASH/-Teww-/releases/tag/v2.1.0"))
    }

    @Test
    fun apkFilenameSanitizationPreservesSafeApkName() {
        assertEquals("TEWW-Music-v2.1.0.apk", ApkUpdateDownloader.sanitizeApkFileName("TEWW-Music-v2.1.0.apk"))
        assertEquals("TEWW-Music-v2.1.0.apk", ApkUpdateDownloader.sanitizeApkFileName("../TEWW Music/v2.1.0"))
        assertEquals("TEWW-Music-update.apk", ApkUpdateDownloader.sanitizeApkFileName("   "))
    }

    @Test
    fun sha256ChecksumParsingMatchesExactApkEntry() {
        val sampleHash = "a".repeat(64)
        val otherHash = "b".repeat(64)
        val body = """
            $otherHash  TEWW-Music-v2.2.0.aab
            $sampleHash  TEWW-Music-v2.2.0.apk
        """.trimIndent()
        assertEquals(sampleHash, ApkUpdateDownloader.parseExpectedSha256(body, "TEWW-Music-v2.2.0.apk"))
        assertNull(ApkUpdateDownloader.parseExpectedSha256("not a valid checksum line", "TEWW-Music-v2.2.0.apk"))
    }

    @Test
    fun lyricsParserHandlesSyncedLrcAndActiveLineLookup() {
        val lrc = """
            [ti:Midnight Glow]
            [00:05.00] First synced line
            [00:12.50] Second synced line
            [00:25.00] Final chorus
        """.trimIndent()
        val parsed = LyricsParser.parse(lrc)
        assertTrue(parsed.isSynced)
        assertEquals(3, parsed.lines.size)
        assertEquals(5_000L, parsed.lines[0].timeMs)
        assertEquals(12_500L, parsed.lines[1].timeMs)
        assertEquals(-1, LyricsParser.findActiveLineIndex(parsed.lines, 1_000L))
        assertEquals(0, LyricsParser.findActiveLineIndex(parsed.lines, 6_000L))
        assertEquals(1, LyricsParser.findActiveLineIndex(parsed.lines, 15_000L))
        assertEquals(2, LyricsParser.findActiveLineIndex(parsed.lines, 30_000L))
    }

    @Test
    fun allAppThemesSkinsAnimationsAndKhmerFontsResolveCleanly() {
        assertEquals(7, GlassThemeId.entries.size)
        GlassThemeId.entries.forEach { theme ->
            assertEquals(theme, GlassThemeId.fromId(theme.id))
            val pal = paletteForTheme(theme)
            assertEquals(theme, pal.themeId)
            assertEquals(theme.isDark, pal.isDark)
        }
        assertEquals(GlassThemeId.MIDNIGHT, GlassThemeId.fromId("unknown_theme"))
        assertFalse(GlassThemeId.ARCTIC.isDark)
        assertTrue(GlassThemeId.MIDNIGHT.isDark)
        assertTrue(GlassThemeId.AMOLED.isDark)
        assertEquals(6, PlayerSkinId.entries.size)
        assertEquals(5, LyricsAnimationStyle.entries.size)
        assertEquals(4, KhmerFontOption.entries.size)
        assertTrue(containsKhmerScript("សុំឱបអូនលើកចុងក្រោយ"))
        assertFalse(containsKhmerScript("Blinding Lights"))
    }

    @Test
    fun crossfadeCurvesSmoothlyRampBetweenBounds() {
        val fadeOutStart = PlaybackService.computeCrossfadeFadeOutVolume(0f)
        val fadeOutMid = PlaybackService.computeCrossfadeFadeOutVolume(0.5f)
        val fadeOutEnd = PlaybackService.computeCrossfadeFadeOutVolume(1f)
        assertEquals(1.0f, fadeOutStart, 0.01f)
        assertTrue(fadeOutMid in 0.65f..0.80f)
        assertEquals(0.08f, fadeOutEnd, 0.01f)

        val fadeInStart = PlaybackService.computeCrossfadeFadeInVolume(0f)
        val fadeInMid = PlaybackService.computeCrossfadeFadeInVolume(0.5f)
        val fadeInEnd = PlaybackService.computeCrossfadeFadeInVolume(1f)
        assertEquals(0.08f, fadeInStart, 0.01f)
        assertEquals(fadeOutMid, fadeInMid, 0.01f)
        assertEquals(1.0f, fadeInEnd, 0.01f)
    }

    @Test
    fun lyricsParserRespectsOffsetTagAndNormalizesMetadataForLookup() {
        val lrcWithOffset = """
            [offset:500]
            [00:10.00] Shifted earlier by 500ms
            [00:00.20] Clamped at zero
        """.trimIndent()
        val parsed = LyricsParser.parse(lrcWithOffset)
        assertTrue(parsed.isSynced)
        assertEquals(2, parsed.lines.size)
        assertEquals(0L, parsed.lines[0].timeMs)
        assertEquals("Clamped at zero", parsed.lines[0].text)
        assertEquals(9_500L, parsed.lines[1].timeMs)

        val (title, artist) = LyricsFetchService.normalizeForLyricsLookup(
            "VannDa - Time to Rise (feat. Master Kong Nay) [Official Video]",
            "VannDa - Topic"
        )
        assertEquals("Time to Rise", title)
        assertEquals("VannDa", artist)
        assertEquals("Daft Punk", LyricsFetchService.extractPrimaryArtist("Daft Punk, Pharrell Williams"))
        assertEquals("The Weeknd", LyricsFetchService.extractPrimaryArtist("The Weeknd & Ariana Grande"))
    }

    @Test
    fun lyricsParserParsesKaraokeWordTagsAndPreservesKhmerGraphemeClusters() {
        val karaokeLrc = """
            [00:10.00]<00:10.00>Hello <00:11.00>world <00:12.00>tonight
            [00:14.00]Next line
        """.trimIndent()
        val parsed = LyricsParser.parse(karaokeLrc)
        assertTrue(parsed.isSynced)
        assertEquals(2, parsed.lines.size)
        assertEquals("Hello world tonight", parsed.lines[0].text)
        assertEquals(3, parsed.lines[0].words.size)
        assertEquals(10_000L, parsed.lines[0].words[0].startTimeMs)
        assertEquals(11_000L, parsed.lines[0].words[0].endTimeMs)

        val midProgress = LyricsParser.computeLineProgress(parsed.lines, 0, 11_500L)
        assertTrue(midProgress in 0.35f..0.75f)

        // Manual timing offset shifts active line lookup
        assertEquals(1, LyricsParser.findActiveLineIndex(parsed.lines, 13_000L, manualOffsetMs = 1_200L))

        // Khmer subscript (Coeng U+17D2 + consonant) + dependent vowels must never split mid-cluster
        val khmerClusters = LyricsParser.splitGraphemeClusters("ភ្លៀង")
        assertTrue(khmerClusters.none { it.startsWith('\u17D2') || it.endsWith('\u17D2') })
        assertEquals("ភ្លៀង", khmerClusters.joinToString(""))
        // "ភ្លៀ" is a single syllable stack (ភ + ្ + ល + ៀ) followed by ង -> 2 clusters
        assertEquals(2, khmerClusters.size)
    }

    @Test
    fun khmerTranslatorDetectsScriptsDeduplicatesAndBisectsOnLineDrift() = runBlocking {
        assertEquals(ScriptFamily.KHMER, KhmerLyricsTranslator.detectScriptFamily("សុំឱបអូនលើកចុងក្រោយ"))
        assertEquals(ScriptFamily.HANGUL, KhmerLyricsTranslator.detectScriptFamily("사랑해요 오늘 밤"))
        assertEquals(ScriptFamily.JAPANESE_KANA, KhmerLyricsTranslator.detectScriptFamily("夜に駆ける"))
        assertEquals(ScriptFamily.CJK, KhmerLyricsTranslator.detectScriptFamily("月亮代表我的心"))
        assertEquals(ScriptFamily.THAI, KhmerLyricsTranslator.detectScriptFamily("รักเธอตลอดไป"))
        assertEquals(ScriptFamily.VIETNAMESE, KhmerLyricsTranslator.detectScriptFamily("Em của ngày hôm qua"))
        assertEquals(ScriptFamily.LATIN, KhmerLyricsTranslator.detectScriptFamily("Under the neon lights"))

        // 1) Pure Khmer lyrics return AlreadyInKhmer without invoking network
        var calls = 0
        val khmerOnlyTranslator = KhmerLyricsTranslator(
            cacheFile = null,
            batchTranslatorOverride = { _, _ ->
                calls++
                error("Should not invoke translator for already-Khmer lyrics")
            }
        )
        val alreadyRes = khmerOnlyTranslator.translateLinesToKhmer(
            songKey = "khmer-song",
            lines = listOf("♪", "ពេលដែលមានភ្លៀងធ្លាក់", "ចិត្តនឹកអតីតកាល")
        )
        assertTrue(alreadyRes is KhmerTranslationResult.AlreadyInKhmer)
        assertEquals(0, calls)

        // 2) Mixed-language lyrics with repeated chorus + simulated line-count drift -> recursive bisection recovers 1-to-1 alignment
        val seenBatches = mutableListOf<Pair<String, List<String>>>()
        val translator = KhmerLyricsTranslator(
            cacheFile = null,
            batchTranslatorOverride = { batch, lang ->
                seenBatches.add(lang to batch)
                // Intentionally drift (merge lines) whenever a batch has > 2 lines to test recursive split!
                if (batch.size > 2) {
                    listOf("merged_drifted_output")
                } else {
                    batch.map { "ខ្មែរ:$it" }
                }
            }
        )
        val songLines = listOf(
            "[Instrumental]",
            "Hello night",
            "Shine bright",
            "Hello night", // repeated chorus line -> should be deduplicated
            "Dream away",
            "사랑해", // Korean line -> separate script group (ko)
            "ពេលភ្លៀងធ្លាក់" // already Khmer -> skipped
        )
        val res = translator.translateLinesToKhmer("mixed-song", songLines)
        assertTrue(res is KhmerTranslationResult.Success)
        val translated = (res as KhmerTranslationResult.Success).translation

        // Instrumental & already-Khmer lines are skipped
        assertNull(translated.resolveForLine(0, songLines[0]))
        assertNull(translated.resolveForLine(6, songLines[6]))

        // Every foreign line aligned 1-to-1, including repeated chorus at index 3
        assertEquals("ខ្មែរ:Hello night", translated.resolveForLine(1, songLines[1]))
        assertEquals("ខ្មែរ:Shine bright", translated.resolveForLine(2, songLines[2]))
        assertEquals("ខ្មែរ:Hello night", translated.resolveForLine(3, songLines[3]))
        assertEquals("ខ្មែរ:Dream away", translated.resolveForLine(4, songLines[4]))
        assertEquals("ខ្មែរ:사랑해", translated.resolveForLine(5, songLines[5]))

        // Verify Hangul was grouped under "ko"
        assertTrue(seenBatches.any { it.first == "ko" && it.second == listOf("사랑해") })
    }

    @Test
    fun spectrumFftMathDetectsLowFrequencyBassAndSilence() {
        val silence = FloatArray(SpectrumFftMath.FFT_SIZE) { 0f }
        val (silentBands, silentBass) = SpectrumFftMath.computeBandsAndBass(silence, 44_100)
        assertEquals(SpectrumFftMath.BAND_COUNT, silentBands.size)
        assertEquals(0f, silentBass, 0.001f)
        assertTrue(silentBands.all { it == 0f })

        // 100 Hz bass sine wave should light up lower frequency bands & bassEnergy > treble bands
        val sineBass = FloatArray(SpectrumFftMath.FFT_SIZE) { i ->
            sin(2.0 * PI * 100.0 * i / 44_100.0).toFloat()
        }
        val (bassBands, bassEnergy) = SpectrumFftMath.computeBandsAndBass(sineBass, 44_100)
        assertTrue(bassEnergy > 0.35f)
        assertTrue(bassBands.take(4).maxOrNull()!! > bassBands.takeLast(4).maxOrNull()!!)
    }

    @Test
    fun duplicateScannerRanksLosslessOverLossyAndIgnoresUniqueTracks() {
        val songFlac = SongEntity(
            id = 1L,
            title = "Time to Rise",
            artist = "VannDa",
            filePath = "/music/ttr.flac",
            formatLabel = "FLAC",
            durationMs = 225_000L,
            fileSizeBytes = 32_000_000L,
            isLiked = false
        )
        val songMp3 = SongEntity(
            id = 2L,
            title = "Time to Rise (Official Audio)",
            artist = "VannDa",
            filePath = "/music/ttr.mp3",
            formatLabel = "MP3",
            durationMs = 225_500L,
            fileSizeBytes = 5_200_000L,
            isLiked = true
        )
        val songUnique = SongEntity(
            id = 3L,
            title = "Night Drive",
            artist = "Various",
            filePath = "/music/nd.mp3",
            formatLabel = "MP3",
            durationMs = 180_000L
        )
        val groups = DuplicateScanner.findDuplicateGroups(listOf(songMp3, songFlac, songUnique))
        assertEquals(1, groups.size)
        assertEquals(2, groups[0].candidates.size)
        assertEquals(1L, groups[0].candidates.first { it.keepRecommended }.song.id)
        assertEquals(5_200_000L, groups[0].reclaimableBytes)
    }

    @Test
    fun smartAutoplayDailyMixesAndListeningStatsWorkOffline() {
        val library = listOf(
            SongEntity(id = 1L, title = "សុំឱបអូន", artist = "VannDa", filePath = "/music/1.mp3", durationMs = 210_000L, isLiked = true, playCount = 5, hue = 30f),
            SongEntity(id = 2L, title = "Time to Rise", artist = "VannDa", filePath = "/music/2.mp3", durationMs = 220_000L, isLiked = false, playCount = 1, hue = 34f, genre = "Khmer Hip-Hop"),
            SongEntity(id = 3L, title = "Blinding Lights", artist = "The Weeknd", filePath = "/music/3.mp3", durationMs = 200_000L, isLiked = true, playCount = 8, hue = 220f),
            SongEntity(id = 4L, title = "Midnight Rain", artist = "Taylor Swift", filePath = "/music/4.mp3", durationMs = 195_000L, isLiked = false, playCount = 0, hue = 250f, genre = "Chill Pop")
        )
        val recs = SmartAutoplayPicker.pickRecommendations(
            currentSong = library[0],
            currentQueue = listOf(library[0], library[2]),
            library = library,
            count = 4
        )
        assertEquals(2, recs.size)
        assertEquals(2L, recs.first().id) // same artist + Khmer + close hue ranks above track 4

        val mixes = SmartMixGenerator.generateMixes(library, nowHour = 23)
        assertTrue(mixes.any { it.id == "mix_daily_rotation" })
        assertTrue(mixes.any { it.id == "mix_khmer_vibes" })
        assertTrue(mixes.any { it.id == "mix_night" })

        val (currentStreak, longestStreak) = ListeningStatsStore.computeStreaks(
            activeDayKeys = setOf("2026-12-10", "2026-12-11", "2026-12-12", "2026-12-14", "2026-12-15"),
            todayKey = "2026-12-15"
        )
        assertEquals(2, currentStreak)
        assertEquals(3, longestStreak)

        val summary = ListeningStatsStore.buildWrappedSummary(
            snap = ListeningStatsSnapshot(
                totalSeconds = 600L,
                totalPlays = 4,
                khmerSeconds = 450L,
                globalSeconds = 150L,
                dailySeconds = mapOf("2026-12-15" to 300L),
                artistSeconds = mapOf("VannDa" to 450L, "The Weeknd" to 150L),
                trackSeconds = mapOf(1L to 450L)
            ),
            librarySongs = library,
            todayKey = "2026-12-15"
        )
        assertEquals(10L, summary.totalMinutes)
        assertEquals(5L, summary.todayMinutes)
        assertEquals(0.75f, summary.khmerShare, 0.01f)
        assertEquals("VannDa", summary.topArtists.first().artist)
        assertEquals(1L, summary.topTrack?.id)

        // Default EqSettings & studio reverb options
        val eq = EqSettings()
        assertEquals(0, eq.virtualizerStrength)
        assertEquals(0, eq.reverbPreset)
        assertTrue(REVERB_PRESET_OPTIONS.size >= 5)
    }

    @Test
    fun youtubeThumbnailNormalizationPreservesHqAndGeneratesFallbacks() {
        val hq = NewPipeMusicEngine.normalizeYouTubeArtworkUrl(
            "https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg?sqp=-oaymwEmCOADEOgC",
            "dQw4w9WgXcQ"
        )
        assertTrue(hq != null && hq.contains("/hqdefault.jpg") && !hq.contains("hqhqdefault"))

        val maxres = NewPipeMusicEngine.normalizeYouTubeArtworkUrl(
            "https://i.ytimg.com/vi_webp/dQw4w9WgXcQ/maxresdefault.webp",
            "dQw4w9WgXcQ"
        )
        assertEquals("https://i.ytimg.com/vi/dQw4w9WgXcQ/maxresdefault.jpg", maxres)

        val upgraded = NewPipeMusicEngine.normalizeYouTubeArtworkUrl(
            "https://i.ytimg.com/vi/dQw4w9WgXcQ/default.jpg",
            "dQw4w9WgXcQ"
        )
        assertEquals("https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg", upgraded)

        val repairedCorrupt = NewPipeMusicEngine.normalizeYouTubeArtworkUrl(
            "https://i.ytimg.com/vi/dQw4w9WgXcQ/sdhqdefault.jpg",
            "dQw4w9WgXcQ"
        )
        assertEquals("https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg", repairedCorrupt)

        assertEquals(
            "dQw4w9WgXcQ",
            NewPipeMusicEngine.extractVideoIdFromThumbnailUrl("https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg")
        )
        val candidates = NewPipeMusicEngine.buildYouTubeThumbnailCandidates(
            primaryArtworkUrl = null,
            sourceUrl = "https://www.youtube.com/watch?v=dQw4w9WgXcQ"
        )
        assertTrue(candidates.contains("https://i.ytimg.com/vi/dQw4w9WgXcQ/sddefault.jpg"))
        assertTrue(candidates.contains("https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg"))
        assertTrue(candidates.contains("https://i.ytimg.com/vi/dQw4w9WgXcQ/maxresdefault.jpg"))
    }

    @Test
    fun customizableNavigationStylesAndOptionsResolveCleanly() {
        assertEquals(2, NavBarStyle.entries.size)
        NavBarStyle.entries.forEach { assertEquals(it, NavBarStyle.fromId(it.id)) }
        assertEquals(NavBarStyle.SPLIT_PILL, NavBarStyle.fromId("unknown"))

        NavLabelMode.entries.forEach { assertEquals(it, NavLabelMode.fromId(it.id)) }
        assertEquals(NavLabelMode.AUTO, NavLabelMode.fromId(null))

        NavHighlightStyle.entries.forEach { assertEquals(it, NavHighlightStyle.fromId(it.id)) }
        assertEquals(NavHighlightStyle.LIQUID_CIRCLE, NavHighlightStyle.fromId(null))

        NavDensity.entries.forEach { assertEquals(it, NavDensity.fromId(it.id)) }
        assertEquals(NavDensity.STANDARD, NavDensity.fromId(null))
    }

    @Test
    fun tenBandEqInterpolationAndFiveToTenExpansionWorkSmoothly() {
        val fiveBands = listOf(600, 200, 0, 300, 500)
        val expanded = SettingsDataStore.expandFiveToTenBands(fiveBands)
        assertEquals(10, expanded.size)
        assertEquals(600, expanded[0])
        assertEquals(500, expanded[9])

        val hwFreqs = listOf(60, 230, 910, 3600, 14000)
        val mapped = TewwAudioEffectsEngine.interpolateTenBandsToHardware(expanded, hwFreqs)
        assertEquals(5, mapped.size)
        assertTrue(mapped[0] > 300) // Bass boosted around 60Hz
        assertTrue(mapped.all { it in -1200..1200 })
    }

    @Test
    fun abLoopBridgeAndSleepFadeClampAndResetProperly() {
        PlaybackControlBridge.clearAbLoop()
        assertFalse(PlaybackControlBridge.abLoopState.value.isReady)

        PlaybackControlBridge.setPointA(10_000L)
        assertFalse(PlaybackControlBridge.abLoopState.value.isReady)
        PlaybackControlBridge.setPointB(22_000L, 180_000L)
        val active = PlaybackControlBridge.abLoopState.value
        assertTrue(active.isReady)
        assertEquals(10_000L, active.pointAMs)
        assertEquals(22_000L, active.pointBMs)

        PlaybackControlBridge.nudgeA(-500L, 180_000L)
        PlaybackControlBridge.nudgeB(500L, 180_000L)
        assertEquals(9_500L, PlaybackControlBridge.abLoopState.value.pointAMs)
        assertEquals(22_500L, PlaybackControlBridge.abLoopState.value.pointBMs)

        PlaybackControlBridge.toggleEnabled()
        assertFalse(PlaybackControlBridge.abLoopState.value.isEnabled)
        PlaybackControlBridge.clearAbLoop()

        PlaybackControlBridge.updateSleepFadeMultiplier(0.42f)
        assertEquals(0.42f, PlaybackControlBridge.sleepFadeMultiplier, 0.001f)
        PlaybackControlBridge.resetSleepFade()
        assertEquals(1.0f, PlaybackControlBridge.sleepFadeMultiplier, 0.001f)
    }

    @Test
    fun bpmEstimationMissingFileScannerAndMonthlyRecapsWork() {
        val slowBpm = LibraryRepository.estimateTrackBpm("Worry (Slowed + Reverb)", "Chill", 210_000L)
        val danceBpm = LibraryRepository.estimateTrackBpm("Neon Night (128 BPM Remix)", "EDM", 195_000L)
        assertTrue(slowBpm < 95)
        assertEquals(128, danceBpm)

        val remoteSong = SongEntity(id = 10L, title = "Stream", artist = "A", filePath = "https://example.com/a.mp3")
        val missingLocal = SongEntity(id = 11L, title = "Broken", artist = "B", filePath = "/nonexistent/path/teww_missing_file_xyz.mp3")
        val scanned = MissingFileScanner.findMissingFiles(listOf(remoteSong, missingLocal))
        assertEquals(1, scanned.size)
        assertEquals(11L, scanned.first().id)

        val summary = ListeningStatsStore.buildWrappedSummary(
            snap = ListeningStatsSnapshot(
                totalSeconds = 900L,
                dailySeconds = mapOf("2026-12-01" to 420L, "2026-12-15" to 480L)
            ),
            librarySongs = emptyList(),
            todayKey = "2026-12-15"
        )
        assertEquals(1, summary.monthlyRecaps.size)
        assertEquals("Dec 2026", summary.monthlyRecaps.first().monthLabel)
        assertEquals(2, summary.monthlyRecaps.first().activeDays)
        assertEquals(900L, summary.monthlyRecaps.first().totalSeconds)
    }

    @Test
    fun opticalGlassConfigLyricsTagsMoodPresetsAndLyricsTabWork() {
        val crystal = OpticalGlassConfig(backdropBlurDp = 28f, glassOpacity = 0.45f, performanceMode = false)
        assertEquals(28f, crystal.effectiveBlurDp, 0.01f)
        val perf = crystal.copy(performanceMode = true)
        assertEquals(0f, perf.effectiveBlurDp, 0.01f)
        assertTrue(crystal.specularRimAlpha > 0.2f)
        assertTrue(
            crystal.controlSurfaceAlpha(isDark = true, strong = false) <
                OpticalGlassConfig(glassOpacity = 0.95f).controlSurfaceAlpha(isDark = true, strong = false)
        )

        assertNull(LyricsParser.lyricsTagLabel(null))
        assertNull(LyricsParser.lyricsTagLabel("   "))
        assertEquals("LRC", LyricsParser.lyricsTagLabel("[00:12.30] Synced lyric"))
        assertEquals("LYRICS", LyricsParser.lyricsTagLabel("Just plain lyric lines"))
        assertTrue(LyricsParser.hasSyncedTimestamps("[01:02.00] Line"))
        assertFalse(LyricsParser.hasSyncedTimestamps("Plain line without timestamp"))

        assertEquals(0.85f, MoodSoundPreset.SLOWED_REVERB.speed, 0.001f)
        assertEquals(0.90f, MoodSoundPreset.SLOWED_REVERB.pitch, 0.001f)
        assertTrue(MoodSoundPreset.SLOWED_REVERB.reverbPreset > 0)
        assertEquals(0.70f, MoodSoundPreset.SUPER_SLOWED.speed, 0.001f)
        assertEquals(1.25f, MoodSoundPreset.NIGHTCORE.speed, 0.001f)
        assertEquals(1.0f, MoodSoundPreset.ORIGINAL.speed, 0.001f)
        assertTrue(LibrarySubTab.entries.contains(LibrarySubTab.LYRICS))
    }

    @Test
    fun v2100LaunchSpeedAndOpticalContrastFloorsMeetTargets() {
        assertTrue(SPLASH_AUTO_FINISH_MS in 1_000L..2_000L)

        // Even at lowest opacity setting (0.35f), strong docks maintain high legibility on light & dark themes
        val lowLightStrong = OpticalGlassConfig(glassOpacity = 0.35f).controlSurfaceAlpha(isDark = false, strong = true)
        val lowDarkStrong = OpticalGlassConfig(glassOpacity = 0.35f).controlSurfaceAlpha(isDark = true, strong = true)
        assertTrue(lowLightStrong >= 0.80f)
        assertTrue(lowDarkStrong >= 0.66f)
        assertTrue(lowLightStrong < OpticalGlassConfig(glassOpacity = 0.95f).controlSurfaceAlpha(isDark = false, strong = true))

        assertTrue(GitHubUpdateChecker.isNewerVersion("2.10.0", "2.9.0"))
        assertFalse(GitHubUpdateChecker.isNewerVersion("2.10.0", "2.10.0"))
    }

    @Test
    fun artworkFramingEngineStripsBlackAndGreyBarsWithoutCroppingCleanArt() {
        // 1) Simulate 100x100 frame with outer black top/bottom bars (12px each)
        //    and inner dark grey pillarboxes (14px left/right), enclosing a colorful portrait.
        val w = 100
        val h = 100
        val boxedPixels = IntArray(w * h) { idx ->
            val x = idx % w
            val y = idx / w
            when {
                y < 12 || y >= 88 -> 0xFF000000.toInt() // top/bottom black letterbox
                x < 14 || x >= 86 -> 0xFF333333.toInt() // inner grey pillarbox
                else -> {
                    val r = ((x * 5 + y * 3) % 180) + 40
                    val g = ((x * 2 + y * 7) % 160) + 50
                    val b = ((x * 3 + y * 4) % 200) + 30
                    (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                }
            }
        }
        val bounds = ArtworkFramingEngine.detectContentBoundsFromPixels(boxedPixels, w, h)
        assertEquals(14, bounds[0])
        assertEquals(12, bounds[1])
        assertEquals(86, bounds[2])
        assertEquals(88, bounds[3])

        // 2) Clean full-bleed colorful album cover should NOT be trimmed on any edge
        val cleanPixels = IntArray(w * h) { idx ->
            val x = idx % w
            val y = idx / w
            val r = (x * 2 + 40).coerceAtMost(255)
            val g = (y * 2 + 30).coerceAtMost(255)
            val b = (((x + y) * 2) % 220) + 20
            (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
        val cleanBounds = ArtworkFramingEngine.detectContentBoundsFromPixels(cleanPixels, w, h)
        assertEquals(0, cleanBounds[0])
        assertEquals(0, cleanBounds[1])
        assertEquals(w, cleanBounds[2])
        assertEquals(h, cleanBounds[3])

        // 3) Monochrome portrait with bright sky top (y in 12..65) and dark hair/shadow bottom (y in 66..87)
        //    wrapped in black top/bottom bars + grey left/right bars must NOT over-crop bottom hair!
        val bwPortrait = IntArray(w * h) { idx ->
            val x = idx % w
            val y = idx / w
            when {
                y < 12 || y >= 88 -> 0xFF000000.toInt()
                x < 14 || x >= 86 -> 0xFF333333.toInt()
                y < 66 -> {
                    val v = (170 + ((x * 3 + y * 5) % 45)).coerceIn(0, 255)
                    (0xFF shl 24) or (v shl 16) or (v shl 8) or v
                }
                else -> {
                    val v = 10 + ((x + y) % 10)
                    (0xFF shl 24) or (v shl 16) or (v shl 8) or v
                }
            }
        }
        val bwBounds = ArtworkFramingEngine.detectContentBoundsFromPixels(bwPortrait, w, h)
        assertEquals(14, bwBounds[0])
        assertEquals(12, bwBounds[1])
        assertEquals(86, bwBounds[2])
        assertEquals(88, bwBounds[3])

        assertTrue(GitHubUpdateChecker.isNewerVersion("3.0.0-beta.1", "2.10.0"))
        assertTrue(GitHubUpdateChecker.isNewerVersion("3.0.0", "2.10.0"))
    }

    @Test
    fun `github releases atom and expanded assets fallback parse accurately`() {
        val sampleAtom = """
            <?xml version="1.0" encoding="UTF-8"?>
            <feed xmlns="http://www.w3.org/2005/Atom">
              <entry>
                <id>tag:github.com,2008:Repository/1/v3.0.2</id>
                <updated>2026-12-17T04:05:44Z</updated>
                <link rel="alternate" type="text/html" href="https://github.com/MEYYYNASH/-Teww-/releases/tag/v3.0.2"/>
                <title>TEWW Music v3.0.2</title>
                <content type="html">&lt;p&gt;Redesigned icon &amp;amp; bug fixes.&lt;/p&gt;</content>
              </entry>
              <entry>
                <id>tag:github.com,2008:Repository/1/v3.0.1</id>
                <updated>2026-12-17T03:43:00Z</updated>
                <link rel="alternate" type="text/html" href="https://github.com/MEYYYNASH/-Teww-/releases/tag/v3.0.1"/>
                <title>TEWW Music v3.0.1</title>
                <content type="html">&lt;p&gt;Tools drawer fix.&lt;/p&gt;</content>
              </entry>
            </feed>
        """.trimIndent()
        val parsed = GitHubUpdateChecker.parseReleasesAtomXml(sampleAtom, "3.0.1")
        assertEquals(2, parsed.size)
        assertEquals("v3.0.2", parsed[0].tagName)
        assertTrue(parsed[0].isLatest)
        assertTrue(parsed[0].isNewerThanInstalled)
        assertFalse(parsed[0].isInstalled)
        assertEquals("2026-12-17", parsed[0].publishedDate)
        assertTrue(parsed[0].changelog.contains("Redesigned icon & bug fixes."))
        assertTrue(parsed[1].isInstalled)

        val sampleAssetsHtml = """
            <ul>
              <li><a href="/MEYYYNASH/-Teww-/releases/download/v3.0.2/SHA256SUMS.txt">SHA256SUMS.txt</a><span>88 Bytes</span></li>
              <li><a href="/MEYYYNASH/-Teww-/releases/download/v3.0.2/TEWW-Music-v3.0.2.apk">TEWW-Music-v3.0.2.apk</a><span>25.7 MB</span></li>
            </ul>
        """.trimIndent()
        val assets = GitHubUpdateChecker.parseExpandedAssetsHtml(sampleAssetsHtml)
        assertEquals("https://github.com/MEYYYNASH/-Teww-/releases/download/v3.0.2/TEWW-Music-v3.0.2.apk", assets.apkDownloadUrl)
        assertEquals("TEWW-Music-v3.0.2.apk", assets.apkFileName)
        assertEquals("https://github.com/MEYYYNASH/-Teww-/releases/download/v3.0.2/SHA256SUMS.txt", assets.sha256AssetUrl)
        assertTrue(assets.apkSizeBytes > 25_000_000L)
    }
}

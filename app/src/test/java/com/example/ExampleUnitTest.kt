package com.example

import com.example.data.AudioFileImporter
import com.example.data.LyricsParser
import com.example.data.TracklistParser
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
import com.example.playback.PlaybackService
import com.example.ui.theme.GlassThemeId
import com.example.ui.theme.KhmerFontOption
import com.example.ui.theme.LyricsAnimationStyle
import com.example.ui.theme.PlayerSkinId
import com.example.ui.theme.containsKhmerScript
import com.example.ui.theme.paletteForTheme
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
        assertEquals(512L * 1024L, DownloadManagerEngine.CHUNK_SIZE_BYTES)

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
        assertTrue(fadeOutMid in 0.45f..0.60f)
        assertEquals(0.08f, fadeOutEnd, 0.01f)

        val fadeInStart = PlaybackService.computeCrossfadeFadeInVolume(0f)
        val fadeInEnd = PlaybackService.computeCrossfadeFadeInVolume(1f)
        assertEquals(0.08f, fadeInStart, 0.01f)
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
}

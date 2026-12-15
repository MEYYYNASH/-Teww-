package com.example

import com.example.data.AudioFileImporter
import com.example.data.LyricsParser
import com.example.data.TracklistParser
import com.example.network.ApkUpdateDownloader
import com.example.network.GitHubUpdateChecker
import com.example.network.LinkImportService
import com.example.network.StreamingProvider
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
}

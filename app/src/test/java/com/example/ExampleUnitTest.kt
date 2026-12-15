package com.example

import com.example.data.AudioFileImporter
import com.example.data.TracklistParser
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
}

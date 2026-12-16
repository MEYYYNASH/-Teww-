package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.network.LyricsFetchService
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("TEWW Music", appName)
  }

  @Test
  fun `multi-source online lyrics parsers prefer synced lrc and score metadata`() {
    val lrcLibArray = JSONArray().apply {
      put(
        JSONObject().apply {
          put("trackName", "Blinding Lights")
          put("artistName", "The Weeknd")
          put("duration", 200.0)
          put("plainLyrics", "I've been tryna call\nI've been on my own for long enough")
        }
      )
      put(
        JSONObject().apply {
          put("trackName", "Blinding Lights")
          put("artistName", "The Weeknd")
          put("duration", 201.0)
          put("syncedLyrics", "[00:27.00] I've been tryna call\n[00:30.00] I've been on my own for long enough")
        }
      )
    }
    val bestLrc = LyricsFetchService.pickBestFromLrcLibArray(
      array = lrcLibArray,
      targetTitle = "Blinding Lights",
      targetArtist = "The Weeknd",
      targetDurationSec = 200
    )
    assertNotNull(bestLrc)
    assertTrue(bestLrc!!.isSynced)
    assertEquals("LRCLIB · Synced", bestLrc.sourceLabel)

    val netEaseSynced = LyricsFetchService.parseNetEaseLyricResponse(
      JSONObject().apply {
        put("lrc", JSONObject().apply {
          put("lyric", "[00:12.34] Midnight city lights\n[00:16.78] Keep on glowing bright")
        })
      }
    )
    assertNotNull(netEaseSynced)
    assertTrue(netEaseSynced!!.isSynced)
    assertEquals("NetEase · Synced", netEaseSynced.sourceLabel)

    val netEaseInstrumental = LyricsFetchService.parseNetEaseLyricResponse(
      JSONObject().apply {
        put("lrc", JSONObject().apply {
          put("lyric", "[00:00.00] 纯音乐，请欣赏")
        })
      }
    )
    assertNull(netEaseInstrumental)

    val ovhPlain = LyricsFetchService.parseLyricsOvhResponse(
      JSONObject().apply {
        put("lyrics", "Line one of the verse\nLine two of the chorus\nLine three fading out")
      }
    )
    assertNotNull(ovhPlain)
    assertFalse(ovhPlain!!.isSynced)
    assertEquals("Lyrics.ovh · Plain", ovhPlain.sourceLabel)
  }

  @Test
  fun `khmer translation disk cache persists json and evicts lru entries`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val cacheFile = java.io.File(context.cacheDir, "test_khmer_cache_${System.nanoTime()}.json")
    try {
      val cache = com.example.network.KhmerTranslationDiskCache(cacheFile, maxEntries = 2)
      val t1 = com.example.network.KhmerLyricsTranslation(
        songCacheKey = "k1",
        byLineIndex = mapOf(0 to "សួស្តី"),
        byOriginalText = mapOf("hello" to "សួស្តី")
      )
      val t2 = com.example.network.KhmerLyricsTranslation(
        songCacheKey = "k2",
        byLineIndex = mapOf(0 to "រាត្រីសួស្តី"),
        byOriginalText = mapOf("good night" to "រាត្រីសួស្តី")
      )
      val t3 = com.example.network.KhmerLyricsTranslation(
        songCacheKey = "k3",
        byLineIndex = mapOf(0 to "អរគុណ"),
        byOriginalText = mapOf("thank you" to "អរគុណ")
      )

      cache.put("k1", t1)
      cache.put("k2", t2)
      // Touch k1 so k2 becomes least-recently-used
      assertEquals("សួស្តី", cache.get("k1")?.resolveForLine(0, "Hello"))
      cache.put("k3", t3)
      assertEquals(2, cache.size())
      assertNull(cache.get("k2"))

      // Reload from disk in a brand-new cache instance
      val reloaded = com.example.network.KhmerTranslationDiskCache(cacheFile, maxEntries = 2)
      assertEquals(2, reloaded.size())
      assertEquals("សួស្តី", reloaded.get("k1")?.resolveForLine(99, "  HELLO  "))
      assertEquals("អរគុណ", reloaded.get("k3")?.resolveForLine(0, "Thank you"))

      // Verify JSON response parsers for public Google Translate endpoints
      val gtxBody = """[[["សួស្តីពិភពលោក\n","Hello world\n",null,null,10],["រាត្រីសួស្តី","Good night",null,null,10]],null,"en"]"""
      assertEquals(
        "សួស្តីពិភពលោក\nរាត្រីសួស្តី",
        com.example.network.KhmerLyricsTranslator.parseTranslateSingleResponse(gtxBody)
      )
      val clients5Body = """["សួស្តីពិភពលោក"]"""
      assertEquals(
        "សួស្តីពិភពលោក",
        com.example.network.KhmerLyricsTranslator.parseClients5Response(clients5Body)
      )
    } finally {
      cacheFile.delete()
    }
  }
}

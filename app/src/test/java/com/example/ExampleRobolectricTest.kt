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
}

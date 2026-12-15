package com.example.network

import com.example.data.AudioFileImporter
import com.example.data.SelfHostedServerType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.TimeUnit

data class ServerAlbum(
    val id: String,
    val title: String,
    val artist: String,
    val artworkUrl: String?,
    val songCount: Int,
    val hue: Float
)

data class ServerArtist(
    val id: String,
    val name: String,
    val albumCount: Int
)

data class ServerTrack(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val streamUrl: String,
    val downloadUrl: String,
    val artworkUrl: String?,
    val formatLabel: String,
    val hue: Float
)

data class ServerLibrarySnapshot(
    val serverLabel: String,
    val albums: List<ServerAlbum>,
    val artists: List<ServerArtist>,
    val tracks: List<ServerTrack>
)

sealed interface ServerResult<out T> {
    data class Success<T>(val data: T) : ServerResult<T>
    data class Error(val message: String) : ServerResult<Nothing>
}

/**
 * Optional open-source self-hosted server connector for Navidrome / Subsonic
 * and Jellyfin personal music servers. Zero third-party proxies or paid services.
 */
class SelfHostedServerClient(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()
) {
    suspend fun connectAndBrowse(
        type: SelfHostedServerType,
        rawBaseUrl: String,
        username: String,
        secret: String
    ): ServerResult<ServerLibrarySnapshot> = withContext(Dispatchers.IO) {
        val baseUrl = normalizeBaseUrl(rawBaseUrl)
            ?: return@withContext ServerResult.Error("Enter a valid server URL (e.g. https://music.example.com).")

        when (type) {
            SelfHostedServerType.SUBSONIC -> browseSubsonic(baseUrl, username.trim(), secret)
            SelfHostedServerType.JELLYFIN -> browseJellyfin(baseUrl, username.trim(), secret)
            SelfHostedServerType.NONE -> ServerResult.Error("Select Navidrome/Subsonic or Jellyfin first.")
        }
    }

    suspend fun fetchAlbumTracks(
        type: SelfHostedServerType,
        rawBaseUrl: String,
        username: String,
        secret: String,
        albumId: String
    ): ServerResult<List<ServerTrack>> = withContext(Dispatchers.IO) {
        val baseUrl = normalizeBaseUrl(rawBaseUrl)
            ?: return@withContext ServerResult.Error("Invalid server URL.")
        when (type) {
            SelfHostedServerType.SUBSONIC -> fetchSubsonicAlbumTracks(baseUrl, username.trim(), secret, albumId)
            SelfHostedServerType.JELLYFIN -> fetchJellyfinAlbumTracks(baseUrl, username.trim(), secret, albumId)
            SelfHostedServerType.NONE -> ServerResult.Error("Server not connected.")
        }
    }

    // ---- Subsonic / Navidrome Open API (v1.16.1, MD5 salt+token auth) ----

    private fun subsonicAuthParams(username: String, password: String): String {
        val salt = UUID.randomUUID().toString().replace("-", "").take(12)
        val token = md5Hex(password + salt)
        val u = URLEncoder.encode(username, "UTF-8")
        return "u=$u&t=$token&s=$salt&v=1.16.1&c=TEWWMusic&f=json"
    }

    private fun browseSubsonic(
        baseUrl: String,
        username: String,
        password: String
    ): ServerResult<ServerLibrarySnapshot> {
        if (username.isBlank() || password.isBlank()) {
            return ServerResult.Error("Enter your Subsonic/Navidrome username and password.")
        }
        return try {
            val auth = subsonicAuthParams(username, password)
            val pingJson = getJson("$baseUrl/rest/ping.view?$auth")
                ?: return ServerResult.Error("Could not reach Subsonic/Navidrome server.")
            val pingRoot = pingJson.optJSONObject("subsonic-response")
            if (pingRoot?.optString("status") != "ok") {
                val err = pingRoot?.optJSONObject("error")?.optString("message")
                    ?: "Authentication failed on Subsonic server."
                return ServerResult.Error(err)
            }
            val serverVersion = pingRoot.optString("serverVersion").ifBlank {
                pingRoot.optString("type").ifBlank { "Subsonic" }
            }

            // Albums
            val albumsJson = getJson("$baseUrl/rest/getAlbumList2.view?type=newest&size=24&$auth")
            val albumArr = albumsJson?.optJSONObject("subsonic-response")
                ?.optJSONObject("albumList2")
                ?.optJSONArray("album") ?: JSONArray()
            val albums = mutableListOf<ServerAlbum>()
            for (i in 0 until albumArr.length()) {
                val a = albumArr.optJSONObject(i) ?: continue
                val id = a.optString("id")
                val name = a.optString("name").ifBlank { a.optString("title") }
                val artist = a.optString("artist").ifBlank { "Unknown Artist" }
                val coverId = a.optString("coverArt")
                val coverUrl = if (coverId.isNotBlank()) {
                    "$baseUrl/rest/getCoverArt.view?id=${URLEncoder.encode(coverId, "UTF-8")}&size=400&$auth"
                } else null
                albums.add(
                    ServerAlbum(
                        id = id,
                        title = name.ifBlank { "Untitled Album" },
                        artist = artist,
                        artworkUrl = coverUrl,
                        songCount = a.optInt("songCount", 0),
                        hue = AudioFileImporter.deterministicHue("$name::$artist")
                    )
                )
            }

            // Artists
            val artistsJson = getJson("$baseUrl/rest/getArtists.view?$auth")
            val indexArr = artistsJson?.optJSONObject("subsonic-response")
                ?.optJSONObject("artists")
                ?.optJSONArray("index") ?: JSONArray()
            val artists = mutableListOf<ServerArtist>()
            for (i in 0 until indexArr.length()) {
                val group = indexArr.optJSONObject(i)?.optJSONArray("artist") ?: continue
                for (j in 0 until group.length()) {
                    val ar = group.optJSONObject(j) ?: continue
                    artists.add(
                        ServerArtist(
                            id = ar.optString("id"),
                            name = ar.optString("name"),
                            albumCount = ar.optInt("albumCount", 0)
                        )
                    )
                }
            }

            // Random / quick tracks for instant streaming
            val songsJson = getJson("$baseUrl/rest/getRandomSongs.view?size=20&$auth")
            val songArr = songsJson?.optJSONObject("subsonic-response")
                ?.optJSONObject("randomSongs")
                ?.optJSONArray("song") ?: JSONArray()
            val tracks = parseSubsonicSongs(baseUrl, auth, songArr)

            ServerResult.Success(
                ServerLibrarySnapshot(
                    serverLabel = "Navidrome / Subsonic ($serverVersion)",
                    albums = albums,
                    artists = artists.take(30),
                    tracks = tracks
                )
            )
        } catch (e: Exception) {
            ServerResult.Error("Connection failed: ${e.localizedMessage ?: "Check URL & credentials"}")
        }
    }

    private fun fetchSubsonicAlbumTracks(
        baseUrl: String,
        username: String,
        password: String,
        albumId: String
    ): ServerResult<List<ServerTrack>> {
        return try {
            val auth = subsonicAuthParams(username, password)
            val json = getJson("$baseUrl/rest/getAlbum.view?id=${URLEncoder.encode(albumId, "UTF-8")}&$auth")
                ?: return ServerResult.Error("Could not load album tracks.")
            val songArr = json.optJSONObject("subsonic-response")
                ?.optJSONObject("album")
                ?.optJSONArray("song") ?: JSONArray()
            ServerResult.Success(parseSubsonicSongs(baseUrl, auth, songArr))
        } catch (e: Exception) {
            ServerResult.Error("Failed to load album: ${e.localizedMessage ?: "Network error"}")
        }
    }

    private fun parseSubsonicSongs(baseUrl: String, auth: String, arr: JSONArray): List<ServerTrack> {
        val list = mutableListOf<ServerTrack>()
        for (i in 0 until arr.length()) {
            val s = arr.optJSONObject(i) ?: continue
            val id = s.optString("id")
            if (id.isBlank()) continue
            val title = s.optString("title").ifBlank { "Track" }
            val artist = s.optString("artist").ifBlank { "Unknown Artist" }
            val album = s.optString("album")
            val coverId = s.optString("coverArt")
            val encodedId = URLEncoder.encode(id, "UTF-8")
            list.add(
                ServerTrack(
                    id = id,
                    title = title,
                    artist = artist,
                    album = album,
                    durationMs = s.optLong("duration", 0L) * 1000L,
                    streamUrl = "$baseUrl/rest/stream.view?id=$encodedId&$auth",
                    downloadUrl = "$baseUrl/rest/download.view?id=$encodedId&$auth",
                    artworkUrl = if (coverId.isNotBlank()) {
                        "$baseUrl/rest/getCoverArt.view?id=${URLEncoder.encode(coverId, "UTF-8")}&size=400&$auth"
                    } else null,
                    formatLabel = s.optString("suffix").uppercase().ifBlank { "MP3" },
                    hue = AudioFileImporter.deterministicHue("$title::$artist")
                )
            )
        }
        return list
    }

    // ---- Jellyfin Open REST API ----

    private fun browseJellyfin(
        baseUrl: String,
        username: String,
        passwordOrToken: String
    ): ServerResult<ServerLibrarySnapshot> {
        if (passwordOrToken.isBlank()) {
            return ServerResult.Error("Enter your Jellyfin password or API key.")
        }
        return try {
            val token: String
            val userId: String?
            if (username.isNotBlank()) {
                val payload = JSONObject()
                    .put("Username", username)
                    .put("Pw", passwordOrToken)
                    .toString()
                    .toRequestBody("application/json; charset=utf-8".toMediaType())
                val authReq = Request.Builder()
                    .url("$baseUrl/Users/AuthenticateByName")
                    .header("X-Emby-Authorization", "MediaBrowser Client=\"TEWWMusic\", Device=\"Android\", DeviceId=\"teww-android\", Version=\"2.0.0\"")
                    .post(payload)
                    .build()
                val authJson = client.newCall(authReq).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        return ServerResult.Error("Jellyfin login failed (HTTP ${resp.code}).")
                    }
                    JSONObject(resp.body?.string().orEmpty())
                }
                token = authJson.optString("AccessToken")
                userId = authJson.optJSONObject("User")?.optString("Id")
            } else {
                // Direct API key mode
                token = passwordOrToken
                userId = null
            }

            val itemsPrefix = if (!userId.isNullOrBlank()) "$baseUrl/Users/$userId/Items" else "$baseUrl/Items"
            val albumsJson = getJson(
                "$itemsPrefix?IncludeItemTypes=MusicAlbum&Recursive=true&SortBy=DateCreated&SortOrder=Descending&Limit=24&api_key=${URLEncoder.encode(token, "UTF-8")}"
            )
            val albumArr = albumsJson?.optJSONArray("Items") ?: JSONArray()
            val albums = mutableListOf<ServerAlbum>()
            for (i in 0 until albumArr.length()) {
                val a = albumArr.optJSONObject(i) ?: continue
                val id = a.optString("Id")
                val name = a.optString("Name").ifBlank { "Album" }
                val artist = a.optString("AlbumArtist").ifBlank { "Jellyfin Artist" }
                albums.add(
                    ServerAlbum(
                        id = id,
                        title = name,
                        artist = artist,
                        artworkUrl = "$baseUrl/Items/$id/Images/Primary?maxWidth=400&api_key=${URLEncoder.encode(token, "UTF-8")}",
                        songCount = a.optInt("ChildCount", 0),
                        hue = AudioFileImporter.deterministicHue("$name::$artist")
                    )
                )
            }

            val tracksJson = getJson(
                "$itemsPrefix?IncludeItemTypes=Audio&Recursive=true&SortBy=Random&Limit=20&api_key=${URLEncoder.encode(token, "UTF-8")}"
            )
            val tracks = parseJellyfinTracks(baseUrl, token, tracksJson?.optJSONArray("Items") ?: JSONArray())

            ServerResult.Success(
                ServerLibrarySnapshot(
                    serverLabel = "Jellyfin Personal Server",
                    albums = albums,
                    artists = emptyList(),
                    tracks = tracks
                )
            )
        } catch (e: Exception) {
            ServerResult.Error("Jellyfin connection failed: ${e.localizedMessage ?: "Check URL & credentials"}")
        }
    }

    private fun fetchJellyfinAlbumTracks(
        baseUrl: String,
        username: String,
        passwordOrToken: String,
        albumId: String
    ): ServerResult<List<ServerTrack>> {
        val snap = browseJellyfin(baseUrl, username, passwordOrToken)
        if (snap is ServerResult.Error) return snap
        return try {
            val token = if (username.isNotBlank()) {
                val payload = JSONObject().put("Username", username).put("Pw", passwordOrToken)
                    .toString().toRequestBody("application/json; charset=utf-8".toMediaType())
                val req = Request.Builder()
                    .url("$baseUrl/Users/AuthenticateByName")
                    .header("X-Emby-Authorization", "MediaBrowser Client=\"TEWWMusic\", Device=\"Android\", DeviceId=\"teww-android\", Version=\"2.0.0\"")
                    .post(payload).build()
                client.newCall(req).execute().use { JSONObject(it.body?.string().orEmpty()).optString("AccessToken") }
            } else passwordOrToken
            val json = getJson(
                "$baseUrl/Items?ParentId=${URLEncoder.encode(albumId, "UTF-8")}&IncludeItemTypes=Audio&SortBy=IndexNumber&api_key=${URLEncoder.encode(token, "UTF-8")}"
            )
            ServerResult.Success(parseJellyfinTracks(baseUrl, token, json?.optJSONArray("Items") ?: JSONArray()))
        } catch (e: Exception) {
            ServerResult.Error("Could not load Jellyfin album: ${e.localizedMessage ?: "Error"}")
        }
    }

    private fun parseJellyfinTracks(baseUrl: String, token: String, arr: JSONArray): List<ServerTrack> {
        val encToken = URLEncoder.encode(token, "UTF-8")
        val list = mutableListOf<ServerTrack>()
        for (i in 0 until arr.length()) {
            val s = arr.optJSONObject(i) ?: continue
            val id = s.optString("Id")
            if (id.isBlank()) continue
            val title = s.optString("Name").ifBlank { "Track" }
            val artistsArr = s.optJSONArray("Artists")
            val artist = if (artistsArr != null && artistsArr.length() > 0) artistsArr.optString(0) else "Jellyfin"
            val album = s.optString("Album")
            val ticks = s.optLong("RunTimeTicks", 0L)
            list.add(
                ServerTrack(
                    id = id,
                    title = title,
                    artist = artist,
                    album = album,
                    durationMs = ticks / 10_000L,
                    streamUrl = "$baseUrl/Audio/$id/stream?static=true&api_key=$encToken",
                    downloadUrl = "$baseUrl/Items/$id/Download?api_key=$encToken",
                    artworkUrl = "$baseUrl/Items/$id/Images/Primary?maxWidth=400&api_key=$encToken",
                    formatLabel = "AUDIO",
                    hue = AudioFileImporter.deterministicHue("$title::$artist")
                )
            )
        }
        return list
    }

    private fun getJson(url: String): JSONObject? {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "TEWW-Music-Android/2.0")
            .build()
        return client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use null
            val body = resp.body?.string().orEmpty()
            if (body.isBlank()) null else JSONObject(body)
        }
    }

    private fun normalizeBaseUrl(raw: String): String? {
        val trimmed = raw.trim().trimEnd('/')
        if (trimmed.isEmpty()) return null
        return if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) trimmed else "https://$trimmed"
    }

    private fun md5Hex(value: String): String {
        val digest = MessageDigest.getInstance("MD5").digest(value.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }
}

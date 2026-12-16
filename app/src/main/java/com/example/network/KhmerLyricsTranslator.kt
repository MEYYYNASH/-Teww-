package com.example.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

enum class ScriptFamily(val sourceLangCode: String) {
    KHMER("km"),
    HANGUL("ko"),
    JAPANESE_KANA("ja"),
    CJK("zh-CN"),
    THAI("th"),
    LAO("lo"),
    MYANMAR("my"),
    VIETNAMESE("vi"),
    CYRILLIC("auto"),
    ARABIC("ar"),
    DEVANAGARI("hi"),
    LATIN("auto"),
    OTHER("auto")
}

data class KhmerLyricsTranslation(
    val songCacheKey: String,
    val byLineIndex: Map<Int, String>,
    val byOriginalText: Map<String, String>,
    val alreadyKhmer: Boolean = false,
    val fromCache: Boolean = false
) {
    /**
     * Resolves the inline Khmer translation for a given lyric line using index lookup first,
     * then normalized original-text fallback lookup so repeated chorus lines always match.
     */
    fun resolveForLine(index: Int, originalText: String): String? {
        byLineIndex[index]?.takeIf { it.isNotBlank() }?.let { return it }
        return byOriginalText[normalizeLookupKey(originalText)]?.takeIf { it.isNotBlank() }
    }

    companion object {
        fun normalizeLookupKey(text: String): String =
            text.trim().replace(Regex("\\s+"), " ").lowercase()
    }
}

sealed interface KhmerTranslationResult {
    data class Success(val translation: KhmerLyricsTranslation) : KhmerTranslationResult
    data class AlreadyInKhmer(val translation: KhmerLyricsTranslation) : KhmerTranslationResult
    data class Error(val message: String) : KhmerTranslationResult
}

/**
 * Persistent on-device LRU JSON disk cache storing up to 200 translated songs so
 * replayed tracks display inline Khmer lyrics instantly offline with zero network calls.
 */
class KhmerTranslationDiskCache(
    private val cacheFile: File?,
    private val maxEntries: Int = 200
) {
    private val lock = Any()
    private val lru = LinkedHashMap<String, KhmerLyricsTranslation>(32, 0.75f, true)
    private var loadedFromDisk = false

    fun get(cacheKey: String): KhmerLyricsTranslation? = synchronized(lock) {
        ensureLoaded()
        lru[cacheKey]?.copy(fromCache = true)
    }

    fun put(cacheKey: String, translation: KhmerLyricsTranslation) = synchronized(lock) {
        ensureLoaded()
        lru[cacheKey] = translation.copy(fromCache = false)
        while (lru.size > maxEntries) {
            val eldestKey = lru.entries.firstOrNull()?.key ?: break
            lru.remove(eldestKey)
        }
        persistToDisk()
    }

    fun size(): Int = synchronized(lock) {
        ensureLoaded()
        lru.size
    }

    private fun ensureLoaded() {
        if (loadedFromDisk) return
        loadedFromDisk = true
        val file = cacheFile ?: return
        if (!file.exists()) return
        runCatching {
            val raw = file.readText(Charsets.UTF_8)
            if (raw.isBlank()) return
            val root = JSONObject(raw)
            val entries = root.optJSONArray("entries") ?: return
            for (i in 0 until entries.length()) {
                val obj = entries.optJSONObject(i) ?: continue
                val key = obj.optString("key").takeIf { it.isNotBlank() } ?: continue
                val alreadyKhmer = obj.optBoolean("alreadyKhmer", false)
                val idxMap = mutableMapOf<Int, String>()
                val idxObj = obj.optJSONObject("byIndex")
                if (idxObj != null) {
                    val keys = idxObj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        val idx = k.toIntOrNull() ?: continue
                        val v = idxObj.optString(k)
                        if (v.isNotBlank()) idxMap[idx] = v
                    }
                }
                val textMap = mutableMapOf<String, String>()
                val textObj = obj.optJSONObject("byText")
                if (textObj != null) {
                    val keys = textObj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        val v = textObj.optString(k)
                        if (v.isNotBlank()) textMap[k] = v
                    }
                }
                lru[key] = KhmerLyricsTranslation(
                    songCacheKey = key,
                    byLineIndex = idxMap,
                    byOriginalText = textMap,
                    alreadyKhmer = alreadyKhmer,
                    fromCache = true
                )
            }
        }
    }

    private fun persistToDisk() {
        val file = cacheFile ?: return
        runCatching {
            file.parentFile?.mkdirs()
            val arr = JSONArray()
            for ((key, item) in lru.entries) {
                val obj = JSONObject()
                obj.put("key", key)
                obj.put("alreadyKhmer", item.alreadyKhmer)
                val idxObj = JSONObject()
                item.byLineIndex.forEach { (i, v) -> idxObj.put(i.toString(), v) }
                obj.put("byIndex", idxObj)
                val textObj = JSONObject()
                item.byOriginalText.forEach { (k, v) -> textObj.put(k, v) }
                obj.put("byText", textObj)
                arr.put(obj)
            }
            val root = JSONObject().put("entries", arr)
            val tmp = File(file.parentFile, "${file.name}.tmp")
            tmp.writeText(root.toString(), Charsets.UTF_8)
            if (!tmp.renameTo(file)) {
                file.writeText(root.toString(), Charsets.UTF_8)
                tmp.delete()
            }
        }
    }
}

/**
 * Real-Time All-Language to Khmer (ខ្មែរ) Inline Lyrics Translation Engine (Zero API Key / Zero Sign-In):
 * - Auto-detects & skips instrumental markers and lines already written in Khmer (\u1780-\u17FF).
 * - Groups unique lines by Unicode script family so mixed-language songs (K-Pop/J-Pop/Thai + English)
 *   detect and translate cleanly.
 * - Deduplicates repeated chorus lines, batches in parallel chunks (max 3 concurrent requests),
 *   and recursively splits batches if line counts ever drift so every translated line aligns 1-to-1.
 * - Multi-endpoint fallback across public Google Translate endpoints + 200-song LRU JSON disk cache.
 */
class KhmerLyricsTranslator(
    cacheFile: File? = null,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(16, TimeUnit.SECONDS)
        .writeTimeout(12, TimeUnit.SECONDS)
        .build(),
    private val batchTranslatorOverride: (suspend (lines: List<String>, sourceLang: String) -> List<String>?)? = null
) {
    private val diskCache = KhmerTranslationDiskCache(cacheFile, maxEntries = 200)

    suspend fun translateLinesToKhmer(
        songKey: String,
        lines: List<String>,
        forceRefresh: Boolean = false
    ): KhmerTranslationResult = withContext(Dispatchers.IO) {
        if (lines.isEmpty()) {
            return@withContext KhmerTranslationResult.Error("No lyric lines available to translate")
        }

        val cacheKey = buildCacheKey(songKey, lines)
        if (!forceRefresh) {
            diskCache.get(cacheKey)?.let { cached ->
                return@withContext if (cached.alreadyKhmer) {
                    KhmerTranslationResult.AlreadyInKhmer(cached)
                } else {
                    KhmerTranslationResult.Success(cached)
                }
            }
        }

        val translatableByIndex = mutableMapOf<Int, String>()
        var nonInstrumentalCount = 0
        var khmerLineCount = 0

        lines.forEachIndexed { idx, raw ->
            val clean = raw.trim()
            if (isInstrumentalOrEmpty(clean)) return@forEachIndexed
            nonInstrumentalCount++
            if (isPredominantlyKhmer(clean)) {
                khmerLineCount++
                return@forEachIndexed
            }
            translatableByIndex[idx] = clean
        }

        if (nonInstrumentalCount == 0) {
            return@withContext KhmerTranslationResult.Error("Lyrics contain only instrumental markers")
        }

        if (translatableByIndex.isEmpty() && khmerLineCount > 0) {
            val khmerResult = KhmerLyricsTranslation(
                songCacheKey = cacheKey,
                byLineIndex = emptyMap(),
                byOriginalText = emptyMap(),
                alreadyKhmer = true,
                fromCache = false
            )
            diskCache.put(cacheKey, khmerResult)
            return@withContext KhmerTranslationResult.AlreadyInKhmer(khmerResult)
        }

        // Deduplicate repeated chorus lines & group by Unicode script family
        val uniqueLinesByScript = linkedMapOf<ScriptFamily, MutableList<String>>()
        val seenNormalized = hashSetOf<String>()
        for (lineText in translatableByIndex.values) {
            val norm = KhmerLyricsTranslation.normalizeLookupKey(lineText)
            if (seenNormalized.add(norm)) {
                val script = detectScriptFamily(lineText)
                uniqueLinesByScript.getOrPut(script) { mutableListOf() }.add(lineText)
            }
        }

        // Chunk each script group (max 12 lines or ~900 chars per request)
        val chunks = mutableListOf<Pair<String, List<String>>>()
        for ((script, groupLines) in uniqueLinesByScript) {
            var currentChunk = mutableListOf<String>()
            var currentChars = 0
            for (line in groupLines) {
                if (currentChunk.isNotEmpty() &&
                    (currentChunk.size >= MAX_LINES_PER_CHUNK || currentChars + line.length > MAX_CHARS_PER_CHUNK)
                ) {
                    chunks.add(script.sourceLangCode to currentChunk)
                    currentChunk = mutableListOf()
                    currentChars = 0
                }
                currentChunk.add(line)
                currentChars += line.length + 1
            }
            if (currentChunk.isNotEmpty()) {
                chunks.add(script.sourceLangCode to currentChunk)
            }
        }

        // Execute up to 3 parallel requests with recursive split on line-count drift
        val semaphore = Semaphore(MAX_CONCURRENT_REQUESTS)
        val translatedUniqueMap = mutableMapOf<String, String>()
        var anyFailed = false

        val chunkResults = coroutineScope {
            chunks.map { (sourceLang, chunkLines) ->
                async {
                    semaphore.withPermit {
                        translateChunkStrict1To1(chunkLines, sourceLang)
                    }
                }
            }.awaitAll()
        }

        chunkResults.forEachIndexed { idx, resultPairs ->
            val expected = chunks[idx].second
            if (resultPairs == null || resultPairs.isEmpty()) {
                anyFailed = true
            } else {
                resultPairs.forEach { (orig, khmer) ->
                    if (khmer.isNotBlank()) {
                        translatedUniqueMap[KhmerLyricsTranslation.normalizeLookupKey(orig)] = khmer.trim()
                    }
                }
                if (resultPairs.size < expected.size) {
                    anyFailed = true
                }
            }
        }

        if (translatedUniqueMap.isEmpty()) {
            return@withContext KhmerTranslationResult.Error(
                "Offline or translation service unreachable. Tap Retry to translate."
            )
        }

        // Align 1-to-1 back onto every original line index + normalized text fallback map
        val byLineIndex = mutableMapOf<Int, String>()
        val byOriginalText = mutableMapOf<String, String>()
        for ((idx, original) in translatableByIndex) {
            val norm = KhmerLyricsTranslation.normalizeLookupKey(original)
            val khmer = translatedUniqueMap[norm]
            if (!khmer.isNullOrBlank()) {
                byLineIndex[idx] = khmer
                byOriginalText[norm] = khmer
            }
        }

        val finalTranslation = KhmerLyricsTranslation(
            songCacheKey = cacheKey,
            byLineIndex = byLineIndex,
            byOriginalText = byOriginalText,
            alreadyKhmer = false,
            fromCache = false
        )
        // Only cache complete translations (or substantial ones) so partial offline attempts can retry cleanly
        if (!anyFailed || byLineIndex.size >= (translatableByIndex.size * 0.8f).toInt()) {
            diskCache.put(cacheKey, finalTranslation)
        }
        KhmerTranslationResult.Success(finalTranslation)
    }

    /**
     * Translates a batch of lines and guarantees 1-to-1 alignment:
     * if the returned line count drifts from `lines.size`, recursively bisects the batch
     * down to individual lines so timestamps and translations never misalign.
     */
    private suspend fun translateChunkStrict1To1(
        lines: List<String>,
        sourceLang: String
    ): List<Pair<String, String>>? {
        if (lines.isEmpty()) return emptyList()

        val translated = translateBatchViaFallback(lines, sourceLang)
        if (translated != null && translated.size == lines.size) {
            return lines.zip(translated)
        }

        if (lines.size == 1) {
            val single = translated?.joinToString(" ")?.trim()
            return if (!single.isNullOrBlank()) listOf(lines[0] to single) else null
        }

        // Recursive bisection on line-count drift or batch failure
        val mid = lines.size / 2
        val left = translateChunkStrict1To1(lines.subList(0, mid), sourceLang)
        val right = translateChunkStrict1To1(lines.subList(mid, lines.size), sourceLang)
        if (left == null && right == null) return null
        return (left.orEmpty()) + (right.orEmpty())
    }

    private suspend fun translateBatchViaFallback(
        lines: List<String>,
        sourceLang: String
    ): List<String>? {
        batchTranslatorOverride?.let { override ->
            return override(lines, sourceLang)
        }

        val joined = lines.joinToString("\n")
        val endpoints: List<() -> String?> = listOf(
            { requestGoogleTranslatePostGtx(joined, sourceLang) },
            { requestGoogleTranslateGetGtx(joined, sourceLang) },
            { requestClients5DictChrome(joined, sourceLang) },
            { requestGoogleTranslateClientAt(joined, sourceLang) }
        )

        for (call in endpoints) {
            val raw = runCatching { call() }.getOrNull()
            if (!raw.isNullOrBlank()) {
                val split = raw.split('\n').map { it.trim() }.filter { it.isNotEmpty() }
                if (split.isNotEmpty()) return split
            }
        }
        return null
    }

    private fun requestGoogleTranslatePostGtx(text: String, sl: String): String? {
        val url = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=$sl&tl=km&dt=t"
        val body = FormBody.Builder().add("q", text).build()
        val req = Request.Builder()
            .url(url)
            .post(body)
            .header("User-Agent", USER_AGENT)
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            return parseTranslateSingleResponse(resp.body?.string().orEmpty())
        }
    }

    private fun requestGoogleTranslateGetGtx(text: String, sl: String): String? {
        val encoded = URLEncoder.encode(text, "UTF-8")
        val url = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=$sl&tl=km&dt=t&q=$encoded"
        val req = Request.Builder()
            .url(url)
            .get()
            .header("User-Agent", USER_AGENT)
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            return parseTranslateSingleResponse(resp.body?.string().orEmpty())
        }
    }

    private fun requestClients5DictChrome(text: String, sl: String): String? {
        val encoded = URLEncoder.encode(text, "UTF-8")
        val url = "https://clients5.google.com/translate_a/t?client=dict-chrome-ex&sl=$sl&tl=km&q=$encoded"
        val req = Request.Builder()
            .url(url)
            .get()
            .header("User-Agent", USER_AGENT)
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            return parseClients5Response(resp.body?.string().orEmpty())
        }
    }

    private fun requestGoogleTranslateClientAt(text: String, sl: String): String? {
        val url = "https://translate.google.com/translate_a/single?client=at&sl=$sl&tl=km&dt=t"
        val body = FormBody.Builder().add("q", text).build()
        val req = Request.Builder()
            .url(url)
            .post(body)
            .header("User-Agent", USER_AGENT)
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            return parseTranslateSingleResponse(resp.body?.string().orEmpty())
        }
    }

    companion object {
        private const val MAX_LINES_PER_CHUNK = 12
        private const val MAX_CHARS_PER_CHUNK = 900
        private const val MAX_CONCURRENT_REQUESTS = 3
        private const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

        private val INSTRUMENTAL_REGEX = Regex(
            "^(?:[♪♫♩♬🎵🎶•·.\\-_~=*\\s()\\[\\]]+|\\[?\\(?(?:instrumental|music|intro|outro|interlude|solo|bridge|break|beat)\\)?\\]?)$",
            RegexOption.IGNORE_CASE
        )

        private val VIETNAMESE_SPECIFIC_CHARS = setOf(
            'ă', 'â', 'đ', 'ê', 'ô', 'ơ', 'ư',
            'ạ', 'ả', 'ấ', 'ầ', 'ẩ', 'ẫ', 'ậ', 'ắ', 'ằ', 'ẳ', 'ẵ', 'ặ',
            'ẹ', 'ẻ', 'ẽ', 'ế', 'ề', 'ể', 'ễ', 'ệ',
            'ỉ', 'ị', 'ọ', 'ỏ', 'ố', 'ồ', 'ổ', 'ỗ', 'ộ', 'ớ', 'ờ', 'ở', 'ỡ', 'ợ',
            'ụ', 'ủ', 'ứ', 'ừ', 'ử', 'ữ', 'ự', 'ỳ', 'ỵ', 'ỷ', 'ỹ'
        )

        fun isInstrumentalOrEmpty(line: String): Boolean {
            val t = line.trim()
            if (t.isEmpty()) return true
            if (INSTRUMENTAL_REGEX.matches(t)) return true
            // Pure punctuation / symbols with no letters or digits
            return t.none { it.isLetter() }
        }

        fun isPredominantlyKhmer(line: String): Boolean {
            var letters = 0
            var khmer = 0
            for (ch in line) {
                val code = ch.code
                if (code in 0x1780..0x17FF || code in 0x19E0..0x19FF) {
                    khmer++
                    letters++
                } else if (ch.isLetter()) {
                    letters++
                }
            }
            return letters > 0 && (khmer.toFloat() / letters.toFloat()) >= 0.40f
        }

        fun detectScriptFamily(line: String): ScriptFamily {
            var khmer = 0
            var hangul = 0
            var kana = 0
            var cjk = 0
            var thai = 0
            var lao = 0
            var myanmar = 0
            var vietnamese = 0
            var cyrillic = 0
            var arabic = 0
            var devanagari = 0
            var latin = 0

            for (ch in line) {
                val code = ch.code
                when {
                    code in 0x1780..0x17FF -> khmer++
                    code in 0xAC00..0xD7AF || code in 0x1100..0x11FF || code in 0x3130..0x318F -> hangul++
                    code in 0x3040..0x30FF || code in 0xFF66..0xFF9F -> kana++
                    code in 0x4E00..0x9FFF || code in 0x3400..0x4DBF -> cjk++
                    code in 0x0E00..0x0E7F -> thai++
                    code in 0x0E80..0x0EFF -> lao++
                    code in 0x1000..0x109F -> myanmar++
                    code in 0x0400..0x04FF -> cyrillic++
                    code in 0x0600..0x06FF || code in 0x0750..0x077F -> arabic++
                    code in 0x0900..0x097F -> devanagari++
                    ch.lowercaseChar() in VIETNAMESE_SPECIFIC_CHARS -> {
                        vietnamese++
                        latin++
                    }
                    code in 0x0041..0x024F -> latin++
                }
            }

            if (khmer > 0 && khmer >= maxOf(hangul, kana, cjk, thai, latin)) return ScriptFamily.KHMER
            if (hangul >= 2 || (hangul > 0 && hangul >= latin)) return ScriptFamily.HANGUL
            if (kana > 0) return ScriptFamily.JAPANESE_KANA
            if (cjk >= 2 || (cjk > 0 && cjk >= latin)) return ScriptFamily.CJK
            if (thai > 0 && thai >= latin) return ScriptFamily.THAI
            if (lao > 0 && lao >= latin) return ScriptFamily.LAO
            if (myanmar > 0 && myanmar >= latin) return ScriptFamily.MYANMAR
            if (vietnamese >= 1 && latin > 0) return ScriptFamily.VIETNAMESE
            if (cyrillic > 0 && cyrillic >= latin) return ScriptFamily.CYRILLIC
            if (arabic > 0 && arabic >= latin) return ScriptFamily.ARABIC
            if (devanagari > 0 && devanagari >= latin) return ScriptFamily.DEVANAGARI
            if (latin > 0) return ScriptFamily.LATIN
            return ScriptFamily.OTHER
        }

        fun parseTranslateSingleResponse(body: String): String? = runCatching {
            val root = JSONArray(body)
            val segments = root.optJSONArray(0) ?: return@runCatching null
            val sb = StringBuilder()
            for (i in 0 until segments.length()) {
                val seg = segments.optJSONArray(i) ?: continue
                val piece = seg.optString(0)
                if (piece.isNotEmpty() && piece != "null") {
                    sb.append(piece)
                }
            }
            sb.toString().takeIf { it.isNotBlank() }
        }.getOrNull()

        fun parseClients5Response(body: String): String? = runCatching {
            val trimmed = body.trim()
            if (trimmed.startsWith("[")) {
                val arr = JSONArray(trimmed)
                val sb = StringBuilder()
                for (i in 0 until arr.length()) {
                    val item = arr.opt(i)
                    when (item) {
                        is String -> sb.append(item)
                        is JSONArray -> sb.append(item.optString(0))
                    }
                }
                sb.toString().takeIf { it.isNotBlank() }
            } else {
                val obj = JSONObject(trimmed)
                val sentences = obj.optJSONArray("sentences") ?: return@runCatching null
                val sb = StringBuilder()
                for (i in 0 until sentences.length()) {
                    sb.append(sentences.optJSONObject(i)?.optString("trans").orEmpty())
                }
                sb.toString().takeIf { it.isNotBlank() }
            }
        }.getOrNull()

        fun buildCacheKey(songKey: String, lines: List<String>): String {
            val digest = MessageDigest.getInstance("SHA-256")
            digest.update(songKey.toByteArray(Charsets.UTF_8))
            digest.update(0)
            lines.forEach {
                digest.update(it.trim().toByteArray(Charsets.UTF_8))
                digest.update('\n'.code.toByte())
            }
            return digest.digest().take(12).joinToString("") { "%02x".format(it) }
        }
    }
}

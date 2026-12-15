package com.example.network

import java.util.concurrent.ConcurrentHashMap

/**
 * Thread-safe registry storing required User-Agent and custom HTTP headers per resolved
 * audio stream URL so both Media3 ExoPlayer and the 512 KB chunked OkHttp downloader
 * send identical compliant headers for every stream candidate.
 */
object StreamHeaderRegistry {
    const val DEFAULT_USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    private val userAgentsByUrl = ConcurrentHashMap<String, String>()
    private val customHeadersByUrl = ConcurrentHashMap<String, Map<String, String>>()

    fun register(
        streamUrl: String,
        userAgent: String = DEFAULT_USER_AGENT,
        extraHeaders: Map<String, String> = emptyMap()
    ) {
        if (streamUrl.isBlank()) return
        if (userAgentsByUrl.size > 400) {
            userAgentsByUrl.clear()
            customHeadersByUrl.clear()
        }
        userAgentsByUrl[streamUrl] = userAgent
        if (extraHeaders.isNotEmpty()) {
            customHeadersByUrl[streamUrl] = extraHeaders
        }
    }

    fun getUserAgent(streamUrl: String): String {
        return userAgentsByUrl[streamUrl] ?: DEFAULT_USER_AGENT
    }

    fun getExtraHeaders(streamUrl: String): Map<String, String> {
        return customHeadersByUrl[streamUrl].orEmpty()
    }
}

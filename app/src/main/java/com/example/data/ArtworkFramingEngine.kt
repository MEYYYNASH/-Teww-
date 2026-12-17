package com.example.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Rect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import coil.size.Size
import coil.transform.Transformation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

/**
 * Strips baked-in letterbox / pillarbox bars (black YouTube 4:3 frames, dark-grey video borders,
 * or solid neutral padding) from album artwork bitmaps and resolves the trimmed natural aspect
 * ratio so artwork renders edge-to-edge without black bars or unintended cropping.
 */
object ArtworkFramingEngine {

    private val aspectRatioCache = ConcurrentHashMap<String, Float>()

    val BorderlessTransformation: Transformation = object : Transformation {
        override val cacheKey: String = "teww_borderless_art_v3"

        override suspend fun transform(input: Bitmap, size: Size): Bitmap {
            return trimLetterboxAndPillarbox(input)
        }
    }

    /**
     * Pure pixel-array detector suitable for both Android Bitmaps and fast JVM unit tests.
     * Runs up to 2 passes so two-stage borders (e.g. outer black top/bottom bars + inner grey
     * left/right pillarboxes from YouTube video frames) are both stripped cleanly.
     *
     * Returns `[left, top, right, bottom]` in pixel coordinates.
     */
    fun detectContentBoundsFromPixels(
        pixels: IntArray,
        width: Int,
        height: Int
    ): IntArray {
        if (width < 24 || height < 24 || pixels.size < width * height) {
            return intArrayOf(0, 0, width, height)
        }

        var left = 0
        var top = 0
        var right = width
        var bottom = height

        val minRemainW = (width * 0.45f).toInt().coerceAtLeast(16)
        val minRemainH = (height * 0.45f).toInt().coerceAtLeast(16)

        repeat(2) { passIndex ->
            val curW = right - left
            val curH = bottom - top
            if (curW <= minRemainW || curH <= minRemainH) return@repeat

            val maxTrimV = ((curH * if (passIndex == 0) 0.28f else 0.22f).toInt()).coerceAtLeast(0)
            val maxTrimH = ((curW * if (passIndex == 0) 0.28f else 0.22f).toInt()).coerceAtLeast(0)

            var nextTop = top
            var nextBottom = bottom
            var nextLeft = left
            var nextRight = right

            // Top bar scan
            val topAnchor = sampleRowAnchor(pixels, width, nextTop, nextLeft, nextRight)
            if (topAnchor != null) {
                var y = nextTop
                val limit = (nextTop + maxTrimV).coerceAtMost(nextBottom - minRemainH)
                while (y < limit && isRowUniformNeutral(pixels, width, y, nextLeft, nextRight, topAnchor)) {
                    y++
                }
                if (y - nextTop >= 2) nextTop = y
            }

            // Bottom bar scan
            val bottomAnchor = sampleRowAnchor(pixels, width, nextBottom - 1, nextLeft, nextRight)
            if (bottomAnchor != null) {
                var y = nextBottom - 1
                val limit = (nextBottom - 1 - maxTrimV).coerceAtLeast(nextTop + minRemainH)
                while (y > limit && isRowUniformNeutral(pixels, width, y, nextLeft, nextRight, bottomAnchor)) {
                    y--
                }
                if ((nextBottom - 1) - y >= 2) nextBottom = y + 1
            }

            // Left bar scan
            val leftAnchor = sampleColAnchor(pixels, width, nextLeft, nextTop, nextBottom)
            if (leftAnchor != null) {
                var x = nextLeft
                val limit = (nextLeft + maxTrimH).coerceAtMost(nextRight - minRemainW)
                while (x < limit && isColUniformNeutral(pixels, width, x, nextTop, nextBottom, leftAnchor)) {
                    x++
                }
                if (x - nextLeft >= 2) nextLeft = x
            }

            // Right bar scan
            val rightAnchor = sampleColAnchor(pixels, width, nextRight - 1, nextTop, nextBottom)
            if (rightAnchor != null) {
                var x = nextRight - 1
                val limit = (nextRight - 1 - maxTrimH).coerceAtLeast(nextLeft + minRemainW)
                while (x > limit && isColUniformNeutral(pixels, width, x, nextTop, nextBottom, rightAnchor)) {
                    x--
                }
                if ((nextRight - 1) - x >= 2) nextRight = x + 1
            }

            // Apply only if meaningful trim (>1.5% on at least one axis) and safe remaining area
            val vChanged = (nextTop - top) + (bottom - nextBottom) >= (curH * 0.02f).toInt().coerceAtLeast(2)
            val hChanged = (nextLeft - left) + (right - nextRight) >= (curW * 0.02f).toInt().coerceAtLeast(2)

            if (vChanged && (nextBottom - nextTop) >= minRemainH) {
                top = nextTop
                bottom = nextBottom
            }
            if (hChanged && (nextRight - nextLeft) >= minRemainW) {
                left = nextLeft
                right = nextRight
            }
            if (!vChanged && !hChanged) return@repeat
        }

        return intArrayOf(left, top, right, bottom)
    }

    fun detectContentBounds(bitmap: Bitmap): Rect {
        val w = bitmap.width
        val h = bitmap.height
        if (w < 24 || h < 24) return Rect(0, 0, w, h)

        val maxProbe = 240
        val scale = if (w > maxProbe || h > maxProbe) {
            maxProbe.toFloat() / maxOf(w, h).toFloat()
        } else {
            1f
        }
        val probeW = (w * scale).toInt().coerceAtLeast(1)
        val probeH = (h * scale).toInt().coerceAtLeast(1)
        val probeBmp = if (probeW != w || probeH != h) {
            Bitmap.createScaledBitmap(bitmap, probeW, probeH, true)
        } else {
            bitmap
        }

        val pixels = IntArray(probeW * probeH)
        try {
            probeBmp.getPixels(pixels, 0, probeW, 0, 0, probeW, probeH)
        } finally {
            if (probeBmp !== bitmap) probeBmp.recycle()
        }

        val b = detectContentBoundsFromPixels(pixels, probeW, probeH)
        val left = ((b[0].toFloat() / probeW) * w).toInt().coerceIn(0, w - 1)
        val top = ((b[1].toFloat() / probeH) * h).toInt().coerceIn(0, h - 1)
        val right = ((b[2].toFloat() / probeW) * w).toInt().coerceIn(left + 1, w)
        val bottom = ((b[3].toFloat() / probeH) * h).toInt().coerceIn(top + 1, h)
        return Rect(left, top, right, bottom)
    }

    fun trimLetterboxAndPillarbox(input: Bitmap): Bitmap {
        val bounds = runCatching { detectContentBounds(input) }.getOrNull() ?: return input
        val cw = bounds.width()
        val ch = bounds.height()
        if (cw <= 0 || ch <= 0) return input
        if (bounds.left == 0 && bounds.top == 0 && cw == input.width && ch == input.height) {
            return input
        }
        return runCatching {
            Bitmap.createBitmap(input, bounds.left, bounds.top, cw, ch)
        }.getOrDefault(input)
    }

    fun resolveCachedLocalAspectRatio(artworkPath: String?): Float? {
        if (artworkPath.isNullOrBlank() || artworkPath.startsWith("http", ignoreCase = true)) {
            return null
        }
        val file = File(artworkPath)
        if (!file.exists()) return null
        val cacheKey = "${file.absolutePath}:${file.lastModified()}:${file.length()}"
        aspectRatioCache[cacheKey]?.let { return it }

        val ratio = runCatching {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, opts)
            if (opts.outWidth <= 0 || opts.outHeight <= 0) return@runCatching null

            val sample = (maxOf(opts.outWidth, opts.outHeight) / 240).coerceAtLeast(1)
            val bmp = BitmapFactory.decodeFile(
                file.absolutePath,
                BitmapFactory.Options().apply { inSampleSize = sample }
            ) ?: return@runCatching (opts.outWidth.toFloat() / opts.outHeight.toFloat())

            try {
                val rect = detectContentBounds(bmp)
                (rect.width().toFloat() / rect.height().coerceAtLeast(1).toFloat())
                    .coerceIn(0.45f, 2.4f)
            } finally {
                bmp.recycle()
            }
        }.getOrNull()

        if (ratio != null) {
            aspectRatioCache[cacheKey] = ratio
        }
        return ratio
    }

    private fun sampleRowAnchor(
        pixels: IntArray,
        stride: Int,
        y: Int,
        left: Int,
        right: Int
    ): IntArray? {
        val span = right - left
        if (span < 8) return null
        val margin = (span * 0.04f).toInt()
        val sLeft = left + margin
        val sRight = (right - 1 - margin).coerceAtLeast(sLeft + 1)
        val count = 40
        var sumR = 0
        var sumG = 0
        var sumB = 0
        for (i in 0 until count) {
            val x = sLeft + ((sRight - sLeft) * i) / (count - 1).coerceAtLeast(1)
            val p = pixels[y * stride + x]
            sumR += (p ushr 16) and 0xFF
            sumG += (p ushr 8) and 0xFF
            sumB += p and 0xFF
        }
        val anchor = intArrayOf(sumR / count, sumG / count, sumB / count)
        if (!isNeutralBarColor(anchor[0], anchor[1], anchor[2])) return null
        return if (isRowUniformNeutral(pixels, stride, y, left, right, anchor)) anchor else null
    }

    private fun sampleColAnchor(
        pixels: IntArray,
        stride: Int,
        x: Int,
        top: Int,
        bottom: Int
    ): IntArray? {
        val span = bottom - top
        if (span < 8) return null
        val margin = (span * 0.04f).toInt()
        val sTop = top + margin
        val sBottom = (bottom - 1 - margin).coerceAtLeast(sTop + 1)
        val count = 40
        var sumR = 0
        var sumG = 0
        var sumB = 0
        for (i in 0 until count) {
            val y = sTop + ((sBottom - sTop) * i) / (count - 1).coerceAtLeast(1)
            val p = pixels[y * stride + x]
            sumR += (p ushr 16) and 0xFF
            sumG += (p ushr 8) and 0xFF
            sumB += p and 0xFF
        }
        val anchor = intArrayOf(sumR / count, sumG / count, sumB / count)
        if (!isNeutralBarColor(anchor[0], anchor[1], anchor[2])) return null
        return if (isColUniformNeutral(pixels, stride, x, top, bottom, anchor)) anchor else null
    }

    private fun isRowUniformNeutral(
        pixels: IntArray,
        stride: Int,
        y: Int,
        left: Int,
        right: Int,
        anchor: IntArray
    ): Boolean {
        val span = right - left
        if (span < 8) return false
        val margin = (span * 0.04f).toInt()
        val sLeft = left + margin
        val sRight = (right - 1 - margin).coerceAtLeast(sLeft + 1)
        val count = 48
        var matches = 0
        for (i in 0 until count) {
            val x = sLeft + ((sRight - sLeft) * i) / (count - 1).coerceAtLeast(1)
            val p = pixels[y * stride + x]
            val r = (p ushr 16) and 0xFF
            val g = (p ushr 8) and 0xFF
            val b = p and 0xFF
            if (isNeutralBarColor(r, g, b) &&
                abs(r - anchor[0]) <= 26 &&
                abs(g - anchor[1]) <= 26 &&
                abs(b - anchor[2]) <= 26
            ) {
                matches++
            }
        }
        return matches >= (count * 0.90f).toInt()
    }

    private fun isColUniformNeutral(
        pixels: IntArray,
        stride: Int,
        x: Int,
        top: Int,
        bottom: Int,
        anchor: IntArray
    ): Boolean {
        val span = bottom - top
        if (span < 8) return false
        val margin = (span * 0.04f).toInt()
        val sTop = top + margin
        val sBottom = (bottom - 1 - margin).coerceAtLeast(sTop + 1)
        val count = 48
        var matches = 0
        for (i in 0 until count) {
            val y = sTop + ((sBottom - sTop) * i) / (count - 1).coerceAtLeast(1)
            val p = pixels[y * stride + x]
            val r = (p ushr 16) and 0xFF
            val g = (p ushr 8) and 0xFF
            val b = p and 0xFF
            if (isNeutralBarColor(r, g, b) &&
                abs(r - anchor[0]) <= 26 &&
                abs(g - anchor[1]) <= 26 &&
                abs(b - anchor[2]) <= 26
            ) {
                matches++
            }
        }
        return matches >= (count * 0.90f).toInt()
    }

    private fun isNeutralBarColor(r: Int, g: Int, b: Int): Boolean {
        val chroma = maxOf(r, g, b) - minOf(r, g, b)
        val luma = (r * 299 + g * 587 + b * 114) / 1000
        return chroma <= 26 && (luma <= 95 || luma >= 232)
    }
}

@Composable
fun rememberArtworkAspectRatio(artworkPath: String?): Float {
    var ratio by remember(artworkPath) {
        mutableFloatStateOf(
            ArtworkFramingEngine.resolveCachedLocalAspectRatio(artworkPath) ?: 1f
        )
    }
    LaunchedEffect(artworkPath) {
        val resolved = withContext(Dispatchers.IO) {
            ArtworkFramingEngine.resolveCachedLocalAspectRatio(artworkPath)
        }
        if (resolved != null) {
            ratio = resolved
        }
    }
    return ratio
}

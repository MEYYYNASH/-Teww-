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
        override val cacheKey: String = "teww_borderless_art_v4"

        override suspend fun transform(input: Bitmap, size: Size): Bitmap {
            return trimLetterboxAndPillarbox(input)
        }
    }

    /**
     * Pure pixel-array detector suitable for both Android Bitmaps and fast JVM unit tests.
     *
     * Key safeguards against false cropping of dark/grayscale photos:
     * 1) Requires paired opposite neutral bars of matching color & rough symmetry
     *    (prevents dark hair/ground at the bottom of a B&W photo from being cropped).
     * 2) Axis isolation across the 2 passes: if Pass 1 trims horizontal letterboxes (top+bottom),
     *    Pass 2 only scans vertical pillarboxes (left+right), never re-cutting the already-trimmed axis.
     * 3) Strict per-row/column flatness check (94% inliers within +-18 RGB of edge anchor).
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

        var verticalLocked = false
        var horizontalLocked = false

        repeat(2) { passIndex ->
            val curW = right - left
            val curH = bottom - top
            if (curW <= minRemainW || curH <= minRemainH) return@repeat

            val maxTrimV = ((curH * if (passIndex == 0) 0.26f else 0.22f).toInt()).coerceAtLeast(0)
            val maxTrimH = ((curW * if (passIndex == 0) 0.26f else 0.22f).toInt()).coerceAtLeast(0)

            var trimmedVThisPass = false
            var trimmedHThisPass = false

            // Horizontal letterbox scan (Top + Bottom pair)
            if (!verticalLocked) {
                val topAnchor = sampleRowAnchor(pixels, width, top, left, right)
                val bottomAnchor = sampleRowAnchor(pixels, width, bottom - 1, left, right)
                if (topAnchor != null && bottomAnchor != null && anchorsMatch(topAnchor, bottomAnchor, 18)) {
                    var yTop = top
                    val topLimit = (top + maxTrimV).coerceAtMost(bottom - minRemainH)
                    while (yTop < topLimit && isRowUniformNeutral(pixels, width, yTop, left, right, topAnchor)) {
                        yTop++
                    }

                    var yBot = bottom - 1
                    val botLimit = (bottom - 1 - maxTrimV).coerceAtLeast(yTop + minRemainH)
                    while (yBot > botLimit && isRowUniformNeutral(pixels, width, yBot, left, right, bottomAnchor)) {
                        yBot--
                    }

                    val topCut = yTop - top
                    val botCut = (bottom - 1) - yBot
                    val minAxisCut = (curH * 0.02f).toInt().coerceAtLeast(2)
                    val symmetricEnough = topCut >= minAxisCut && botCut >= minAxisCut &&
                        minOf(topCut, botCut) * 2.4f >= maxOf(topCut, botCut)

                    if (symmetricEnough && ((yBot + 1) - yTop) >= minRemainH) {
                        top = yTop
                        bottom = yBot + 1
                        trimmedVThisPass = true
                        verticalLocked = true
                    }
                }
            }

            // Vertical pillarbox scan (Left + Right pair)
            if (!horizontalLocked) {
                val curTop = top
                val curBottom = bottom
                val leftAnchor = sampleColAnchor(pixels, width, left, curTop, curBottom)
                val rightAnchor = sampleColAnchor(pixels, width, right - 1, curTop, curBottom)
                if (leftAnchor != null && rightAnchor != null && anchorsMatch(leftAnchor, rightAnchor, 18)) {
                    var xLeft = left
                    val leftLimit = (left + maxTrimH).coerceAtMost(right - minRemainW)
                    while (xLeft < leftLimit && isColUniformNeutral(pixels, width, xLeft, curTop, curBottom, leftAnchor)) {
                        xLeft++
                    }

                    var xRight = right - 1
                    val rightLimit = (right - 1 - maxTrimH).coerceAtLeast(xLeft + minRemainW)
                    while (xRight > rightLimit && isColUniformNeutral(pixels, width, xRight, curTop, curBottom, rightAnchor)) {
                        xRight--
                    }

                    val leftCut = xLeft - left
                    val rightCut = (right - 1) - xRight
                    val minAxisCut = (curW * 0.02f).toInt().coerceAtLeast(2)
                    val symmetricEnough = leftCut >= minAxisCut && rightCut >= minAxisCut &&
                        minOf(leftCut, rightCut) * 2.4f >= maxOf(leftCut, rightCut)

                    if (symmetricEnough && ((xRight + 1) - xLeft) >= minRemainW) {
                        left = xLeft
                        right = xRight + 1
                        trimmedHThisPass = true
                        horizontalLocked = true
                    }
                }
            }

            if (!trimmedVThisPass && !trimmedHThisPass) return@repeat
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
        val cacheKey = "${file.absolutePath}:${file.lastModified()}:${file.length()}:v4"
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

    private fun anchorsMatch(a: IntArray, b: IntArray, tol: Int): Boolean =
        abs(a[0] - b[0]) <= tol && abs(a[1] - b[1]) <= tol && abs(a[2] - b[2]) <= tol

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
                abs(r - anchor[0]) <= 18 &&
                abs(g - anchor[1]) <= 18 &&
                abs(b - anchor[2]) <= 18
            ) {
                matches++
            }
        }
        return matches >= (count * 0.94f).toInt()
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
                abs(r - anchor[0]) <= 18 &&
                abs(g - anchor[1]) <= 18 &&
                abs(b - anchor[2]) <= 18
            ) {
                matches++
            }
        }
        return matches >= (count * 0.94f).toInt()
    }

    private fun isNeutralBarColor(r: Int, g: Int, b: Int): Boolean {
        val chroma = maxOf(r, g, b) - minOf(r, g, b)
        val luma = (r * 299 + g * 587 + b * 114) / 1000
        return chroma <= 22 && (luma <= 95 || luma >= 234)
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
